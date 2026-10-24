// Run: node --experimental-vm-modules --test scripts/home-showcase-check.mjs
// Execute the production SFC setup with real Vue state and deterministic browser
// events/timers. Browser visual and keyboard checks remain a separate acceptance step.
import assert from 'node:assert/strict'
import fs from 'node:fs/promises'
import vm from 'node:vm'
import { test } from 'node:test'
import * as Vue from 'vue'
import * as icons from '@element-plus/icons-vue'
import { parse, compileScript } from '@vue/compiler-sfc'

const read = (file) => fs.readFile(new URL('../' + file, import.meta.url), 'utf8')
const tick = async () => { for (let i = 0; i < 5; i++) await Vue.nextTick() }
const synthetic = (context, values) => new vm.SyntheticModule(Object.keys(values), function () {
  for (const [name, value] of Object.entries(values)) this.setExport(name, value)
}, { context })

function eventTarget() {
  const listeners = new Map()
  return {
    addEventListener(type, callback) {
      if (!listeners.has(type)) listeners.set(type, new Set())
      listeners.get(type).add(callback)
    },
    removeEventListener(type, callback) { listeners.get(type)?.delete(callback) },
    dispatchEvent(event) {
      for (const callback of [...(listeners.get(event.type) || [])]) callback(event)
    },
    listenerCount() { return [...listeners.values()].reduce((total, callbacks) => total + callbacks.size, 0) }
  }
}

function clock() {
  let now = 0, nextId = 0
  const tasks = new Map()
  const add = (callback, delay, repeat) => {
    const id = ++nextId
    tasks.set(id, { callback, delay: Math.max(1, delay), due: now + Math.max(1, delay), repeat })
    return id
  }
  return {
    now: () => now,
    setInterval: (callback, delay) => add(callback, delay, true),
    clearInterval: (id) => tasks.delete(id),
    setTimeout: (callback, delay) => add(callback, delay, false),
    clearTimeout: (id) => tasks.delete(id),
    count: () => tasks.size,
    async advance(duration) {
      const until = now + duration
      let callbacks = 0
      while (true) {
        const next = [...tasks.entries()].filter(([, task]) => task.due <= until)
          .sort((a, b) => a[1].due - b[1].due)[0]
        if (!next) break
        assert(++callbacks <= 10000, 'Timer callback loop did not settle')
        const [id, task] = next
        now = task.due
        if (task.repeat) task.due += task.delay
        else tasks.delete(id)
        task.callback()
        await tick()
      }
      now = until
      await tick()
    }
  }
}

