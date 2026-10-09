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
const FX = motionEnabled()

let ctx = null
let raf = 0
let bubbles = []
let w = 0
let h = 0
let dpr = 1
let lastY = 0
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
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0)
  seed()
}

function seed() {
  // 面积推算 + 上下封顶:1080p 约 72 枚,笔记本 30 枚左右,手机上更少。
  // 数量是"看得见"与"不抢主体"之间的平衡:太少等于没画,太多会糊住文字。
  const count = Math.max(18, Math.min(72, Math.round((w * h) / 24000)))
  bubbles = Array.from({ length: count }, () => spawn(true))
}

function spawn(anywhere) {
  const r = 1 + Math.random() * 4
  return {
    x: Math.random() * w,
    y: anywhere ? Math.random() * h : h + r + Math.random() * 40,
    r,
    // 缓慢上浮:越大的气泡略快,但整体速度都很低(7–27 px/s)
    v: 7 + r * 4 + Math.random() * 4,
    sway: Math.random() * Math.PI * 2,
    swayAmp: 4 + Math.random() * 12,
    alpha: 0.1 + Math.random() * 0.24,
    // 深度:越"近"的气泡受视差影响越大
    depth: 0.35 + r / 5 * 0.65
  }
}

function draw(dt) {
  ctx.clearRect(0, 0, w, h)
  for (const b of bubbles) {
    b.y -= b.v * dt
    b.sway += dt * 0.55
    const x = b.x + Math.sin(b.sway) * b.swayAmp
    // 视差:滚动时整层水体轻微错动,近处气泡位移更大
    const y = b.y + parallax * b.depth
    if (b.y + b.r < -20) Object.assign(b, spawn(false))
    ctx.globalAlpha = b.alpha
    ctx.beginPath()
    ctx.arc(x, y, b.r, 0, Math.PI * 2)
    ctx.fillStyle = 'rgba(214, 236, 250, 1)'
    ctx.fill()
    // 只给较大的气泡画一点顶部高光,便宜的"泡泡感"
    if (b.r > 2.4) {
      ctx.globalAlpha = Math.min(0.5, b.alpha * 2.4)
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
  if (running || !ctx) return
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
  // 与 utils/waterFx.js 同因:工作台在 Element Plus 的 .el-main 里滚动(它不是 window 滚动),
  // 所以用捕获阶段监听 document 的 scroll,内部容器的滚动也一并接住。
  const target = e && e.target && e.target !== document ? e.target : window
  const y = target === window ? (window.scrollY || 0) : (target.scrollTop || 0)
  const dy = y - lastY
  lastY = y
  // 视差位移有上限,免得长页面滚动时气泡被整体拽走
  parallaxTarget = Math.max(-26, Math.min(26, parallaxTarget - dy * 0.16))
}

function initBeamFollow() {
  const el = beamsRef.value
  if (!el || !FX) return
  // GSAP quickTo:鼠标只写目标值,缓动自己跑(比每帧手算更省,且自带阻尼手感)
  const toX = gsap.quickTo(el, 'x', { duration: 1.2, ease: 'power2.out' })
  const toY = gsap.quickTo(el, 'y', { duration: 1.4, ease: 'power2.out' })
  let queued = false
  let mx = 0
  let my = 0
  const apply = () => {
    queued = false
    const nx = (mx / window.innerWidth - 0.5) * 2
    const ny = (my / window.innerHeight - 0.5) * 2
    toX(nx * 16)
    toY(ny * 10)
  }
  const onMove = (e) => {
    mx = e.clientX
    my = e.clientY
    if (!queued) { queued = true; requestAnimationFrame(apply) }
  }
  window.addEventListener('mousemove', onMove, { passive: true })
  cleanups.push(() => window.removeEventListener('mousemove', onMove))
}

function onResize() {
  window.clearTimeout(resizeTimer)
  resizeTimer = window.setTimeout(resize, 180)
}
function onVisibility() {
  if (document.hidden) stop()
  else if (FX) start()
}

onMounted(() => {
  initBeamFollow()
  if (!FX) {
    // 关闭动态效果:不启动粒子与偏移,只留静态水体(画面仍然成立)
    resize()
    return
  }
  resize()
  lastY = window.scrollY || 0
  start()
  document.addEventListener('scroll', onScroll, true)
  window.addEventListener('resize', onResize)
  document.addEventListener('visibilitychange', onVisibility)
})

onBeforeUnmount(() => {
  stop()
  window.clearTimeout(resizeTimer)
  document.removeEventListener('scroll', onScroll, true)
  window.removeEventListener('resize', onResize)
  document.removeEventListener('visibilitychange', onVisibility)
  cleanups.forEach((fn) => fn())
  cleanups.length = 0
})
</script>

<style scoped>
.water-bg {
  position: fixed;
  inset: 0;
  z-index: 0;
  pointer-events: none;
  overflow: hidden;
  isolation: isolate;
}

/* ① 深蓝渐变本体:顶部受光最亮,往下逐级加深(低饱和) */
.wb-gradient {
  position: absolute;
  inset: 0;
  background:
    radial-gradient(120% 62% at 50% -8%, rgba(var(--water-beam), .30) 0%, rgba(var(--water-beam), .07) 42%, rgba(var(--water-beam), 0) 70%),
    linear-gradient(180deg,
      var(--water-600) 0%, var(--water-700) 22%, var(--water-800) 52%,
      var(--water-900) 80%, var(--water-950) 100%);
}

/* ② 丁达尔光束:斜向柔光带。用渐变叠柔边 + 轻微模糊,不用 filter:blur 全屏(代价高)。
   色散:再叠一层错位 2px、偏冷的副本,读作"水里的光被折开了一点"。 */
.wb-beams {
  position: absolute;
  inset: -12% -10% auto -10%;
  height: 132%;
  will-change: transform;
}
.wb-beams-core,
.wb-beams-disperse {
  position: absolute;
  inset: 0;
  background-repeat: no-repeat;
  mask-image: linear-gradient(180deg, rgba(0, 0, 0, 1) 0%, rgba(0, 0, 0, .78) 34%, rgba(0, 0, 0, .42) 62%, rgba(0, 0, 0, .14) 84%, rgba(0, 0, 0, 0) 100%);
  -webkit-mask-image: linear-gradient(180deg, rgba(0, 0, 0, 1) 0%, rgba(0, 0, 0, .78) 34%, rgba(0, 0, 0, .42) 62%, rgba(0, 0, 0, .14) 84%, rgba(0, 0, 0, 0) 100%);
}
.wb-beams-core {
  /* 每束光的宽度控制在 ~2.5%(亮芯)→ 6%(落边):太宽就成了一片"大光晕",读不出"光束"。
     窄芯 + 柔边才是丁达尔光束的形态;宽度和数量都刻意加密了一档。 */
  background-image: linear-gradient(99deg,
    transparent 4%, rgba(var(--water-beam), .42) 7%, rgba(var(--water-beam), .13) 9%, transparent 12%,
    transparent 17%, rgba(var(--water-beam), .3) 20%, rgba(var(--water-beam), .09) 22%, transparent 25%,
    transparent 31%, rgba(var(--water-beam), .46) 34%, rgba(var(--water-beam), .14) 36.5%, transparent 40%,
    transparent 46%, rgba(var(--water-beam), .26) 49%, rgba(var(--water-beam), .08) 51%, transparent 54%,
    transparent 60%, rgba(var(--water-beam), .38) 63%, rgba(var(--water-beam), .11) 65.5%, transparent 69%,
    transparent 75%, rgba(var(--water-beam), .22) 78%, rgba(var(--water-beam), .07) 80%, transparent 83%,
    transparent 89%, rgba(var(--water-beam), .3) 92%, rgba(var(--water-beam), .09) 94%, transparent 97%);
  filter: blur(9px);
  animation: beamSway 26s var(--ease-in-out-circ) infinite alternate;
}
/* 色散副本:与水束同形、错位 3px、偏冷,透明度极低
   (brief:"全局轻微水体色散",不能过度——它只该是一层极淡的边缘分光) */
.wb-beams-disperse {
  background-image: linear-gradient(99deg,
    transparent 4%, rgba(150, 196, 236, .2) 7%, transparent 12%,
    transparent 17%, rgba(176, 214, 246, .14) 20%, transparent 25%,
    transparent 31%, rgba(150, 196, 236, .22) 34%, transparent 40%,
    transparent 46%, rgba(176, 214, 246, .12) 49%, transparent 54%,
    transparent 60%, rgba(150, 196, 236, .18) 63%, transparent 69%,
    transparent 75%, rgba(176, 214, 246, .1) 78%, transparent 83%,
    transparent 89%, rgba(150, 196, 236, .14) 92%, transparent 97%);
  filter: blur(12px);
  transform: translate3d(3px, -2px, 0) scale(1.01);
  opacity: .8;
  animation: beamSway 26s var(--ease-in-out-circ) infinite alternate-reverse;
}
@keyframes beamSway {
  from { transform: translate3d(-1.4%, 0, 0) scaleY(1); }
  to   { transform: translate3d(1.4%, 0, 0) scaleY(1.05); }
}

/* ③ 雾化柔光 + 颗粒:朦胧的水下通透感;颗粒压住渐变的色带 */
.wb-haze {
  position: absolute;
  inset: 0;
  background:
    radial-gradient(90% 40% at 50% 8%, rgba(var(--water-beam), .14) 0%, rgba(var(--water-beam), 0) 68%),
    radial-gradient(70% 50% at 80% 76%, rgba(var(--water-beam), .07) 0%, rgba(var(--water-beam), 0) 70%);
}
.wb-haze::after {
  content: '';
  position: absolute;
  inset: 0;
  opacity: .028;
  background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='160' height='160'%3E%3Cfilter id='n'%3E%3CfeTurbulence type='fractalNoise' baseFrequency='.85' numOctaves='3'/%3E%3C/filter%3E%3Crect width='160' height='160' filter='url(%23n)'/%3E%3C/svg%3E");
}

/* ④ 气泡粒子画布 */
.wb-bubbles {
  position: absolute;
  inset: 0;
  will-change: transform;
}

/* ⑤ 四周暗角:压出水体纵深(软漫反射,不是硬边) */
.wb-vignette {
  position: absolute;
  inset: 0;
  background: radial-gradient(128% 92% at 50% 46%,
    rgba(3, 10, 18, 0) 46%, rgba(3, 10, 18, .34) 82%, rgba(3, 10, 18, .55) 100%);
}
</style>