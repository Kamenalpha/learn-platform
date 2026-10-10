import { motionEnabled } from './motionFx'

// 点击气泡只负责确认操作，不移动阅读、表格或正在作答的内容。
const CONTROLS = 'button, a, [role="button"], .el-menu-item, .el-tabs__item, .el-checkbox, .el-radio, .ui-fx'
let lastBurst = 0

export function installWaterFx() {
  document.addEventListener('click', event => {
    if (!motionEnabled() || event.button !== 0) return
    const control = event.target instanceof Element && event.target.closest(CONTROLS)
    if (!control || control.matches(':disabled, [aria-disabled="true"], .is-disabled') ||
        control.closest('.is-disabled') || event.ctrlKey || event.metaKey || event.altKey || event.shiftKey) return
    const now = performance.now()
    if (now - lastBurst < 90) return
    lastBurst = now
    const box = control.getBoundingClientRect()
    const x = event.detail ? event.clientX : box.left + box.width / 2
    const y = event.detail ? event.clientY : box.top + box.height / 2
    for (let i = 0; i < 6; i++) {
      const bubble = document.createElement('span')
      bubble.className = 'wf-burst'
      bubble.setAttribute('aria-hidden', 'true')
      const angle = Math.PI * 2 * i / 6
      const distance = 18 + Math.random() * 22
      bubble.style.cssText = `left:${x}px;top:${y}px;width:${5 + i % 3 * 2}px;height:${5 + i % 3 * 2}px`
      bubble.style.setProperty('--wf-x', `${Math.cos(angle) * distance}px`)
      bubble.style.setProperty('--wf-y', `${Math.sin(angle) * distance - 18}px`)
      bubble.style.setProperty('--wf-dur', `${.55 + i * .035}s`)
      document.body.append(bubble)
      window.setTimeout(() => bubble.remove(), 900)
    }
  }, true)
}