async function showcase(options = {}) {
  const mounted = [], unmounted = [], observers = []
  const timer = clock()
  let motion = options.motion !== false
  const window = { ...eventTarget(), ...timer }
  const document = { ...eventTarget(), hidden: !!options.hidden,
    get visibilityState() { return this.hidden ? 'hidden' : 'visible' } }
  class IntersectionObserver {
    constructor(callback) {
      this.callback = callback
      this.targets = new Set()
      this.disconnected = false
      observers.push(this)
    }
    observe(target) { this.targets.add(target) }
    unobserve(target) { this.targets.delete(target) }
    disconnect() { this.disconnected = true; this.targets.clear() }
  }
  window.IntersectionObserver = IntersectionObserver
  const context = vm.createContext({
    window, document, IntersectionObserver, console,
    setInterval: timer.setInterval, clearInterval: timer.clearInterval,
    setTimeout: timer.setTimeout, clearTimeout: timer.clearTimeout,
    performance: { now: timer.now },
    Date: class extends Date { static now() { return timer.now() } }
  })
  const data = new vm.SourceTextModule(await read('src/data/homeShowcase.js'), { context })
  await data.link((name) => assert.fail('Unexpected showcase data dependency: ' + name))
  await data.evaluate()
  const descriptor = parse(await read('src/components/HeroShowcase.vue')).descriptor
  const module = new vm.SourceTextModule(compileScript(descriptor, { id: 'home-showcase-check' }).content, { context })
  await module.link((name) => {
    if (name.includes('/data/homeShowcase')) return data
    if (name === 'vue') return synthetic(context, {
      ...Vue, onMounted: (callback) => mounted.push(callback),
      onBeforeUnmount: (callback) => unmounted.push(callback),
      onUnmounted: (callback) => unmounted.push(callback)
    })
    if (name === '@element-plus/icons-vue') return synthetic(context, icons)
    if (name.endsWith('/utils/motionFx')) return synthetic(context, { motionEnabled: () => motion })
    if (name.endsWith('.vue')) return synthetic(context, { default: {} })
    assert.fail('Unexpected showcase dependency: ' + name)
  })
  await module.evaluate()
  const component = module.namespace.default
  const defaults = Object.fromEntries(Object.entries(component.props || {}).map(([name, spec]) =>
    [name, typeof spec.default === 'function' ? spec.default() : spec.default]))
  const props = Vue.reactive({ ...defaults, ...options.props })
  const scope = Vue.effectScope()
  const state = scope.run(() => component.setup(props, { expose() {}, emit() {} }))
  const innerFocus = {}
  const surface = Vue.markRaw({ contains: (target) => target === innerFocus })
  state.stage.value = surface
  if (options.video) state.video.value = Vue.markRaw(options.video)
  await Promise.all(mounted.map((callback) => callback()))
  await tick()
  let disposed = false
  const dispose = () => {
    if (disposed) return
    disposed = true
    unmounted.forEach((callback) => callback())
    scope.stop()
  }
  return {
    state, props, timer, window, document, observers, innerFocus, surface, dispose,
    async motion(value) { motion = value; window.dispatchEvent({ type: 'motionchange' }); await tick() },
    async hidden(value) { document.hidden = value; document.dispatchEvent({ type: 'visibilitychange' }); await tick() },
    async intersect(value) {
      for (const observer of observers) {
        observer.callback([...observer.targets].map((target) => ({ target, isIntersecting: value, intersectionRatio: value ? 1 : 0 })))
      }
      await tick()
    }
  }
}

async function home({ mobile = false, loggedIn = false } = {}) {
  const mounted = [], unmounted = []
  const query = { ...eventTarget(), matches: mobile }
  const user = Vue.reactive({ isLoggedIn: loggedIn })
  const context = vm.createContext({ window: { matchMedia: () => query }, console })
  const descriptor = parse(await read('src/views/Home.vue')).descriptor
  const module = new vm.SourceTextModule(compileScript(descriptor, { id: 'home-entry-check' }).content, { context })
  await module.link((name) => {
    if (name === 'vue') return synthetic(context, {
      ...Vue, onMounted: (callback) => mounted.push(callback),
      onBeforeUnmount: (callback) => unmounted.push(callback)
    })
    if (name === '@element-plus/icons-vue') return synthetic(context, icons)
    if (name.endsWith('/store/user')) return synthetic(context, { useUserStore: () => user })
    if (name.endsWith('.vue')) return synthetic(context, { default: {} })
    assert.fail('Unexpected home dependency: ' + name)
  })
  await module.evaluate()
  const scope = Vue.effectScope()
  const state = scope.run(() => module.namespace.default.setup({}, { expose() {} }))
  mounted.forEach((callback) => callback())
  await tick()
  return {
    state, user, query,
    async mobile(value) {
      query.matches = value
      query.dispatchEvent({ type: 'change' })
      await tick()
    },
    dispose() { unmounted.forEach((callback) => callback()); scope.stop() }
  }
}

test('首页主入口随登录状态变化，游客浏览公开课程、用户进入学习空间', async (t) => {
  const app = await home()
  t.after(app.dispose)
  assert.equal(app.state.primaryAction.value.to, '/explore')
  assert.equal(app.state.primaryAction.value.label, '探索公开课程')
  app.user.isLoggedIn = true
  assert.equal(app.state.primaryAction.value.to, '/kb')
  assert.equal(app.state.primaryAction.value.label, '进入学习空间')
  app.user.isLoggedIn = false
  assert.equal(app.state.primaryAction.value.to, '/explore')
})

