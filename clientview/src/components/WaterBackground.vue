<template>
  <!-- 水体背景:全站唯一的一层水。
       分层(都是纯视觉,不含任何海洋生物/海底景观):
         ① wb-gradient 深蓝渐变本体
         ② wb-beams    丁达尔光束(略模糊 + 色散副本,随鼠标缓慢偏移)
         ③ wb-haze     雾化柔光(顶部光晕 + 颗粒,压住渐变的数字感)
         ④ canvas      气泡粒子(缓慢上浮 + 滚动视差)
         ⑤ wb-vignette 四周暗角(水体纵深)
       内容永远在水体之上(见各页 .sink / z-index),模糊只作用于这里的图层。 -->
  <div class="water-bg" aria-hidden="true">
    <div class="wb-gradient"></div>
    <div ref="beamsRef" class="wb-beams">
      <div class="wb-beams-core"></div>
      <div class="wb-beams-disperse"></div>
    </div>
    <div class="wb-haze"></div>
    <canvas ref="canvasRef" class="wb-bubbles"></canvas>
    <div class="wb-vignette"></div>
  </div>
</template>

<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'
import gsap from 'gsap'
import { motionEnabled } from '../utils/motionFx'

/**
 * 水体背景。
 *
 * 性能约定(brief 要求"动画流畅、做好性能节流、避免大量粒子掉帧"):
 *   · 只有一个 rAF 循环,负责气泡;
 *   · 粒子数按视口面积推算并封顶(大屏也不会无限增长);
 *   · DPR 封顶 2(高分屏不再翻倍绘制量);
 *   · 滚动/鼠标只更新目标值,绘制统一在 rAF 里做(事件回调不碰布局);
 *   · 标签页不可见时暂停;
 *   · prefers-reduced-motion 时**完全不启动**(brief:偏好减少动画的用户关闭全部粒子)。
 */
const canvasRef = ref(null)
const beamsRef = ref(null)

// 动态效果是否开启(默认跟随系统,?motion=on 可显式覆盖)
let FX = motionEnabled()
// 静态降级帧的气泡透明度(比动态时淡一档,免得抢内容)
const STATIC_ALPHA = 0.72

let ctx = null
let raf = 0
let bubbles = []
let w = 0
let h = 0
let dpr = 1
const lastScroll = new WeakMap()
let parallax = 0          // 滚动带来的视差位移,逐帧阻尼回零
let parallaxTarget = 0
let running = false
let resizeTimer = 0
const cleanups = []

/* ---------------- 气泡粒子 ---------------- */
function resize() {
  const c = canvasRef.value
  if (!c) return
  dpr = Math.min(2, window.devicePixelRatio || 1)
  w = window.innerWidth
  h = window.innerHeight
  c.width = Math.round(w * dpr)
  c.height = Math.round(h * dpr)
  c.style.width = w + 'px'
  c.style.height = h + 'px'
  ctx = c.getContext('2d')
  if (!ctx) return
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0)
  seed()
}

function seed() {
  // 面积推算，上限 32 枚，窄屏至少 12 枚。
  // 数量是"看得见"与"不抢主体"之间的平衡:太少等于没画,太多会糊住文字。
  const count = Math.max(12, Math.min(32, Math.round((w * h) / 48000)))
  bubbles = Array.from({ length: count }, () => spawn(true))
}

function spawn(anywhere) {
  const r = 2 + Math.random() * 5
  return {
    x: Math.random() * w,
    y: anywhere ? Math.random() * h : h + r + Math.random() * 40,
    r,
    // 缓慢上浮:越大的气泡略快,但整体速度都很低(7–27 px/s)
    v: 5 + r * 1.4 + Math.random() * 3,
    sway: Math.random() * Math.PI * 2,
    swayAmp: 4 + Math.random() * 12,
    alpha: 0.1 + Math.random() * 0.24,
    // 深度:越"近"的气泡受视差影响越大
    depth: 0.35 + r / 5 * 0.65
  }
}

function draw(dt, alphaScale = 1) {
  if (!ctx) return
  ctx.clearRect(0, 0, w, h)
  for (const b of bubbles) {
    b.y -= b.v * dt
    b.sway += dt * 0.55
    const x = b.x + Math.sin(b.sway) * b.swayAmp
    // 视差:滚动时整层水体轻微错动,近处气泡位移更大
    const y = b.y + parallax * b.depth
    if (b.y + b.r < -20) Object.assign(b, spawn(false))
    ctx.globalAlpha = b.alpha * alphaScale
    ctx.beginPath()
    ctx.arc(x, y, b.r, 0, Math.PI * 2)
    ctx.fillStyle = 'rgba(157, 207, 240, .16)'
    ctx.fill()
    ctx.strokeStyle = 'rgba(198, 231, 253, .85)'
    ctx.lineWidth = .8
    ctx.stroke()
    // 只给较大的气泡画一点顶部高光,便宜的"泡泡感"
    if (b.r > 2.4) {
      ctx.globalAlpha = Math.min(0.5, b.alpha * alphaScale * 2.4)
      ctx.beginPath()
      ctx.arc(x - b.r * 0.28, y - b.r * 0.3, b.r * 0.32, 0, Math.PI * 2)
      ctx.fillStyle = 'rgba(255, 255, 255, 1)'
      ctx.fill()
    }
  }
  ctx.globalAlpha = 1
}

