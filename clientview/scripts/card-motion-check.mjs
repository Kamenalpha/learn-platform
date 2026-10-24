// Run: node --experimental-vm-modules scripts/card-motion-check.mjs
// Executes production modules and compiled FloatingChat setup with real Vue state.
// Browser surfaces, lifecycle registration and animation timing are stubbed.
import fs from 'node:fs/promises'
import vm from 'node:vm'
import assert from 'node:assert/strict'
import { test } from 'node:test'
import { parse, compileScript } from '@vue/compiler-sfc'
import { nextTick, reactive, ref } from 'vue'
import { createMemoryHistory, createRouter } from 'vue-router'

const motionSource = await fs.readFile(new URL('../src/utils/motionFx.js', import.meta.url), 'utf8')
const navigationSource = await fs.readFile(new URL('../src/utils/cardNavigation.js', import.meta.url), 'utf8')
const floatingSource = await fs.readFile(new URL('../src/components/FloatingChat.vue', import.meta.url), 'utf8')
const floatingScript = compileScript(parse(floatingSource).descriptor, { id: 'floating-check' }).content
const tick = async () => { for (let i = 0; i < 8; i++) await Promise.resolve() }

const listeners = () => {
  const entries = new Map()
  return {
    addEventListener(type, fn) { const list = entries.get(type) || []; list.push(fn); entries.set(type, list) },
    removeEventListener(type, fn) { entries.set(type, (entries.get(type) || []).filter(item => item !== fn)) },
    dispatchEvent(event) { return (entries.get(event.type) || []).map(fn => fn(event)) },
    listenerCount(type) { return (entries.get(type) || []).length }
  }
}

const deferred = () => {
  let resolve, reject
  const promise = new Promise((done, fail) => { resolve = done; reject = fail })
  return { promise, resolve, reject }
}