test('手机首页先显示4个常用工具，展开和筛选切换不遗漏或混入其他分组', async (t) => {
  const app = await home({ mobile: true })
  t.after(app.dispose)
  const s = app.state
  assert.deepEqual(Array.from(s.visibleModules.value, (item) => item.to), ['/kb', '/chat', '/exam', '/review'])
  assert.equal(s.canExpandModules.value, true)
  s.modulesExpanded.value = true
  assert.equal(s.visibleModules.value.length, 8)
  for (const [goal, expected] of [
    ['learn', ['/kb', '/chat', '/graph']],
    ['practice', ['/exam', '/review', '/analytics']],
    ['connect', ['/plan', '/community']]
  ]) {
    s.activeGoal.value = goal
    await tick()
    assert.equal(s.modulesExpanded.value, false)
    assert.equal(s.canExpandModules.value, false)
    assert.deepEqual(Array.from(s.visibleModules.value, (item) => item.to), expected)
    assert(s.moduleSummary.value.includes(String(expected.length)))
  }
  s.activeGoal.value = 'all'
  await tick()
  assert.equal(s.visibleModules.value.length, 4)
  s.modulesExpanded.value = true
  s.modulesExpanded.value = false
  assert.equal(s.visibleModules.value.length, 4)
})

test('桌面始终展示全部工具，跨断点切换与卸载正确处理手机状态', async () => {
  const app = await home()
  try {
    assert.equal(app.state.visibleModules.value.length, 8)
    assert.equal(app.state.canExpandModules.value, false)
    await app.mobile(true)
    assert.equal(app.state.visibleModules.value.length, 4)
    await app.mobile(false)
    assert.equal(app.state.visibleModules.value.length, 8)
    assert.equal(app.query.listenerCount(), 1)
  } finally { app.dispose() }
  assert.equal(app.query.listenerCount(), 0)
})

test('每段首页舞台内容连接对应的整理、问答和复习入口', async (t) => {
  const app = await showcase()
  t.after(app.dispose)
  for (const [index, to] of ['/kb', '/chat', '/review'].entries()) {
    app.state.select(index)
    assert.equal(app.state.current.value.to, to)
    assert(app.state.current.value.action.trim().length > 0)
  }
})

test('首页舞台手动前后切换闭环，选择画面重置进度且首尾索引安全', async (t) => {
  const app = await showcase()
  t.after(app.dispose)
  const { state: s, props, timer } = app
  assert(props.slides.length > 1)
  assert.equal(s.activeIndex.value, 0)
  s.previous()
  assert.equal(s.activeIndex.value, props.slides.length - 1)
  s.next()
  assert.equal(s.activeIndex.value, 0)
  await timer.advance(1000)
  assert(s.elapsed.value > 0)
  s.select(1)
  assert.equal(s.activeIndex.value, 1)
  assert.equal(s.elapsed.value, 0)
  assert.equal(s.current.value.id, props.slides[1].id)
  s.select(props.slides.length)
  assert.equal(s.activeIndex.value, 0)
  s.select(-1)
  assert.equal(s.activeIndex.value, props.slides.length - 1)
  assert(s.current.value)
})

test('首页舞台按间隔自动轮换，显式暂停保持画面并可恢复', async (t) => {
  const app = await showcase()
  t.after(app.dispose)
  const { state: s, props, timer } = app
  assert.equal(s.playing.value, true)
  await timer.advance(props.interval)
  assert.equal(s.activeIndex.value, 1)
  s.togglePause()
  await tick()
  assert.equal(s.paused.value, true)
  assert.equal(s.playing.value, false)
  const pausedIndex = s.activeIndex.value, pausedElapsed = s.elapsed.value
  await timer.advance(props.interval * 2)
  assert.equal(s.activeIndex.value, pausedIndex)
  assert.equal(s.elapsed.value, pausedElapsed)
  s.togglePause()
  await tick()
  assert.equal(s.playing.value, true)
  await timer.advance(props.interval)
  assert.equal(s.activeIndex.value, (pausedIndex + 1) % props.slides.length)
})

test('悬停或键盘焦点停留期间不自动换页，焦点在舞台内移动保持暂停', async (t) => {
  const app = await showcase()
  t.after(app.dispose)
  const { state: s, props, timer } = app
  s.hovered.value = true
  await tick()
  await timer.advance(props.interval * 2)
  assert.equal(s.activeIndex.value, 0)
  assert.equal(s.playing.value, false)
  s.focused.value = true
  s.hovered.value = false
  await tick()
  await timer.advance(props.interval)
  assert.equal(s.activeIndex.value, 0)
  s.handleFocusOut({ relatedTarget: app.innerFocus, currentTarget: app.surface })
  await tick()
  assert.equal(s.focused.value, true)
  s.handleFocusOut({ relatedTarget: {}, currentTarget: app.surface })
  await tick()
  assert.equal(s.focused.value, false)
  assert.equal(s.playing.value, true)
})

