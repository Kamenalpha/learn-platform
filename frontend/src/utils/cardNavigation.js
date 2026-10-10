import gsap from 'gsap'
import { nextTick } from 'vue'
import { motionEnabled } from './motionFx'

// 一层转场跨越公开页与嵌套路由。路由守卫仍决定实际目的地。
export function installCardNavigation(router, layer) {
  let busy = false
  let ghost = null
  let tween = null
  let released = false
  let finishTween = null
  let run = 0

  const cleanup = () => {
    run++
    tween?.kill()
    tween = null
    finishTween?.()
    finishTween = null
    ghost?.remove()
    ghost = null
    busy = false
    document.documentElement.classList.toggle('card-entering', false)
  }
  const animate = (el, values) => !el || !motionEnabled() ? Promise.resolve() : new Promise(resolve => {
    finishTween = resolve
    tween = gsap.to(el, { ...values, onComplete: () => {
      finishTween = null
      resolve()
    } })
  })
  const stopMotion = () => {
    if (motionEnabled()) return
    tween?.kill()
    tween = null
    finishTween?.()
    finishTween = null
    ghost?.remove()
    ghost = null
    document.documentElement.classList.toggle('card-entering', false)
  }

  async function enter(event) {
    const link = event.target instanceof Element && event.target.closest('a[data-card-link]')
    if (!link || event.defaultPrevented || event.button !== 0 || event.metaKey || event.ctrlKey ||
        event.shiftKey || event.altKey || link.hasAttribute('download') ||
        (link.target && link.target !== '_self')) return
    const url = new URL(link.href, window.location.href)
    if (url.origin !== window.location.origin) return
    const to = url.pathname + url.search + url.hash
    const startRoute = router.currentRoute.value.fullPath
    if (to === startRoute) return
    event.preventDefault()
    if (busy) return
    busy = true
    const ticket = ++run
    try {
      if (!motionEnabled()) {
        await router.push(to)
        return
      }
      const from = link.getBoundingClientRect()
      if (!from.width || !from.height) {
        await router.push(to)
        return
      }
      ghost = document.createElement('div')
      ghost.className = 'card-transition-surface'
      ghost.style.width = `${from.width}px`
      ghost.style.height = `${from.height}px`
      const title = document.createElement('p')
      title.className = 'card-transition-title'
      title.textContent = link.querySelector('[data-card-title]')?.textContent || '学习空间'
      ghost.append(title)
      layer.append(ghost)
      document.documentElement.classList.toggle('card-entering', true)
      gsap.set(ghost, { x: from.left, y: from.top })
      // 先承接按压，再让新页面在卡片下直接渲染；不等接口返回才放行。
      await animate(ghost, { scaleX: .985, scaleY: .985, duration: .1 })
      if (released || ticket !== run || router.currentRoute.value.fullPath !== startRoute) return
      const failure = await router.push(to)
      if (failure || released || ticket !== run) return
      const destination = router.currentRoute.value.fullPath
      await nextTick()
      if (released || ticket !== run || router.currentRoute.value.fullPath !== destination) return
      const surface = document.querySelector('[data-page-surface]') || document.querySelector('main')
      const target = surface?.getBoundingClientRect()
      if (!target || !target.width || !target.height) return
      const height = Math.min(target.height, window.innerHeight - Math.max(0, target.top))
      if (height <= 0) return
      title.style.opacity = '0'
      await animate(ghost, {
        x: target.left, y: Math.max(0, target.top),
        scaleX: target.width / from.width,
        scaleY: height / from.height,
        duration: .32, ease: 'power3.inOut'
      })
      if (released || ticket !== run || router.currentRoute.value.fullPath !== destination) return
      await animate(ghost, { opacity: 0, duration: .16, ease: 'power2.out' })
      if (released || ticket !== run || router.currentRoute.value.fullPath !== destination) return
      surface.setAttribute('tabindex', '-1')
      surface.focus({ preventScroll: true })
    } catch (error) {
      // 路由错误由 router.onError 处理。此处只确保页面不会被临时图层留住。
      console.error('卡片导航失败', error)
    } finally {
      if (ticket === run) cleanup()
    }
  }

  document.addEventListener('click', enter, true)
  window.addEventListener('popstate', cleanup)
  window.addEventListener('motionchange', stopMotion)
  return () => {
    released = true
    document.removeEventListener('click', enter, true)
    window.removeEventListener('popstate', cleanup)
    window.removeEventListener('motionchange', stopMotion)
    cleanup()
  }
}
