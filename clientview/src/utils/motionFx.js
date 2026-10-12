const KEY = 'motionFx'
let fallback = 'system'
const media = typeof window !== 'undefined' ? window.matchMedia('(prefers-reduced-motion: reduce)') : null

export function motionPreference() {
  const query = new URLSearchParams(window.location.search).get('motion')
  if (query === 'on' || query === 'off') {
    fallback = query
    try { localStorage.setItem(KEY, query) } catch { /* URL 偏好不依赖存储可用性。 */ }
    return query
  }
  try {
    const stored = localStorage.getItem(KEY)
    return stored === 'on' || stored === 'off' ? stored : 'system'
  } catch {
    return fallback
  }
}

export function motionEnabled() {
  const pref = motionPreference()
  return pref === 'system' ? !media?.matches : pref === 'on'
}

export function applyMotionFlag() {
  document.documentElement.classList.toggle('fx-on', motionEnabled())
  window.dispatchEvent(new Event('motionchange'))
}

// 显式控制可恢复为跟随系统，CSS 与 Canvas/转场用同一个状态。
export function setMotionPreference(pref) {
  if (!['on', 'off', 'system'].includes(pref)) return
  fallback = pref
  try {
    if (pref === 'system') localStorage.removeItem(KEY)
    else localStorage.setItem(KEY, pref)
  } catch { /* 无存储时本次会话仍可切换。 */ }
  try {
    const url = new URL(window.location.href)
    url.searchParams.delete('motion')
    window.history.replaceState(window.history.state, '', url)
  } catch { /* 禁止修改历史的嵌入环境仍可使用当前偏好。 */ }
  applyMotionFlag()
}

media?.addEventListener('change', applyMotionFlag)
