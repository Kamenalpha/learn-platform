import { motionEnabled } from '../utils/motionFx'

// 视图层动效指令。动效是否开启统一读 utils/motionFx，关闭时元素直接以最终状态呈现。
//
// v-reveal           进入视口时淡入上浮（参考 Landing Love / Lapa Ninja 常见的滚动揭示）
// v-reveal="2"       同组第 2 个，按 70ms 递增延迟形成错落入场
// v-text-reveal      标题逐字由模糊到清晰（参考 Aceternity UI 的 Text Generate Effect）

const STEP_MS = 70
let observer = null

function getObserver() {
  if (observer || typeof IntersectionObserver === 'undefined') return observer
  observer = new IntersectionObserver((entries) => {
    for (const entry of entries) {
      if (!entry.isIntersecting) continue
      const el = entry.target
      el.classList.add('is-revealed')
      observer.unobserve(el)
      // 动效中途被关闭时 transitionend 可能不触发，兜底收尾。
      setTimeout(() => el._revealDone?.(), 1400 + (parseFloat(el.style.getPropertyValue('--reveal-delay')) || 0))
    }
  }, { rootMargin: '0px 0px -8% 0px', threshold: 0.12 })
  return observer
}

const reveal = {
  mounted(el, binding) {
    const index = Number(binding.value) || 0
    el.style.setProperty('--reveal-delay', `${index * STEP_MS}ms`)
    el.setAttribute('data-reveal', '')
    const io = motionEnabled() ? getObserver() : null
    if (!io) return finish(el)
    // 揭示结束后移除标记，元素回到自身样式（hover 等过渡不再带揭示延迟）。
    const done = (event) => { if (!event || (event.target === el && event.propertyName === 'opacity')) finish(el) }
    el._revealDone = done
    el.addEventListener('transitionend', done)
    io.observe(el)
  },
  beforeUnmount(el) {
    observer?.unobserve(el)
    if (el._revealDone) el.removeEventListener('transitionend', el._revealDone)
  }
}

function finish(el) {
  if (el._revealDone) el.removeEventListener('transitionend', el._revealDone)
  el._revealDone = null
  el.classList.remove('is-revealed')
  el.removeAttribute('data-reveal')
  el.style.removeProperty('--reveal-delay')
}

const textReveal = {
  mounted(el) {
    if (!motionEnabled()) return
    const text = el.textContent.trim()
    if (!text) return
    // 读屏仍读整句；逐字 span 只做视觉。
    el.setAttribute('aria-label', text)
    const fragment = document.createDocumentFragment()
    Array.from(text).forEach((char, i) => {
      const span = document.createElement('span')
      span.className = 'tr-char'
      span.setAttribute('aria-hidden', 'true')
      span.style.setProperty('--tr-i', String(i))
      span.textContent = char
      fragment.append(span)
    })
    el.replaceChildren(fragment)
    el.classList.add('text-reveal')
  }
}

export function installMotionDirectives(app) {
  app.directive('reveal', reveal)
  app.directive('text-reveal', textReveal)
}
