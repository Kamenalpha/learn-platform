// Run: node --experimental-vm-modules scripts/card-motion-check.mjs
// Executes production modules and compiled FloatingChat setup with real Vue state.
// Browser surfaces, lifecycle registration and animation timing are stubbed.
import fs from 'node:fs/promises'
import vm from 'node:vm'
import assert from 'node:assert/strict'
import { test } from 'node:test'
import { parse, compileScript } from '@vue/compiler-sfc'
import { nextTick, reactive, ref } from 'vue'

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

async function browser({ reduced = false, query = '', blockedStorage = false } = {}) {
  class Element {
    constructor(rect = { left: 24, top: 120, width: 240, height: 160 }) {
      this.rect = rect; this.children = []; this.style = {}; this.attributes = new Map(); this.target = ''
    }
    closest() { return this }
    querySelector() { return { textContent: '我的知识库' } }
    getBoundingClientRect() { return this.rect }
    hasAttribute(name) { return this.attributes.has(name) }
    setAttribute(name, value) { this.attributes.set(name, value) }
    append(child) { this.children.push(child); child.parent = this }
    remove() { if (this.parent) this.parent.children = this.parent.children.filter(child => child !== this) }
    focus() { this.focused = true }
  }
  const storage = new Map()
  const media = { ...listeners(), matches: reduced }
  const window = { ...listeners(), location: new URL('https://learn.test/' + query), innerHeight: 900, matchMedia: () => media }
  window.history = { state: null, replaceState(_state, _title, url) { window.location = new URL(url) } }
  const localStorage = {
    getItem: key => { if (blockedStorage) throw Error('Storage unavailable'); return storage.get(key) ?? null },
    setItem: (key, value) => { if (blockedStorage) throw Error('Storage unavailable'); storage.set(key, value) },
    removeItem: key => { if (blockedStorage) throw Error('Storage unavailable'); storage.delete(key) }
  }
  const surface = new Element({ left: 204, top: 88, width: 1000, height: 620 })
  const layer = new Element()
  const classes = new Set()
  const document = {
    ...listeners(), createElement: () => new Element(), querySelector: () => surface,
    documentElement: { classList: { toggle: (name, enabled) => enabled ? classes.add(name) : classes.delete(name) } }
  }
  const tweens = []
  const gsap = {
    set: (element, values) => Object.assign(element.style, values),
    to(element, values) {
      const tween = { element, values, done: false, killed: false,
        kill() { this.killed = true },
        progress(value) { if (value === 1) this.complete(); return this },
        complete() { if (!this.done && !this.killed) { this.done = true; values.onComplete() } }
      }
      tweens.push(tween)
      return tween
    }
  }
  const errors = []
  const context = vm.createContext({ window, document, localStorage, Element, URL, URLSearchParams, Event, console: { error: (...args) => errors.push(args) } })
  const motion = new vm.SourceTextModule(motionSource, { context, identifier: 'motionFx.js' })
  await motion.link(() => { throw Error('Unexpected motion dependency') })
  await motion.evaluate()
  const navigation = new vm.SourceTextModule(navigationSource, { context, identifier: 'cardNavigation.js' })
  const dependencies = {
    gsap: new vm.SyntheticModule(['default'], function () { this.setExport('default', gsap) }, { context }),
    vue: new vm.SyntheticModule(['nextTick'], function () { this.setExport('nextTick', async () => {}) }, { context }),
    './motionFx': motion
  }
  await navigation.link(name => dependencies[name])
  await navigation.evaluate()
  const pushes = []
  const router = { currentRoute: { value: { fullPath: '/' } }, push: async to => { pushes.push(to); router.currentRoute.value.fullPath = to } }
  const dispose = navigation.namespace.installCardNavigation(router, layer)
  const click = (options = {}) => {
    const link = new Element()
    link.href = 'https://learn.test/kb'
    const event = { type: 'click', target: link, button: 0, defaultPrevented: false,
      preventDefault() { this.defaultPrevented = true }, ...options }
    const jobs = document.dispatchEvent(event)
    return { event, jobs }
  }
  const drain = async () => {
    for (let i = 0; i < 10; i++) { tweens.forEach(tween => tween.complete()); await tick() }
  }
  return { motion: motion.namespace, router, pushes, click, drain, tweens, layer, surface, window, storage, media, classes, dispose, Element, errors }
}