test('标签页隐藏、舞台离屏或关闭动效均暂停自动轮播，恢复后继续', async (t) => {
  const app = await showcase()
  t.after(app.dispose)
  const { state: s, props, timer } = app
  assert(app.observers.length > 0)
  assert(app.observers.some((observer) => observer.targets.has(app.surface)))
  for (const toggle of [app.hidden, (value) => app.intersect(!value), (value) => app.motion(!value)]) {
    await toggle(true)
    const before = s.activeIndex.value
    assert.equal(s.playing.value, false)
    await timer.advance(props.interval * 2)
    assert.equal(s.activeIndex.value, before)
    await toggle(false)
    assert.equal(s.playing.value, true)
    await timer.advance(props.interval)
    assert.equal(s.activeIndex.value, (before + 1) % props.slides.length)
  }
})

test('初始隐藏或关闭动效时不启动轮换，手动切换仍然可用', async (t) => {
  for (const options of [{ hidden: true }, { motion: false }]) {
    const app = await showcase(options)
    t.after(app.dispose)
    assert.equal(app.state.playing.value, false)
    await app.timer.advance(app.props.interval * 2)
    assert.equal(app.state.activeIndex.value, 0)
    app.state.next()
    assert.equal(app.state.activeIndex.value, 1)
  }
})

test('单项与空配置稳定显示且不启动自动轮换', async (t) => {
  const reference = await showcase()
  t.after(reference.dispose)
  for (const slides of [[], [reference.props.slides[0]]]) {
    const app = await showcase({ props: { slides } })
    t.after(app.dispose)
    const { state: s } = app
    assert.equal(s.playing.value, false)
    app.state.next()
    app.state.previous()
    app.state.select(12)
    await app.timer.advance(app.props.interval * 2)
    assert.equal(s.activeIndex.value, 0)
    assert.equal(s.current.value?.id, slides[0]?.id)
    assert.equal(s.position.value, slides.length ? '01 / 01' : '00 / 00')
    assert.equal(app.timer.count(), 0)
  }
})

test('替换为更短或空的配置会校正当前画面并停止无意义轮换', async (t) => {
  const app = await showcase()
  t.after(app.dispose)
  app.state.previous()
  assert.equal(app.state.activeIndex.value, app.props.slides.length - 1)
  const remaining = app.props.slides[0]
  app.props.slides = [remaining]
  await tick()
  assert.equal(app.state.activeIndex.value, 0)
  assert.equal(app.state.current.value.id, remaining.id)
  assert.equal(app.state.playing.value, false)
  assert.equal(app.timer.count(), 0)
  app.props.slides = []
  await tick()
  assert.equal(app.state.activeIndex.value, 0)
  assert.equal(app.state.current.value, undefined)
  assert.equal(app.state.position.value, '00 / 00')
})

test('触屏横向滑动可切换，短滑动、纵向滚动和鼠标操作不误切换', async (t) => {
  const app = await showcase()
  t.after(app.dispose)
  const { state: s, props } = app
  for (const [pointerType, clientX, clientY] of [
    ['touch', -25, 0], ['touch', -110, 120], ['mouse', -120, 0]
  ]) {
    s.startSwipe({ pointerType, clientX: 0, clientY: 0 })
    s.endSwipe({ pointerType, clientX, clientY })
    assert.equal(s.activeIndex.value, 0)
  }
  s.startSwipe({ pointerType: 'touch', pointerId: 1, clientX: 100, clientY: 20 })
  s.cancelSwipe()
  s.endSwipe({ pointerType: 'touch', pointerId: 1, clientX: 10, clientY: 25 })
  assert.equal(s.activeIndex.value, 0)
  s.startSwipe({ pointerType: 'touch', clientX: 100, clientY: 20 })
  s.endSwipe({ pointerType: 'touch', clientX: 10, clientY: 25 })
  assert.equal(s.activeIndex.value, 1)
  s.startSwipe({ pointerType: 'touch', clientX: 10, clientY: 20 })
  s.endSwipe({ pointerType: 'touch', clientX: 120, clientY: 25 })
  assert.equal(s.activeIndex.value, 0)
  s.startSwipe({ pointerType: 'touch', clientX: 10, clientY: 20 })
  s.endSwipe({ pointerType: 'touch', clientX: 120, clientY: 25 })
  assert.equal(s.activeIndex.value, props.slides.length - 1)
})

