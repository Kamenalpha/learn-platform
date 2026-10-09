import gsap from 'gsap'
import { motionEnabled } from './motionFx'

/**
 * 全站水体微交互(在 main.js 里装一次)。
 *
 * 1) 点击 → **气泡破裂粒子**:自点击处向外飘散并缓慢消散(替代原来的水面涟漪)。
 * 2) 滚动 → **卡片的水体拖拽**:卡片随滚动方向被"水"拖曳一小段,随后阻尼回位,
 *    像物体在水里移动的惯性。
 *
 * 约定:
 *   · 一律只改 transform / opacity(合成层动画,不触发重排);
 *   · 粒子用纯 CSS 关键帧驱动,JS 只负责生成与回收(不逐帧计算);
 *   · 事件用被动监听 + rAF 合并,回调里不读布局;
 *   · `prefers-reduced-motion: reduce` 时**一个都不装**(需求方 brief 明确要求)。
 */
const REDUCED = !motionEnabled()

/* ---------------- 点击:气泡破裂 ---------------- */
const BURST_ON = [
  'button', '[role="button"]', '.el-button', '.el-menu-item', '.el-dropdown-menu__item',
  '.el-tabs__item', '.el-checkbox', '.el-radio', '.ui-fx'
].join(',')

let lastBurst = 0

function burst(x, y) {
  const now = performance.now()
  if (now - lastBurst < 70) return          // 连点限流
  lastBurst = now
  const n = 6
  for (let i = 0; i < n; i++) {
    const el = document.createElement('span')
    el.className = 'wf-burst'
    const a = (Math.PI * 2 * i) / n + Math.random() * 0.7
    const dist = 14 + Math.random() * 22
    // 气泡倾向往上飘(破裂后向水面走),所以纵向额外加一点上抬
    el.style.setProperty('--wf-x', `${Math.cos(a) * dist}px`)
    el.style.setProperty('--wf-y', `${Math.sin(a) * dist - 12}px`)
    el.style.setProperty('--wf-s', `${0.7 + Math.random() * 0.9}`)
    el.style.setProperty('--wf-dur', `${0.55 + Math.random() * 0.45}s`)
    el.style.left = x + 'px'
    el.style.top = y + 'px'
    el.style.width = el.style.height = `${4 + Math.random() * 7}px`
    document.body.appendChild(el)
    window.setTimeout(() => el.remove(), 1200)
  }
}

function onDocClick(e) {
  const target = e.target instanceof Element ? e.target : null
  if (!target || !target.closest(BURST_ON)) return
  burst(e.clientX, e.clientY)
}

/* ---------------- 滚动:卡片的水体拖拽(阻尼) ---------------- */
const CARD_SEL = '.page-card, .water-deck, .el-card'
const MAX_CARDS = 30
const MAX_DRAG = 14          // px:位移上限,克制才不会晃眼

let cards = []
let setters = new Map()
let settleTimer = 0
let scanning = false

function scanCards() {
  const found = Array.from(document.querySelectorAll(CARD_SEL)).slice(0, MAX_CARDS)
  if (found.length === cards.length && found.every((el, i) => el === cards[i])) return
  // 只保留仍在文档里的 setter(SPA 换页后旧的会被回收)
  for (const el of setters.keys()) if (!document.contains(el)) setters.delete(el)
  cards = found
  for (const el of cards) {
    if (!setters.has(el)) {
      setters.set(el, gsap.quickTo(el, 'y', { duration: 0.55, ease: 'power2.out' }))
    }
  }
}

/** 取出某个滚动源的当前位置:window 与内部滚动容器(.el-main 等)都要支持。 */
function scrollTopOf(target) {
  if (!target || target === document || target === window) return window.scrollY || 0
  return target.scrollTop || 0
}

// 每个滚动源各记一份"上一次位置":换页换滚动源时,第一次位移必须是真实差值,
// 不能拿"当前值"当基线(那样第一次滚动永远是 0 位移,实测过这个空档)。
const lastPos = new WeakMap()
let legacyLastY = 0

function onScroll(e) {
  // ⚠️ 工作台的滚动发生在 Element Plus 的 .el-main 里(它自带 overflow:auto),
  // **不是 window 滚动**。所以这里靠"捕获阶段"监听 document 的 scroll,
  // 才能同时接住 window 与任意内部滚动容器;位置从事件目标的 scrollTop 读。
  const source = e.target === document ? window : e.target
  // 首次滚动时先补扫一次:应用挂载时路由页面往往还没渲染出来(首屏卡片会漏注册),
  // 否则**第一次滚动完全没有拖拽效果**——实测过这个空档。
  if (!cards.length) scanCards()
  // 换页后卡片集合会变:用节流扫描,而不是 MutationObserver(后者在长列表上更贵)
  if (!scanning) {
    scanning = true
    window.setTimeout(() => { scanning = false; scanCards() }, 400)
  }
  const y = scrollTopOf(source)
  const base = lastPos.has(source) ? lastPos.get(source) : (source === window ? legacyLastY : 0)
  lastPos.set(source, y)
  const dy = Math.max(-40, Math.min(40, y - base))
  const drag = Math.max(-MAX_DRAG, Math.min(MAX_DRAG, dy * -0.42))
  for (const set of setters.values()) set(drag)
  // 停止滚动后回位(阻尼收尾)
  window.clearTimeout(settleTimer)
  settleTimer = window.setTimeout(() => {
    for (const set of setters.values()) set(0)
  }, 110)
}

export function installWaterFx() {
  if (REDUCED) return
  document.addEventListener('click', onDocClick, true)
  legacyLastY = window.scrollY || 0
  document.addEventListener('scroll', onScroll, true)
  // 首屏渲染完成后再扫一次:installWaterFx 跑在 app.mount 之前,那时页面上还没有卡片
  window.setTimeout(scanCards, 600)
  window.setTimeout(scanCards, 2000)
}