test('修饰键、下载、外链、新窗口和当前路由保持原生链接行为', async () => {
  const app = await browser()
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

test('快速连续点击只进入一次，完成后释放图层与下一次导航', async () => {
  const app = await browser()
  app.click(); app.click()
  await app.drain()
  assert.equal(app.pushes.length, 1)
  assert.equal(app.layer.children.length, 0)
  assert.equal(app.surface.focused, true)
  app.router.currentRoute.value.fullPath = '/'
  app.click(); await app.drain()
  assert.equal(app.pushes.length, 2)
  app.dispose()
})

test('路由返回失败和抛错都释放状态，后续可再次进入', async () => {
  for (const thrown of [false, true]) {
    const app = await browser()
    app.router.push = async () => { if (thrown) throw Error('Route load failed'); return { type: 4 } }
    app.click(); await app.drain()
    assert.equal(app.layer.children.length, 0)
    app.router.push = async to => app.pushes.push(to)
    app.click(); await app.drain()
    assert.equal(app.pushes.length, 1)
    app.dispose()
  }
})

test('卡片按压期间选择其它模块，旧导航不覆盖用户的新选择', async () => {
  const app = await browser()
  app.click()
  await app.router.push('/plan')
  await app.drain()
  assert.deepEqual(app.pushes, ['/plan'])
  assert.equal(app.layer.children.length, 0)
  app.dispose()
})

test('浏览器返回与卸载取消待播放动画，不留下图层', async () => {
  for (const dispose of [false, true]) {
    const app = await browser()
    const { jobs } = app.click()
    if (dispose) app.dispose()
    else app.window.dispatchEvent({ type: 'popstate' })
    await Promise.all(jobs)
    assert.equal(app.pushes.length, 0)
    assert.equal(app.layer.children.length, 0)
    app.dispose()
  }
})

test('减少动画直接导航；偏好切换清除 URL 覆盖且同步 CSS 状态', async () => {
  const app = await browser({ reduced: true, query: '?motion=on' })
  assert.equal(app.motion.motionEnabled(), true)
  app.motion.setMotionPreference('off')
  assert.equal(app.window.location.search, '')
  assert.equal(app.motion.motionEnabled(), false)
  app.click(); await tick()
  assert.equal(app.pushes.length, 1)
  assert.equal(app.tweens.length, 0)
  app.motion.setMotionPreference('system')
  assert.equal(app.motion.motionPreference(), 'system')
  app.media.matches = false
  app.media.dispatchEvent({ type: 'change' })
  assert.equal(app.classes.has('fx-on'), true)
  app.dispose()
})

test('零尺寸卡片仍可导航，不产生无限缩放', async () => {
  const app = await browser()
  const link = new app.Element({ left: 0, top: 0, width: 0, height: 0 })
  link.href = 'https://learn.test/kb'
  app.click({ target: link }); await app.drain()
  assert.equal(app.pushes.length, 1)
  assert.equal(app.layer.children.length, 0)
  assert(app.tweens.every(tween => [tween.values.scaleX ?? 1, tween.values.scaleY ?? 1].every(Number.isFinite)))
  app.dispose()
})

test('转场中关闭动画立即结束当前动画，并跳过后续动画', async () => {
  const app = await browser()
  app.click()
  app.motion.setMotionPreference('off')
  await app.drain()
  assert.equal(app.pushes.length, 1)
  assert.equal(app.layer.children.length, 0)
  assert(app.tweens.length <= 1)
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