test('双指操作不覆盖主触点或触发错误切换', async (t) => {
  const app = await showcase()
  t.after(app.dispose)
  const { state: s } = app
  s.startSwipe({ pointerType: 'touch', pointerId: 1, isPrimary: true, clientX: 100, clientY: 10 })
  s.startSwipe({ pointerType: 'touch', pointerId: 2, isPrimary: false, clientX: 240, clientY: 10 })
  s.endSwipe({ pointerType: 'touch', pointerId: 2, isPrimary: false, clientX: 100, clientY: 10 })
  assert.equal(s.activeIndex.value, 0)
  s.endSwipe({ pointerType: 'touch', pointerId: 1, isPrimary: true, clientX: 100, clientY: 10 })
  assert.equal(s.activeIndex.value, 0)
})

test('视频跟随暂停、可见性与动效偏好启停，卸载停止播放', async (t) => {
  let plays = 0, pauses = 0
  const app = await showcase({ video: { play: async () => { plays++ }, pause: () => { pauses++ } } })
  t.after(app.dispose)
  assert(plays > 0)
  for (const toggle of [
    async () => { app.state.togglePause(); await tick() },
    app.hidden,
    (value) => app.motion(!value)
  ]) {
    const beforePauses = pauses, beforePlays = plays
    await toggle(true)
    assert.equal(pauses, beforePauses + 1)
    assert.equal(plays, beforePlays)
    await toggle(false)
    assert.equal(plays, beforePlays + 1)
  }
  const before = pauses
  app.dispose()
  assert.equal(pauses, before + 1)
})

test('浏览器拒绝视频自动播放时仍能操作与切换舞台', async (t) => {
  let attempts = 0
  const app = await showcase({ video: {
    play: async () => { attempts++; throw new Error('Autoplay denied') },
    pause() {}
  } })
  t.after(app.dispose)
  assert(attempts > 0)
  app.state.next()
  await tick()
  assert.equal(app.state.activeIndex.value, 1)
  app.state.togglePause()
  await tick()
  assert.equal(app.state.playing.value, false)
})

test('素材加载失败提示跨悬停、焦点与播放状态保留，仅切换素材后清除', async (t) => {
  for (const type of ['image', 'video']) {
    const app = await showcase({ props: { slides: [
      { id: 'failed-media', type, src: '/missing-media', title: '加载失败的素材' },
      { id: 'next-media', type, src: '/next-media', title: '下一段素材' }
    ] } })
    t.after(app.dispose)
    const { state: s } = app
    // The template's image/video error handler sets this ref on a load failure.
    s.mediaFailed.value = true
    for (const toggle of [
      async (value) => { s.hovered.value = value; await tick() },
      async (value) => { s.focused.value = value; await tick() },
      async (value) => { s.paused.value = value; await tick() },
      app.hidden,
      (value) => app.intersect(!value),
      (value) => app.motion(!value)
    ]) {
      await toggle(true)
      assert.equal(s.mediaFailed.value, true, type + ' load failure must remain visible while paused')
      await toggle(false)
      assert.equal(s.mediaFailed.value, true, type + ' load failure must remain visible after resuming')
    }
    s.next()
    await tick()
    assert.equal(s.mediaFailed.value, false)
  }
})

test('卸载释放轮播定时器、全局事件与可见性观察器', async () => {
  const app = await showcase()
  assert(app.timer.count() > 0)
  assert(app.window.listenerCount() > 0)
  assert(app.document.listenerCount() > 0)
  app.dispose()
  assert.equal(app.timer.count(), 0)
  assert.equal(app.window.listenerCount(), 0)
  assert.equal(app.document.listenerCount(), 0)
  assert(app.observers.every((observer) => observer.disconnected))
  const before = app.state.activeIndex.value
  await app.timer.advance(app.props.interval * 2)
  assert.equal(app.state.activeIndex.value, before)
})
