// Run: node --experimental-vm-modules --test scripts/navigation-shell-check.mjs
// Executes the production SFC setup with Vue reactivity. DOM geometry and
// lifecycle registration are substituted; browser layout is verified separately.
import assert from 'node:assert/strict'
import fs from 'node:fs/promises'
import vm from 'node:vm'
import { test } from 'node:test'
import * as Vue from 'vue'
import * as icons from '@element-plus/icons-vue'
import { parse, compileScript } from '@vue/compiler-sfc'

const files = ['src/components/PublicHeader.vue', 'src/layout/MainLayout.vue']
const scripts = Object.fromEntries(await Promise.all(files.map(async (file) => {
  const source = await fs.readFile(new URL('../' + file, import.meta.url), 'utf8')
  return [file, compileScript(parse(source).descriptor, { id: file }).content]
})))
const tick = async () => { for (let i = 0; i < 4; i++) await Vue.nextTick() }

async function setup(file, { observer = true } = {}) {
  const mounted = [], unmounted = [], observers = []
  const user = Vue.reactive({ isAdmin: false, isLoggedIn: false, userInfo: { nickname: '学习者' } })
  const route = Vue.reactive({ path: '/', hash: '' })
  const router = { currentRoute: Vue.ref({ path: '/kb', meta: { title: '我的知识库' } }) }
  const props = Vue.reactive({ active: '' })
  const workspace = { scrollTop: 0 }
  class ResizeObserver {
    constructor(callback) { this.callback = callback; this.targets = []; this.disconnected = false; observers.push(this) }
    observe(target) { this.targets.push(target) }
    disconnect() { this.disconnected = true; this.targets = [] }
    notify() { if (!this.disconnected) this.callback() }
  }
  const context = vm.createContext({
    requestAnimationFrame: (fn) => fn(),
    document: { getElementById: (id) => id === 'workspace-content' ? workspace : null },
    ...(observer ? { ResizeObserver } : {})
  })
  const imports = {
    vue: { ...Vue, onMounted: (fn) => mounted.push(fn), onBeforeUnmount: (fn) => unmounted.push(fn) },
    'vue-router': { useRoute: () => route, useRouter: () => router },
    '@element-plus/icons-vue': icons,
    '../store/user': { useUserStore: () => user },
    './MotionControl.vue': { default: {} },
    '../components/MotionControl.vue': { default: {} },
    '../components/FloatingChat.vue': { default: {} }
  }
  const module = new vm.SourceTextModule(scripts[file], { context, identifier: file })
  await module.link((name) => {
    const values = imports[name]
    assert(values, 'Unexpected import: ' + name)
    return new vm.SyntheticModule(Object.keys(values), function () {
      for (const [key, value] of Object.entries(values)) this.setExport(key, value)
    }, { context })
  })
  await module.evaluate()
  const scope = Vue.effectScope()
  const state = scope.run(() => module.namespace.default.setup(props, { expose() {} }))
  return {
    state, user, route, router, props, observers, workspace,
    mount: () => mounted.forEach((fn) => fn()),
    dispose: () => { unmounted.forEach((fn) => fn()); scope.stop() }
  }
}

function navigation() {
  const link = { offsetLeft: 0, offsetTop: 8, offsetWidth: 196, offsetHeight: 44 }
  const nav = Vue.markRaw({
    querySelector: () => link,
  })
  return { nav, link }
}

test('公共导航按页面与hash精确选中，首页不会同时标记两个入口', async () => {
  const app = await setup(files[0])
  try {
    for (const [path, hash, label] of [
      ['/', '', '首页'], ['/', '#features', '平台模块'], ['/', '#path', '学习路径'],
      ['/news', '', '知识资讯'], ['/explore', '', '公开资源']
    ]) {
      Object.assign(app.route, { path, hash })
      assert.deepEqual(Array.from(app.state.links.filter(app.state.isActive), (item) => item.label), [label])
    }
    app.props.active = '/'
    app.route.hash = '#features'
    assert.equal(app.state.links.filter(app.state.isActive)[0].label, '平台模块')
    app.route.hash = '#missing'
    assert.equal(app.state.links.filter(app.state.isActive).length, 0)
  } finally { app.dispose() }
})