async function browser({ reduced = false, query = '', blockedStorage = false, supported = true,
  hidden = false, width = 1440, initial = false, startThrows = false, holdUpdate = false, rejectReady = false,
  rejectFinished = false, animations = [], realRouter = false } = {}) {
  class Element {
    constructor(tagName = 'MAIN') {
      this.tagName = tagName; this.children = []; this.style = {}; this.attributes = new Map()
      this.target = ''; this.isConnected = true; this.isContentEditable = false
    }
    closest(selector) { return this.matches(selector) ? this : null }
    matches(selector) {
      return selector.split(',').some((item) =>
        item.trim().toLowerCase() === this.tagName.toLowerCase() ||
        (item.includes('contenteditable') && this.isContentEditable))
    }
    hasAttribute(name) { return this.attributes.has(name) }
    setAttribute(name, value) { this.attributes.set(name, value) }
    getAttribute(name) { return this.attributes.get(name) ?? null }
    removeAttribute(name) { this.attributes.delete(name) }
    contains(target) { return this === target || this.children.includes(target) }
    getAnimations() { return animations }
    focus() { this.focused = true; document.activeElement = this }
  }
  const storage = new Map()
  const media = { ...listeners(), matches: reduced }
  const window = { ...listeners(), location: new URL('https://learn.test/' + query), innerHeight: 900, innerWidth: width,
    matchMedia: (value) => value.includes('prefers-reduced-motion') ? media : { ...listeners(), matches: width < 768 } }
  window.history = { state: null, replaceState(_state, _title, url) { window.location = new URL(url) } }
  const localStorage = {
    getItem: key => { if (blockedStorage) throw Error('Storage unavailable'); return storage.get(key) ?? null },
    setItem: (key, value) => { if (blockedStorage) throw Error('Storage unavailable'); storage.set(key, value) },
    removeItem: key => { if (blockedStorage) throw Error('Storage unavailable'); storage.delete(key) }
  }
  const surface = new Element(), body = new Element('BODY')
  const classes = new Set()
  const document = {
    ...listeners(), hidden, body, activeElement: body, querySelector: () => surface,
    documentElement: { classList: {
      add: (...names) => names.forEach(name => classes.add(name)),
      remove: (...names) => names.forEach(name => classes.delete(name)),
      contains: name => classes.has(name),
      toggle: (name, enabled) => enabled ? classes.add(name) : classes.delete(name)
    } }
  }
  const frames = new Map(), timers = new Map(), transitions = []
  let taskId = 0
  const requestAnimationFrame = callback => { const id = ++taskId; frames.set(id, callback); return id }
  const cancelAnimationFrame = id => frames.delete(id)
  const setTimeout = (callback, delay) => { const id = ++taskId; timers.set(id, { callback, delay }); return id }
  const clearTimeout = id => timers.delete(id)
  Object.assign(window, { requestAnimationFrame, cancelAnimationFrame, setTimeout, clearTimeout })
  if (supported) document.startViewTransition = callback => {
    if (startThrows) throw new Error('View transition unavailable')
    const ready = deferred(), updated = deferred(), finished = deferred()
    let started = false, done = false
    const transition = {
      ready: ready.promise, updateCallbackDone: updated.promise, finished: finished.promise,
      skipped: false, updateStarted: false, updateDone: false,
      runUpdate() {
        if (started) return
        started = true; transition.updateStarted = true
        Promise.resolve().then(callback).then(() => {
          done = true; transition.updateDone = true; updated.resolve()
          if (transition.skipped || rejectReady) ready.reject(new Error('Transition skipped'))
          else ready.resolve()
          if (transition.skipped) finished.resolve()
        }, error => { done = true; updated.reject(error); ready.reject(error); finished.reject(error) })
      },
      skipTransition() {
        transition.skipped = true
        transition.runUpdate()
        if (done) finished.resolve()
      },
      finish() {
        assert(done, 'Native transition cannot finish before its DOM update')
        if (rejectFinished) finished.reject(new Error('Animation aborted'))
        else finished.resolve()
      }
    }
    transitions.push(transition)
    if (!holdUpdate) transition.runUpdate()
    return transition
  }
  const errors = []
  const context = vm.createContext({
    window, document, localStorage, Element, HTMLElement: Element, URL, URLSearchParams, Event,
    requestAnimationFrame, cancelAnimationFrame, setTimeout, clearTimeout,
    console: { error: (...args) => errors.push(args), warn: (...args) => errors.push(args) }
  })
  const motion = new vm.SourceTextModule(motionSource, { context, identifier: 'motionFx.js' })
  await motion.link(() => { throw Error('Unexpected motion dependency') })
  await motion.evaluate()
  const navigation = new vm.SourceTextModule(navigationSource, { context, identifier: 'cardNavigation.js' })
  const dependencies = {
    vue: new vm.SyntheticModule(['nextTick'], function () { this.setExport('nextTick', async () => {}) }, { context }),
    './motionFx': motion
  }
  await navigation.link(name => { assert(dependencies[name], 'Unexpected navigation dependency: ' + name); return dependencies[name] })
  await navigation.evaluate()
  const hooks = { beforeEach: new Set(), beforeResolve: new Set(), afterEach: new Set(), onError: new Set(), history: new Set() }
  const addHook = name => callback => { hooks[name].add(callback); return () => hooks[name].delete(callback) }
  const route = (path, matched = true) => ({ fullPath: path, path: path.split(/[?#]/)[0],
    matched: matched ? (/^\/(kb|chat|plan)(?:[/?#]|$)/.test(path) ? [{}, {}] : [{}]) : [] })
  const pushes = []
  let navigationId = 0
  let router = {
    currentRoute: { value: route('/', !initial) }, options: { history: { listen: addHook('history') } },
    beforeEach: addHook('beforeEach'), beforeResolve: addHook('beforeResolve'),
    afterEach: addHook('afterEach'), onError: addHook('onError'),
    async push(path, options = {}) {
      pushes.push(path)
      const id = ++navigationId, to = route(path), from = router.currentRoute.value
      for (const guard of [...hooks.beforeEach, ...hooks.beforeResolve]) await guard(to, from)
      if (options.error) {
        hooks.onError.forEach(callback => callback(options.error, to, from))
        throw options.error
      }
      if (options.redirect) return router.push(options.redirect)
      const failure = options.failure || (id !== navigationId ? { type: 8 } : undefined)
      if (!failure) router.currentRoute.value = to
      hooks.afterEach.forEach(callback => callback(to, from, failure))
      return failure
    }
  }
  if (realRouter) {
    router = createRouter({
      history: createMemoryHistory(),
      routes: ['/', '/plan', '/kb', '/login'].map(path => ({ path, component: { render: () => null } }))
    })
    await router.push('/')
  }
  const disposeNavigation = navigation.namespace.installCardNavigation(router)
  const dispose = () => { disposeNavigation(); if (realRouter) router.options.history.destroy() }
  const click = (options = {}) => {
    const link = new Element('A')
    link.href = 'https://learn.test/kb'
    const event = { type: 'click', target: link, button: 0, defaultPrevented: false,
      preventDefault() { this.defaultPrevented = true }, ...options }
    const jobs = document.dispatchEvent(event)
    return { event, jobs }
  }
  const drain = async () => {
    for (let i = 0; i < 12; i++) {
      await tick()
      for (const [id, task] of [...timers]) {
        if (task.delay === 0) { timers.delete(id); task.callback() }
      }
      // Native view-transition update callbacks suppress rendering. Advancing RAF
      // here would hide a real update-callback ↔ animation-frame deadlock.
      if (!transitions.some(transition => transition.updateStarted && !transition.updateDone && !transition.skipped)) {
        const pending = [...frames.values()]; frames.clear(); pending.forEach(callback => callback(0))
      }
    }
  }
  const finish = async () => {
    await drain()
    transitions.filter(transition => transition.updateDone).forEach(transition => transition.finish())
    await drain()
  }
  return { motion: motion.namespace, router, pushes, click, drain, finish, timers, frames, transitions,
    surface, document, window, storage, media, classes, hooks, dispose, Element, errors }
}

test('原生页面转场不拦截链接点击，修饰键与下载保留浏览器语义', async () => {
  const app = await browser()
  assert.equal(app.document.listenerCount('click'), 0)
  for (const extra of [{ ctrlKey: true }, { metaKey: true }, { altKey: true }, { shiftKey: true }, { button: 1 }]) {
    assert.equal(app.click(extra).event.defaultPrevented, false)
  }
  for (const kind of ['download', 'external', 'blank', 'current']) {
    const link = new app.Element()
    link.href = kind === 'external' ? 'https://other.test/kb' : kind === 'current' ? 'https://learn.test/' : 'https://learn.test/kb'
    if (kind === 'download') link.setAttribute('download', '')
    if (kind === 'blank') link.target = '_blank'
    assert.equal(app.click({ target: link }).event.defaultPrevented, false)
  }
  assert.equal(app.pushes.length, 0)
  app.dispose()
})

test('原生转场先放行导航守卫，捕获暂停渲染时仍能完成DOM更新', async () => {
  const app = await browser()
  let settled = false
  const navigation = app.router.push('/kb').then(() => { settled = true })
  await app.drain()
  assert.equal(settled, true, 'Router must not wait for animation completion')
  await navigation
  assert.equal(app.router.currentRoute.value.path, '/kb')
  assert.equal(app.transitions.length, 1)
  assert.equal(app.transitions[0].updateDone, true)
  assert.equal(app.classes.has('page-turning'), true)
  await app.finish()
  assert.equal(app.classes.has('page-turning'), false)
  app.dispose()
})

test('首次导航、同路径锚点或query、关闭动效、隐藏页和无原生API均直接放行', async () => {
  for (const options of [{ initial: true }, { reduced: true }, { hidden: true }, { supported: false }]) {
    const app = await browser(options)
    let settled = false
    const job = app.router.push('/kb').then(() => { settled = true })
    await app.drain()
    assert.equal(settled, true)
    await job
    assert.equal(app.transitions.length, 0)
    app.dispose()
  }
  const app = await browser()
  await app.router.push('/?sort=recent#resources')
  assert.equal(app.transitions.length, 0)
  app.dispose()
})

test('路由失败与异常取消捕获，后续导航仍可完成', async () => {
  for (const options of [{ failure: { type: 4 } }, { error: new Error('Route load failed') }]) {
    const app = await browser()
    const first = app.router.push('/kb', options).catch(error => error)
    await app.drain()
    await first
    assert.equal(app.transitions[0].skipped, true)
    assert.equal(app.classes.has('page-turning'), false)
    const retry = app.router.push('/plan')
    await app.finish()
    await retry
    assert.equal(app.router.currentRoute.value.path, '/plan')
    app.dispose()
  }
})

test('新导航取消旧捕获，旧导航收尾不能清除新转场状态', async () => {
  const app = await browser({ holdUpdate: true })
  const first = app.router.push('/kb')
  await tick()
  const second = app.router.push('/plan')
  await tick()
  assert.equal(app.transitions[0].skipped, true)
  app.transitions.at(-1).runUpdate()
  await app.drain()
  await Promise.all([first, second])
  assert.equal(app.router.currentRoute.value.path, '/plan')
  assert.equal(app.classes.has('page-turning'), true)
  await app.finish()
  assert.equal(app.classes.has('page-turning'), false)
  app.dispose()
})

test('路由重定向取消旧动画并由实际目的页完成转场', async () => {
  const app = await browser()
  const job = app.router.push('/kb', { redirect: '/login?redirect=/kb' })
  await app.finish()
  await job
  assert.equal(app.router.currentRoute.value.path, '/login')
  assert.equal(app.transitions[0].skipped, true)
  assert.equal(app.classes.has('page-turning'), false)
  app.dispose()
})

test('原生API抛错或ready/finished拒绝时导航回退成功且不泄漏状态', async () => {
  for (const options of [{ startThrows: true }, { rejectReady: true }, { rejectFinished: true }]) {
    const app = await browser(options)
    let settled = false
    const job = app.router.push('/kb').then(() => { settled = true })
    await app.finish()
    assert.equal(settled, true)
    await job
    assert.equal(app.router.currentRoute.value.path, '/kb')
    assert.equal(app.classes.has('page-turning'), false)
    app.dispose()
  }
})

test('关闭动效、隐藏页面、窗口resize或卸载释放捕获与布局等待，导航不挂起', async () => {
  for (const cancel of [
    app => app.motion.setMotionPreference('off'),
    app => { app.document.hidden = true; app.document.dispatchEvent({ type: 'visibilitychange' }) },
    app => app.window.dispatchEvent({ type: 'resize' }),
    app => app.dispose()
  ]) {
    for (const holdUpdate of [true, false]) {
      const app = await browser({ holdUpdate })
      let settled = false
      const job = app.router.push('/kb').then(() => { settled = true })
      await tick()
      if (!holdUpdate) assert.equal(app.timers.size, 1, 'Exercise cancellation during pending layout task')
      cancel(app)
      await app.drain()
      assert.equal(settled, true, 'Cancelled transition must release the router guard')
      await job
      assert.equal(app.transitions[0].skipped, true)
      assert.equal(app.classes.has('page-turning'), false)
      assert.equal(app.frames.size, 0)
      assert.equal(app.timers.size, 0)
      app.dispose()
    }
  }
})

test('历史返回仅使下一次转场反向，工作区内切换设置紧凑态且完成后清理', async () => {
  const app = await browser({ width: 600 })
  app.hooks.history.forEach(callback => callback('/kb', '/', { direction: 'back', type: 'pop' }))
  const back = app.router.push('/kb')
  await app.drain()
  assert.equal(app.classes.has('page-turn-back'), true)
  assert.equal(app.classes.has('page-turn-compact'), false)
  await app.finish()
  await back
  const next = app.router.push('/plan')
  await app.drain()
  assert.equal(app.classes.has('page-turn-back'), false)
  assert.equal(app.classes.has('page-turn-compact'), true)
  await app.finish()
  await next
  assert.equal(app.classes.has('page-turn-compact'), false)
  app.dispose()
})

test('旧导航尚在捕获时历史返回仍按新导航的后退方向播放', async () => {
  const app = await browser({ holdUpdate: true })
  const first = app.router.push('/kb')
  await tick()
  app.hooks.history.forEach(callback => callback('/plan', '/', { direction: 'back', type: 'pop' }))
  const back = app.router.push('/plan')
  await tick()
  app.transitions.at(-1).runUpdate()
  await app.drain()
  await Promise.all([first, back])
  assert.equal(app.router.currentRoute.value.path, '/plan')
  assert.equal(app.classes.has('page-turn-back'), true)
  await app.finish()
  app.dispose()
})

test('真实VueRouter取消未提交导航后，历史返回方向不被旧afterEach覆盖', async (t) => {
  const app = await browser({ realRouter: true, holdUpdate: true })
  t.after(app.dispose)
  const plan = app.router.push('/plan')
  await app.drain()
  app.transitions.at(-1).runUpdate()
  await app.finish()
  await plan
  assert.equal(app.router.currentRoute.value.path, '/plan')
  const pending = app.router.push('/kb')
  await app.drain()
  assert.equal(app.transitions.at(-1).updateStarted, false)
  app.router.back()
  await app.drain()
  assert.equal(app.transitions.length, 3)
  assert.equal(app.transitions[1].skipped, true)
  assert.equal(app.classes.has('page-turn-back'), true, 'The pending history navigation owns its backward direction')
  app.transitions.at(-1).runUpdate()
  await app.finish()
  const failure = await pending
  assert.equal(failure.type, 8)
  assert.equal(app.router.currentRoute.value.path, '/')
  assert.equal(app.classes.has('page-turning'), false)
})

test('真实历史返回被守卫取消或重定向后，普通push和重复导航不残留后退方向', async (t) => {
  for (const redirect of [false, true]) {
    const app = await browser({ realRouter: true })
    t.after(app.dispose)
    const plan = app.router.push('/plan')
    await app.finish()
    await plan
    const offGuard = app.router.beforeEach(to => {
      if (to.path === '/') return redirect ? '/login' : false
    })
    app.router.back()
    await app.drain()
    assert.equal(app.router.currentRoute.value.path, redirect ? '/login' : '/plan')
    assert.equal(app.classes.has('page-turn-back'), false)
    await app.finish()
    offGuard()
    await app.router.push(app.router.currentRoute.value.fullPath)
    const next = app.router.push('/kb')
    await app.drain()
    assert.equal(app.classes.has('page-turn-back'), false)
    await app.finish()
    await next
    assert.equal(app.router.currentRoute.value.path, '/kb')
  }
})

test('新内容有限入场动画先结束再捕获，无限动画不被finish', async () => {
  let finiteFinished = 0, infiniteFinished = 0
  const app = await browser({ animations: [
    { effect: { getTiming: () => ({ iterations: 1 }) }, finish() { finiteFinished++ } },
    { effect: { getTiming: () => ({ iterations: Infinity }) }, finish() { infiniteFinished++ } },
    { effect: { getTiming: () => ({ iterations: 1 }) }, finish() { throw new Error('No finite end') } }
  ] })
  const job = app.router.push('/kb')
  await app.drain()
  await job
  assert.equal(finiteFinished, 1)
  assert.equal(infiniteFinished, 0)
  assert.equal(app.transitions[0].updateDone, true)
  await app.finish()
  app.dispose()
})

test('目的页输入已获得焦点时转场完成不抢焦点', async () => {
  for (const tagName of ['INPUT', 'TEXTAREA', 'SELECT']) {
    const app = await browser()
    const job = app.router.push('/kb')
    await app.drain()
    const input = new app.Element(tagName)
    app.document.activeElement = input
    await app.finish()
    await job
    assert.equal(app.document.activeElement, input)
    app.dispose()
  }
})

test('卸载移除所有路由和浏览器监听，清理帧与布局定时任务', async () => {
  const app = await browser()
  const job = app.router.push('/kb')
  await app.drain()
  app.dispose()
  await app.drain()
  await job
  for (const hooks of Object.values(app.hooks)) assert.equal(hooks.size, 0)
  for (const type of ['motionchange', 'resize', 'popstate']) assert.equal(app.window.listenerCount(type), 0)
  assert.equal(app.document.listenerCount('visibilitychange'), 0)
  assert.equal(app.frames.size, 0)
  assert.equal(app.timers.size, 0)
  assert.equal(app.classes.has('page-turning'), false)
})

test('减少动画直接导航；偏好切换清除 URL 覆盖且同步 CSS 状态', async () => {
  const app = await browser({ reduced: true, query: '?motion=on' })
  assert.equal(app.motion.motionEnabled(), true)
  app.motion.setMotionPreference('off')
  assert.equal(app.window.location.search, '')
  assert.equal(app.motion.motionEnabled(), false)
  await app.router.push('/kb')
  assert.equal(app.pushes.length, 1)
  assert.equal(app.transitions.length, 0)
  app.motion.setMotionPreference('system')
  assert.equal(app.motion.motionPreference(), 'system')
  app.media.matches = false
  app.media.dispatchEvent({ type: 'change' })
  assert.equal(app.classes.has('fx-on'), true)
  app.dispose()
})

test('本地存储不可用时仍遵循显式 URL 动效偏好', async () => {
  const app = await browser({ reduced: true, query: '?motion=on', blockedStorage: true })
  assert.equal(app.motion.motionEnabled(), true)
  app.dispose()
})

async function floatingChat({ width = 320, height = 740, saved = null, blockedStorage = false } = {}) {
  const mounted = [], unmounted = []
  const window = { ...listeners(), innerWidth: width, innerHeight: height }
  const localStorage = {
    getItem() { if (blockedStorage) throw Error('Storage unavailable'); return saved },
    setItem() { if (blockedStorage) throw Error('Storage unavailable') }
  }
  const context = vm.createContext({ window, localStorage })
  const component = new vm.SourceTextModule(floatingScript, { context, identifier: 'FloatingChat.vue' })
  const dependencies = {
    vue: new vm.SyntheticModule(['nextTick', 'onMounted', 'onBeforeUnmount', 'reactive', 'ref'], function () {
      this.setExport('nextTick', nextTick)
      this.setExport('onMounted', fn => mounted.push(fn))
      this.setExport('onBeforeUnmount', fn => unmounted.push(fn))
      this.setExport('reactive', reactive)
      this.setExport('ref', ref)
    }, { context }),
    '../views/Chat.vue': new vm.SyntheticModule(['default'], function () { this.setExport('default', {}) }, { context }),
    '@element-plus/icons-vue': new vm.SyntheticModule(['MagicStick', 'Close'], function () {
      this.setExport('MagicStick', {}); this.setExport('Close', {})
    }, { context })
  }
  await component.link(name => dependencies[name])
  await component.evaluate()
  const state = component.namespace.default.setup({}, { expose() {} })
  mounted.forEach(fn => fn())
  return {
    state, window,
    resize(w, h) { window.innerWidth = w; window.innerHeight = h; window.dispatchEvent({ type: 'resize' }) },
    dispose() { unmounted.forEach(fn => fn()) }
  }
}

const assertFloatingVisible = ({ state, window }) => {
  const { dlg, ball, BALL_W, BALL_H } = state
  for (const [name, rect] of [
    ['dialog', dlg], ['ball', { ...ball, w: BALL_W, h: BALL_H }]
  ]) {
    for (const key of ['x', 'y', 'w', 'h']) assert(Number.isFinite(rect[key]), `${name}.${key} must be finite`)
    assert(rect.w > 0 && rect.h > 0, `${name} must have a visible size`)
    assert(rect.x >= 0 && rect.y >= 0, `${name} must stay above the viewport's origin`)
    assert(rect.x + rect.w <= window.innerWidth, `${name} right edge leaves viewport`)
    assert(rect.y + rect.h <= window.innerHeight, `${name} bottom edge leaves viewport`)
  }
}

test('浮动问答实际 SFC 初始化适配 320/340px 小屏与 280px 高视口', async () => {
  for (const [width, height] of [[320, 740], [340, 740], [320, 280], [340, 280]]) {
    const app = await floatingChat({ width, height })
    assertFloatingVisible(app)
    assert.equal(app.window.listenerCount('resize'), 1)
    app.dispose()
    assert.equal(app.window.listenerCount('resize'), 0)
  }
})

test('浮动问答恢复旧坐标、坏存储和不可用存储后仍完整可见', async () => {
  for (const options of [
    { saved: '{broken' },
    { saved: JSON.stringify({ ball: { x: 1400, y: 860 }, dlg: { x: 900, y: 700, w: 900, h: 900 } }) },
    { saved: JSON.stringify({ ball: { x: 'Infinity', y: '-Infinity' }, dlg: { x: 'invalid', y: null, w: 'invalid', h: -200 } }) },
    { saved: JSON.stringify({ ball: {}, dlg: {} }) },
    { blockedStorage: true }
  ]) {
    const app = await floatingChat(options)
    assertFloatingVisible(app)
    app.dispose()
  }
  const saved = { ball: { x: 1100, y: 800 }, dlg: { x: 100, y: 50, w: 420, h: 560 } }
  const app = await floatingChat({ width: 1440, height: 900, saved: JSON.stringify(saved) })
  assert.deepEqual({ ...app.state.ball }, saved.ball)
  assert.deepEqual({ ...app.state.dlg }, saved.dlg)
  app.dispose()
})

test('浮动问答在 1440→320→768 resize 后保留可见几何且卸载监听', async () => {
  const app = await floatingChat({ width: 1440, height: 900 })
  assertFloatingVisible(app)
  app.resize(320, 740)
  assertFloatingVisible(app)
  app.resize(768, 900)
  assertFloatingVisible(app)
  app.resize(340, 280)
  assertFloatingVisible(app)
  app.dispose()
  assert.equal(app.window.listenerCount('resize'), 0)
  const geometry = { ...app.state.dlg }
  app.resize(1440, 900)
  assert.deepEqual({ ...app.state.dlg }, geometry)
})

test('浮动问答拖动和缩放操作不会把球或对话框带出视口', async () => {
  for (const [width, height] of [[320, 740], [340, 280], [768, 900]]) {
    const app = await floatingChat({ width, height })
    for (const action of ['startBallDrag', 'startDlgDrag', 'startResize']) {
      for (const distance of [-10000, 10000]) {
        app.state[action]({ clientX: 0, clientY: 0, target: { closest: () => null }, preventDefault() {}, stopPropagation() {} })
        app.window.dispatchEvent({ type: 'mousemove', clientX: distance, clientY: distance })
        assertFloatingVisible(app)
        app.window.dispatchEvent({ type: 'mouseup' })
        assert.equal(app.window.listenerCount('mousemove'), 0)
        assert.equal(app.window.listenerCount('mouseup'), 0)
      }
    }
    app.dispose()
  }
})
