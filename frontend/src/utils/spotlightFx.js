import { motionEnabled } from './motionFx'

// 卡片聚光：指针在可点击卡片上移动时写入 --mx/--my，CSS 用径向渐变画出跟随光斑
// （参考 Aceternity UI 的 Card Spotlight）。事件委托到 document，页面无需逐个绑定。
const TARGETS = '.fx-spotlight, .water-deck.ui-fx'
let frame = 0
let pending = null

function paint() {
  frame = 0
  if (!pending) return
  const { el, x, y } = pending
  pending = null
  const box = el.getBoundingClientRect()
  el.style.setProperty('--mx', `${x - box.left}px`)
  el.style.setProperty('--my', `${y - box.top}px`)
}

export function installSpotlightFx() {
  document.addEventListener('pointermove', (event) => {
    if (event.pointerType !== 'mouse' || !motionEnabled()) return
    const el = event.target instanceof Element && event.target.closest(TARGETS)
    if (!el) return
    pending = { el, x: event.clientX, y: event.clientY }
    if (!frame) frame = requestAnimationFrame(paint)
  }, { passive: true })
}
