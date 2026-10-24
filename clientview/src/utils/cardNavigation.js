import { nextTick } from 'vue'
import { motionEnabled } from './motionFx'

// 浏览器保留整页快照，路由仍由 Vue Router 决定；不复制 DOM，也不拦截链接。
export function installCardNavigation(router) {
  const root = document.documentElement
  let active = null
  let released = false
  let pendingHistory = null
  const directions = new WeakMap()

  function clearClasses() {
    root.classList.remove('page-turning', 'page-turn-back', 'page-turn-compact')
  }
  function cancel(state = active) {
    if (!state) return
    state.cancelled = true
    // skipTransition 仍会调用更新回调，两个等待都必须放行，不能卡住导航。
    state.releaseGuard?.()
    state.releaseRender?.()
    clearTimeout(state.layoutTimer)
    state.releaseLayout?.()
    state.transition?.skipTransition()
    if (active === state) { active = null; clearClasses() }
  }
  function focusPage(state) {
    if (state.cancelled || released || router.currentRoute.value.fullPath !== state.to.fullPath) return
    const focused = document.activeElement
    if (focused?.matches('input, textarea, select, [contenteditable="true"], [role="dialog"] *')) return
    const surface = document.querySelector('#workspace-content, main, [data-page-surface]')
    if (!surface) return
    if (!surface.hasAttribute('tabindex')) surface.setAttribute('tabindex', '-1')
    surface.focus({ preventScroll: true })
  }

  const offHistory = router.options.history.listen((to, _from, info) => {
    pendingHistory = { fullPath: to, direction: info.direction }
  })
  const offBefore = router.beforeEach((to) => {
    // 在旧导航取消回调运行前消费历史方向，避免它覆盖这次返回的方向。
    directions.set(to, pendingHistory?.fullPath === to.fullPath ? pendingHistory.direction : 'forward')
    pendingHistory = null
    cancel()
  })
  const offResolve = router.beforeResolve((to, from) => {
    const backward = directions.get(to) === 'back'
    if (released || !from.matched.length || to.path === from.path || document.hidden ||
        !motionEnabled() || typeof document.startViewTransition !== 'function') return

    const state = { to, cancelled: false }
    active = state
    root.classList.add('page-turning')
    root.classList.toggle('page-turn-back', backward)
    root.classList.toggle('page-turn-compact', to.matched.length > 1 && from.matched.length > 1)
    const rendered = new Promise(resolve => { state.releaseRender = resolve })
    return new Promise(resolve => {
      state.releaseGuard = resolve
      try {
        state.transition = document.startViewTransition(async () => {
          // 旧快照就绪才提交路由，afterEach 再放行新快照；不能在这里再次 push。
          state.releaseGuard()
          await rendered
        })
        state.transition.ready.catch(() => { cancel(state) })
        state.transition.finished.then(() => {
          if (active !== state) return
          active = null
          clearClasses()
          focusPage(state)
        }, () => { cancel(state) })
      } catch {
        // 不支持的嵌入环境或快照异常只跳过装饰，仍完成真实导航。
        cancel(state)
      }
    })
  })
  const offAfter = router.afterEach(async (to, _from, failure) => {
    // 重复导航或前置守卫取消可能不经过本 beforeEach，只清理它自己的待消费方向。
    if (!directions.has(to) && pendingHistory?.fullPath === to.fullPath) pendingHistory = null
    const state = active
    if (!state || state.to !== to) return
    if (failure) { cancel(state); return }
    try {
      await nextTick()
      if (active !== state) return
      // 让当前同步 scrollBehavior 的微任务完成，保留返回位置。
      // 原生快照更新期间渲染暂停，不能等待 requestAnimationFrame，否则会互等。
      await new Promise(resolve => {
        state.releaseLayout = resolve
        state.layoutTimer = setTimeout(resolve, 0)
      })
      if (active !== state) return
      // 新快照使用内容入场后的状态，避免放大结束时标题/卡片才突然出现。
      const content = document.querySelector('.app-content')
      for (const animation of content?.getAnimations({ subtree: true }) || []) {
        if (animation.effect?.getTiming().iterations !== Infinity) {
          try { animation.finish() } catch { /* 无有限结束点的动画保留原状态。 */ }
        }
      }
    } finally {
      state.releaseRender()
    }
  })
  const offError = router.onError((_error, to) => {
    if (!to || (!directions.has(to) && pendingHistory?.fullPath === to.fullPath)) pendingHistory = null
    if (!to || active?.to === to) cancel()
  })
  const stopMotion = () => { if (!motionEnabled()) cancel() }
  const hide = () => { if (document.hidden) cancel() }
  const resize = () => { cancel() }

  window.addEventListener('motionchange', stopMotion)
  document.addEventListener('visibilitychange', hide)
  window.addEventListener('resize', resize)
  return () => {
    released = true
    pendingHistory = null
    offBefore(); offResolve(); offAfter(); offError(); offHistory()
    window.removeEventListener('motionchange', stopMotion)
    document.removeEventListener('visibilitychange', hide)
    window.removeEventListener('resize', resize)
    cancel()
  }
}