test('工作台保留13个普通入口，只有管理员增加5个管理入口', async () => {
  const app = await setup(files[1])
  try {
    const paths = () => Array.from(app.state.navGroups.value, (group) => Array.from(group.items, (item) => item.path)).flat()
    const regular = ['/kb', '/graph', '/assistant', '/chat', '/plan', '/exam', '/review', '/project',
      '/news', '/explore', '/community', '/analytics', '/history']
    assert.deepEqual(paths(), regular)
    assert.equal(app.state.currentGroup.value, '知识中心')
    app.user.isAdmin = true
    assert.deepEqual(paths(), [...regular, '/admin/stats', '/admin/review', '/admin/kb', '/admin/kb-debug', '/admin/users'])
    app.router.currentRoute.value = { path: '/admin/users', meta: {} }
    assert.equal(app.state.currentGroup.value, '系统管理')
    app.user.isAdmin = false
    assert.deepEqual(paths(), regular)
    assert.equal(app.state.currentGroup.value, '学习空间')
    await tick()
  } finally { app.dispose() }
})

test('常用入口和手机导航来自完整菜单，其他路由选中更多且仍可到达', async () => {
  const app = await setup(files[1])
  try {
    assert.deepEqual(Array.from(app.state.primaryLinks.value, item => item.path), ['/kb', '/chat', '/exam', '/review', '/plan'])
    assert.deepEqual(Array.from(app.state.mobileLinks.value, item => item.path), ['/kb', '/chat', '/review'])
    assert.deepEqual(Array.from(app.state.mobileLinks.value, item => item.shortLabel), ['知识库', '问答', '复习'])
    const available = app.state.navGroups.value.flatMap(group => group.items)
    for (const item of available) {
      app.router.currentRoute.value = { path: item.path, meta: {} }
      assert.equal(app.state.moreActive.value, !['/kb', '/chat', '/exam', '/review', '/plan'].includes(item.path))
      assert.equal(app.state.mobileMoreActive.value, !['/kb', '/chat', '/review'].includes(item.path))
    }
    assert.equal(available.find(item => item.path === '/assistant').label, '定制助手')
    assert.equal(available.find(item => item.path === '/chat').label, '知识问答')
  } finally { app.dispose() }
})

test('全部工具在路由成功变化后关闭，同路径query不会丢失当前工作位置', async () => {
  const app = await setup(files[1])
  try {
    app.state.toolsOpen.value = true
    app.workspace.scrollTop = 360
    app.router.currentRoute.value = { path: '/kb', fullPath: '/kb?courseId=1', meta: {} }
    await tick()
    assert.equal(app.state.toolsOpen.value, true)
    assert.equal(app.workspace.scrollTop, 360)
    app.router.currentRoute.value = { path: '/chat', meta: {} }
    await tick()
    assert.equal(app.state.toolsOpen.value, false)
    assert.equal(app.workspace.scrollTop, 0)
  } finally { app.dispose() }
})

test('路由与resize更新桌面指示条，卸载断开observer且无observer时仍可用', async () => {
  for (const observer of [true, false]) {
    const app = await setup(files[1], { observer })
    const { nav, link } = navigation()
    app.state.navRef.value = nav
    try {
      app.mount()
      assert.equal(app.state.indicator.x, 0)
      assert.equal(app.state.indicator.y, 8)
      assert.equal(app.state.indicator.w, 196)
      assert.equal(app.state.indicator.h, 44)
      assert.equal(app.state.indicator.visible, true)
      assert.equal(app.observers.length, observer ? 1 : 0)
      if (observer) assert.equal(app.observers[0].targets[0], nav)

      Object.assign(link, { offsetLeft: 0, offsetTop: 140, offsetWidth: 196 })
      app.workspace.scrollTop = 420
      app.router.currentRoute.value = { path: '/plan', meta: { title: '学习计划' } }
      await tick()
      assert.equal(app.state.indicator.y, 140)
      assert.equal(app.state.indicator.w, 196)
      assert.equal(app.workspace.scrollTop, 0, 'new workspace page starts at the top')
      app.workspace.scrollTop = 270
      app.router.currentRoute.value = { path: '/plan', fullPath: '/plan?filter=active', meta: { title: '学习计划' } }
      await tick()
      assert.equal(app.workspace.scrollTop, 270, 'same-path query updates preserve reading position')

      if (observer) {
        link.offsetHeight = 48
        app.observers[0].notify()
        assert.equal(app.state.indicator.h, 48)
      }
      nav.querySelector = () => null
      app.state.placeIndicator()
      assert.equal(app.state.indicator.visible, false)
    } finally { app.dispose() }
    if (observer) {
      assert.equal(app.observers[0].disconnected, true)
      assert.equal(app.observers[0].targets.length, 0)
      app.observers[0].notify()
      assert.equal(app.state.indicator.visible, false)
    }
  }
})