let prev = 0
function loop(now) {
  if (!running) return
  const dt = Math.min(0.05, (now - prev) / 1000 || 0.016)
  prev = now
  parallax += (parallaxTarget - parallax) * 0.12
  parallaxTarget *= 0.93
  draw(dt)
  raf = requestAnimationFrame(loop)
}

function start() {
  if (running || !ctx || document.hidden) return
  running = true
  prev = performance.now()
  raf = requestAnimationFrame(loop)
}
function stop() {
  running = false
  if (raf) cancelAnimationFrame(raf)
  raf = 0
}

/* ---------------- 滚动视差 + 鼠标光束偏移 ---------------- */
function onScroll(e) {
  if (!FX || document.hidden) return
  // 与 utils/waterFx.js 同因:工作台在 Element Plus 的 .el-main 里滚动(它不是 window 滚动),
  // 所以用捕获阶段监听 document 的 scroll,内部容器的滚动也一并接住。
  const target = e && e.target && e.target !== document ? e.target : window
  const y = target === window ? (window.scrollY || 0) : (target.scrollTop || 0)
  const dy = y - (lastScroll.get(target) || 0)
  lastScroll.set(target, y)
  // 视差位移有上限,免得长页面滚动时气泡被整体拽走
  parallaxTarget = Math.max(-26, Math.min(26, parallaxTarget - dy * 0.16))
}

function initBeamFollow() {
  const el = beamsRef.value
  if (!el) return
  // GSAP quickTo:鼠标只写目标值,缓动自己跑(比每帧手算更省,且自带阻尼手感)
  const toX = gsap.quickTo(el, 'x', { duration: 1.2, ease: 'power2.out' })
  const toY = gsap.quickTo(el, 'y', { duration: 1.4, ease: 'power2.out' })
  let queued = 0
  let mx = 0
  let my = 0
  const apply = () => {
    queued = 0
    if (!FX || document.hidden) return
    const nx = (mx / window.innerWidth - 0.5) * 2
    const ny = (my / window.innerHeight - 0.5) * 2
    toX(nx * 16)
    toY(ny * 10)
  }
  const onMove = (e) => {
    if (!FX || document.hidden) return
    mx = e.clientX
    my = e.clientY
    if (!queued) queued = requestAnimationFrame(apply)
  }
  window.addEventListener('mousemove', onMove, { passive: true })
  cleanups.push(() => {
    window.removeEventListener('mousemove', onMove)
    cancelAnimationFrame(queued)
    gsap.killTweensOf(el)
  })
}

function onResize() {
  window.clearTimeout(resizeTimer)
  resizeTimer = window.setTimeout(() => {
    resize()
    // 关闭动态效果时没有 rAF 循环在跑,尺寸变化后必须手动重画一帧,否则画布会空掉
    if (!FX) draw(0, STATIC_ALPHA)
  }, 180)
}
function onVisibility() {
  if (document.hidden) stop()
  else if (FX) start()
}

function onMotionChange() {
  FX = motionEnabled()
  if (FX) start()
  else {
    stop()
    gsap.killTweensOf(beamsRef.value)
    gsap.set(beamsRef.value, { x: 0, y: 0 })
    draw(0, STATIC_ALPHA)
  }
}

onMounted(() => {
  initBeamFollow()
  resize()
  if (FX) start()
  else draw(0, STATIC_ALPHA)
  document.addEventListener('scroll', onScroll, true)
  window.addEventListener('resize', onResize)
  window.addEventListener('motionchange', onMotionChange)
  document.addEventListener('visibilitychange', onVisibility)
})

onBeforeUnmount(() => {
  stop()
  window.clearTimeout(resizeTimer)
  document.removeEventListener('scroll', onScroll, true)
  window.removeEventListener('resize', onResize)
  window.removeEventListener('motionchange', onMotionChange)
  document.removeEventListener('visibilitychange', onVisibility)
  cleanups.forEach((fn) => fn())
  cleanups.length = 0
})
</script>

<style scoped>
.water-bg { position: fixed; inset: 0; z-index: 0; pointer-events: none; overflow: hidden; isolation: isolate; }
.wb-gradient { position: absolute; inset: 0; background:
  radial-gradient(ellipse 75% 65% at 35% 15%, #164265 0%, transparent 75%),
  linear-gradient(155deg, #102e48, #0a2035 55%, #061525); }
.wb-beams { position: absolute; inset: -8%; opacity: .42; }
.wb-beams-core { position: absolute; inset: 0; background:
  linear-gradient(111deg, transparent 20%, rgba(163,210,241,.05) 29%, transparent 39%),
  linear-gradient(104deg, transparent 57%, rgba(163,210,241,.04) 67%, transparent 80%);
  animation: lightDrift 28s ease-in-out infinite alternate; }
.wb-beams-disperse { position: absolute; inset: 0; background: radial-gradient(ellipse at 60% 0, rgba(183,222,249,.09), transparent 55%); }
.wb-haze { position: absolute; inset: 0; background: radial-gradient(ellipse 75% 60% at 20% 75%, rgba(57,118,157,.11), transparent 75%); }
.wb-bubbles { position: absolute; inset: 0; }
.wb-vignette { position: absolute; inset: 0; background: radial-gradient(ellipse at 50% 45%, transparent 45%, rgba(1,12,23,.2)); }
@keyframes lightDrift { from { transform: translateX(-1%); } to { transform: translateX(1%); } }
</style>
