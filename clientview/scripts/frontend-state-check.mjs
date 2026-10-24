// Run: node --experimental-vm-modules --test scripts/frontend-state-check.mjs
// Execute actual production modules and compiled SFC setup. Network, DOM and
// lifecycle registration are substituted; these checks do not claim browser layout coverage.
import assert from 'node:assert/strict'
import fs from 'node:fs/promises'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import vm from 'node:vm'
import { test } from 'node:test'
import * as Vue from 'vue'
import * as icons from '@element-plus/icons-vue'
import axios from 'axios'
import { createPinia, defineStore, setActivePinia } from 'pinia'
import { parse, compileScript, compileTemplate } from '@vue/compiler-sfc'
import { splitCitations } from '../src/utils/citations.js'

const read = (file) => fs.readFile(new URL('../' + file, import.meta.url), 'utf8')
const tick = async () => { for (let i = 0; i < 8; i++) await Vue.nextTick() }
const deferred = () => { let resolve, reject; const promise = new Promise((a, b) => { resolve = a; reject = b }); return { promise, resolve, reject } }
const synthetic = (context, values) => new vm.SyntheticModule(Object.keys(values), function () {
  for (const [name, value] of Object.entries(values)) this.setExport(name, value)
}, { context })
async function source(file, context, imports) {
  const module = new vm.SourceTextModule(await read(file), { context, identifier: file })
  await module.link((name) => { assert(imports[name], 'Unexpected import: ' + name); return synthetic(context, imports[name]) })
  await module.evaluate()
  return module.namespace
}
async function setup(file, api = {}, options = {}) {
  const mounted = [], unmounted = []
  const route = options.route || Vue.reactive({ path: '/', fullPath: '/', hash: '', query: {} })
  const router = options.router || { push: async () => {}, replace: async () => {}, resolve: (to) => ({ fullPath: to.path }) }
  const window = { addEventListener() {}, removeEventListener() {}, innerWidth: 320, innerHeight: 740, ...options.window }
  let id = 0
  const context = vm.createContext({ window, console, crypto: { randomUUID: () => 'session-' + ++id }, AbortController, FormData, Blob, URL,
    localStorage: { getItem: () => null, setItem() {} }, setInterval, clearInterval,
    getComputedStyle: () => ({ getPropertyValue: () => '#3d7ea6' }), ...options.globals })
  const descriptor = parse(await read(file)).descriptor
  const code = compileScript(descriptor, { id: file }).content
  const module = new vm.SourceTextModule(code, { context, identifier: file })
  const vue = { ...Vue, onMounted: (fn) => mounted.push(fn), onBeforeUnmount: (fn) => unmounted.push(fn) }
  await module.link((name) => synthetic(context,
    name === 'vue' ? vue : name === '@element-plus/icons-vue' ? icons : name.endsWith('/api') ? { api }
      : name === 'vue-router' ? (options.imports?.[name] || { useRoute: () => route, useRouter: () => router })
      : name === 'element-plus' ? { ElMessage: { warning() {}, error() {}, success() {} }, ElMessageBox: options.messageBox || {} }
        : name.endsWith('/store/user') ? { useUserStore: () => options.userStore || ({ userInfo: { userId: 1 }, token: 'token' }) }
          : name.endsWith('/utils/citations') ? { splitCitations }
            : name.endsWith('/utils/motionFx') ? { motionEnabled: () => options.motion !== false, setMotionPreference: options.choose || (() => {}) }
              : options.imports?.[name] || (name.endsWith('.vue') ? { default: {} } : assert.fail('Unexpected import: ' + name))))
  await module.evaluate()
  return { state: module.namespace.default.setup(options.props || {}, { expose() {}, emit() {} }), route, router,
    mount: async () => { await Promise.all(mounted.map((fn) => fn())); await tick() }, dispose: () => unmounted.forEach((fn) => fn()) }
}
const frames = (...events) => new Response(events.map(([type, data]) => 'data:' + JSON.stringify({ type, data }) + '\n').join(''),
  { headers: { 'content-type': 'text/event-stream' } })
async function streamApi(response) {
  let asks = 0, expired = 0
  const context = vm.createContext({ fetch: async () => response(), TextDecoder, console })
  const { chatApi: api } = await source('src/api/chat.js', context, {
    '../utils/request': { default: { post: async () => { asks++; return { answer: '同步回答', references: [], recordId: 7, elapsedMs: 10 } } }, expireSession: () => expired++ },
    '../store/user': { useUserStore: () => ({ token: 'token' }) }
  })
  return { api, asks: () => asks, expired: () => expired }
}

test('SSE仅明确不支持404/405/501可回退，认证/额度/网络错误不重提', async () => {
  for (const status of [404, 405, 501, 401, 403, 429, 503]) {
    const app = await streamApi(() => new Response('', { status }))
    const result = await app.api.askStream({}, () => {})
    assert.equal(result.completed, false)
    assert.equal(result.fallbackAllowed, [404, 405, 501].includes(status))
    assert.equal(app.expired(), status === 401 ? 1 : 0)
  }
  for (const code of [401, 429]) {
    const app = await streamApi(() => new Response(JSON.stringify({ code, message: '业务失败' }), { headers: { 'content-type': 'application/json' } }))
    const result = await app.api.askStream({}, () => {})
    assert.equal(result.error.code, code); assert.equal(result.fallbackAllowed, false)
    assert.equal(app.expired(), code === 401 ? 1 : 0)
  }
  const network = await streamApi(() => { throw new TypeError('fetch failed') })
  assert.equal((await network.api.askStream({}, () => {})).fallbackAllowed, false)
})

test('实际Chat按done确认完成，断流/错误不把部分文本与引用当完整答案', async () => {
  for (const [response, complete, text, error, asks] of [
    [() => frames(['delta', '完成'], ['done', JSON.stringify({ recordId: 1, elapsedMs: 2 })]), true, '完成', false, 0],
    [() => frames(['refs', '[{"docTitle":"资料"}]'], ['delta', '部分'], ['error', '模型失败']), false, '部分', true, 0],
    [() => frames(['delta', '断流']), false, '断流', true, 0],
    [() => frames(['error', '失败']), false, '', true, 0],
    [() => frames(['delta', '部分'], ['done', '{}']), false, '部分', true, 0],
    [() => new Response('', { status: 404 }), true, '同步回答', false, 1],
    [() => new Response('', { status: 429 }), false, '', true, 0]
  ]) {
    const network = await streamApi(response)
    const { state: s } = await setup('src/views/Chat.vue', network.api)
    s.input.value = '问题'; await s.send()
    const message = s.messages.value[1]
    assert.equal(message.content, text); assert.equal(!!message.error, error)
    assert.equal(message.pending, false); assert.equal(s.asking.value, false)
    assert.equal(message.recordId != null, complete); assert.equal(network.asks(), asks)
    if (error) assert.equal(message.references.length, 0)
  }
})

test('无资料拒答保持完成状态，模型拒答撤下已推送的引用', async () => {
  for (const refs of ['[]', '[{"docTitle":"不充分资料","docId":2}]']) {
    const network = await streamApi(() => frames(
      ['refs', refs],
      ['delta', '知识库中暂无相关内容'],
      ['done', JSON.stringify({ recordId: 42, elapsedMs: 2, refused: true })]))
    const { state: s } = await setup('src/views/Chat.vue', network.api)
    s.input.value = '资料外的问题'; await s.send()
    const message = s.messages.value[1]
    assert.equal(message.content, '知识库中暂无相关内容')
    assert.equal(message.recordId, 42)
    assert.equal(message.references.length, 0)
    assert.equal(message.pending, false)
    assert.equal(!!message.error, false)
    assert.equal(s.asking.value, false)
    assert.equal(network.asks(), 0)
  }
})

test('换会话或卸载中止旧流，历史返回也必须仍属当前会话', async () => {
  const pending = deferred(), history = deferred(); let signal
  const app = await setup('src/views/Chat.vue', { askStream: (_data, _event, s) => { signal = s; return pending.promise }, history: () => history.promise })
  const s = app.state; s.input.value = '问题'; const job = s.send()
  s.newSession(); assert.equal(signal.aborted, true)
  pending.resolve({ completed: false }); await job
  assert.equal(s.messages.value.length, 0); assert.equal(s.asking.value, false)
  const old = s.openSession('old'); s.newSession(); history.resolve([{ question: '旧问题', answer: '旧回答' }]); await old
  assert.equal(s.messages.value.length, 0)
  s.input.value = '再问'; s.send(); app.dispose(); assert.equal(signal.aborted, true); await tick()
})

test('助手切换后旧回答与finally均不修改新助手会话', async () => {
  const old = deferred(), current = deferred(); let calls = 0
  const { state: s } = await setup('src/views/Assistant.vue', { ask: () => (++calls === 1 ? old.promise : current.promise) })
  s.switchAssistant({ assistantId: 1 }); s.question.value = 'A'; const first = s.send()
  s.switchAssistant({ assistantId: 2 }); s.question.value = 'B'; const second = s.send(); s.send()
  assert.equal(calls, 2)
  old.resolve({ answer: '旧回答' }); await first
  assert.equal(s.loading.value, true); assert.equal(s.messages.value.length, 1)
  current.resolve({ answer: '新回答' }); await second
  assert.equal(s.messages.value[1].content, '新回答'); assert.equal(s.loading.value, false)
})

test('知识库切换/返回隔离旧课程响应，显示嵌套章节和知识点', async () => {
  const oldDocs = deferred(), oldChapters = deferred()
  const { state: s } = await setup('src/views/KnowledgeBase.vue', {
    listDocs: (id) => id === 1 ? oldDocs.promise : Promise.resolve([{ resourceId: 22, title: 'B资料' }]),
    listChapters: (id) => id === 1 ? oldChapters.promise : Promise.resolve([
      { chapterId: 2, chapterName: '父章节', parentId: 0 }, { chapterId: 3, chapterName: '子章节', parentId: 2 }]),
    listKnowledgePoints: async (id) => id === 3 ? [{ kpId: 9, kpName: '知识点' }] : []
  })
  const first = s.openCourse({ course_id: 1 }); await s.openCourse({ course_id: 2 })
  oldDocs.resolve([{ title: 'A资料' }]); oldChapters.resolve([{ chapterId: 1 }]); await first
  assert.equal(s.resources.value[0].title, 'B资料')
  assert.equal(s.chapterTree.value[0].children[0].label, '子章节')
  assert.equal(s.chapterTree.value[0].children[0].children[0].label, '知识点')
  s.closeCourse(); assert.equal(s.resources.value.length, 0); assert.equal(s.chapterTree.value.length, 0)
  const late = deferred(); const app = await setup('src/views/KnowledgeBase.vue', { listDocs: () => late.promise, listChapters: async () => [] })
  const job = app.state.openCourse({ course_id: 1 }); app.state.closeCourse(); late.resolve([{}]); await job
  assert.equal(app.state.resources.value.length, 0); assert.equal(app.state.resLoading.value, false)
})

test('知识库编辑调用已有PUT课程接口，公开操作返回不跳回旧课程', async () => {
  let creates = 0, updates = 0
  const pending = deferred()
  const { state: s } = await setup('src/views/KnowledgeBase.vue', {
    addCourse: async () => creates++, updateCourse: async () => updates++, listCourses: async () => [],
    listDocs: async () => [], listChapters: async () => []
  }, { messageBox: { prompt: async () => ({ value: '课程名' }) } })
  s.activeSubject.value = '1'; s.openCourseDialog({ course_id: 1, course_name: '旧课程' }); await tick()
  assert.equal(updates, 1); assert.equal(creates, 0)
  s.openCourseDialog(); await tick(); assert.equal(creates, 1)
  const app = await setup('src/views/KnowledgeBase.vue', { updateCourse: () => pending.promise,
    listCourses: async () => [{ course_id: 1, visibility: 0 }], listDocs: async () => [], listChapters: async () => [] })
  await app.state.openCourse({ course_id: 1, visibility: 1 })
  const old = app.state.toggleCoursePublic(); await app.state.openCourse({ course_id: 2 })
  pending.resolve(); await old; assert.equal(app.state.selectedCourse.value.course_id, 2)
})

test('实际图谱/管理员图表配置兼容ECharts6按需入口，关闭动效停止布局动画', async () => {
  const echarts = await import('echarts/core')
  const charts = await import('echarts/charts')
  const components = await import('echarts/components')
  const renderers = await import('echarts/renderers')
  assert.equal(echarts.version, '6.1.0')
  const options = [], parameters = []
  const imports = { 'echarts/core': { ...echarts, init: () => ({ setOption: (option) => options.push(option), resize() {}, dispose() {} }) },
    'echarts/charts': charts, 'echarts/components': components, 'echarts/renderers': renderers }
  const graph = await setup('src/views/KnowledgeGraph.vue', {
    graph: async (...args) => { parameters.push(args); return { nodes: [{ name: 'A', value: 2 }, { name: 'B', value: 1 }], edges: [{ source: 'A', target: 'B', weight: 1 }] } }
  }, { imports, motion: false })
  graph.state.courseId.value = 1; graph.state.chartRef.value = {}; await graph.state.renderGraph(false)
  assert((await read('src/views/KnowledgeGraph.vue')).includes('@click="renderGraph(false)"'))
  assert.equal(parameters[0][1], false); assert.equal(options[0].animation, false); assert.equal(options[0].series[0].force.layoutAnimation, false)
  await graph.state.renderGraph(true); assert.equal(parameters[1][1], true)
  const stats = await setup('src/views/admin/Stats.vue', {
    statsOverview: async () => ({}), qaTrend: async () => [{ date: '2026-10-10', count: 2 }], docsByCourse: async () => [{ name: 'course', value: 1 }],
    qaLogs: async () => ({ records: [], total: 0 }), statsAiUsage: async () => ({ byAction: [], topUsers: [], recent: [] })
  }, { imports, motion: false })
  await stats.mount()
  assert.deepEqual(options.map((o) => o.series[0].type), ['graph', 'graph', 'line', 'bar'])
  echarts.use([renderers.SVGRenderer])
  for (const option of options) {
    assert.equal(option.animation, false)
    const chart = echarts.init(null, null, { renderer: 'svg', ssr: true, width: 640, height: 480 })
    try { chart.setOption(option); assert(chart.renderToSVGString().includes('<svg')) } finally { chart.dispose() }
  }
  graph.dispose(); stats.dispose()
})

test('社区发布/回答/评论/点赞/采纳拒绝重复写入并在失败后解锁', async () => {
  for (const action of ['doCreate', 'answer', 'comment', 'like', 'accept']) {
    const pending = deferred(); let calls = 0
    const post = () => Promise.resolve({ post: { post_id: 1 }, answers: [], comments: [] })
    const write = () => { calls++; return pending.promise }
    const { state: s } = await setup('src/views/Community.vue', { createPost: write, addAnswer: write, addComment: write, toggleLike: write, acceptAnswer: write, postDetail: post, communityFeed: async () => [] })
    s.createForm.value.title = '标题'; s.answerContent.value = '回答'; s.commentContent.value = '评论'; s.detail.value = (await post())
    const first = s[action]({ answer_id: 2 }); const second = s[action]({ answer_id: 2 })
    assert.equal(calls, 1); pending.reject(new Error('失败'))
    await assert.rejects(first, /失败/); await second
    assert.equal(s.creating.value, false); assert.equal(s.detailBusy.value, false)
  }
})

test('计划保存/任务写入拒绝重复操作，旧详情不能覆盖新计划', async () => {
  for (const action of ['savePlan', 'addTask', 'toggleTask', 'removeTask']) {
    const pending = deferred(); let calls = 0
    const write = () => { calls++; return pending.promise }
    const { state: s } = await setup('src/views/StudyPlan.vue', { addPlan: write, addPlanTask: write, togglePlanTask: write, deletePlanTask: write })
    s.planForm.value.title = '计划'; s.currentPlan.value = { planId: 1 }; s.newTask.value.title = '任务'
    const first = s[action]({ taskId: 1 }); const second = s[action]({ taskId: 1 })
    assert.equal(calls, 1); pending.reject(new Error('失败')); await assert.rejects(first, /失败/); await second
    assert.equal(s.saving.value, false); assert.equal(s.taskBusy.value, false)
  }
  const pending = deferred()
  const { state: s } = await setup('src/views/StudyPlan.vue', { planDetail: (id) => id === 1 ? pending.promise : Promise.resolve({ tasks: [{ title: '新任务' }] }) })
  const old = s.openPlanDetail({ planId: 1 }); await s.openPlanDetail({ planId: 2 }); pending.resolve({ tasks: [{ title: '旧任务' }] }); await old
  assert.equal(s.tasks.value[0].title, '新任务')
})

test('用户缓存安全解析，HTTP200业务401与HTTP401都清理Pinia/存储并跳登录', async () => {
  const storage = new Map()
  const localStorage = { getItem: (key) => storage.get(key) || null, setItem: (key, value) => storage.set(key, value), removeItem: (key) => storage.delete(key) }
  const context = vm.createContext({ localStorage }); setActivePinia(createPinia())
  const users = await source('src/store/user.js', context, { pinia: { defineStore } })
  for (const value of ['{broken', '[]', '42', '{"userId":1}', '{"userId":1,"role":99}']) {
    storage.set('token', 'token'); storage.set('userInfo', value)
    assert.equal(users.readStoredAuth().token, ''); assert.equal(storage.size, 0)
  }
  const replacements = []
  const currentRoute = { value: { path: '/kb', fullPath: '/kb?courseId=7' } }
  const request = (await source('src/utils/request.js', context, {
    axios: { default: axios }, 'element-plus': { ElMessage: { error() {} } }, '../store/user': { useUserStore: users.useUserStore },
    '../router': { default: { currentRoute, replace: (to) => replacements.push(to) } }
  })).default
  const user = users.useUserStore()
  for (const http of [false, true]) {
    user.setLogin('token', { userId: 1, role: 0 })
    assert.equal(user.isLoggedIn, true)
    const handler = request.interceptors.response.handlers[0]
    await assert.rejects(http ? handler.rejected({ response: { status: 401 }, message: '过期' })
      : handler.fulfilled({ config: {}, data: { code: 401, message: '过期' } }))
    assert.equal(user.isLoggedIn, false); assert.equal(user.userInfo, null); assert.equal(storage.size, 0)
  }
  assert.equal(replacements.length, 2)
  assert(replacements.every(to => to.path === '/login' && to.query.returnTo === '/kb?courseId=7'))
  currentRoute.value = { path: '/login', fullPath: '/login?returnTo=/kb' }
  await assert.rejects(request.interceptors.response.handlers[0].rejected({ response: { status: 401 } }))
  assert.equal(replacements.length, 2)
  localStorage.getItem = () => { throw Error('blocked') }; assert.equal(users.readStoredAuth().token, '')
})

test('浮窗打开聚焦输入、关闭恢复触发器；菜单仅开启/关闭', async () => {
  const { state: s } = await setup('src/components/FloatingChat.vue')
  let inputFocused = 0, restored = 0, selector
  s.dialogRef.value = { querySelector: (query) => { selector = query; return { focus: () => inputFocused++ } } }
  s.ballRef.value = { focus: () => restored++ }
  s.onBallClick(); await tick(); assert.equal(s.open.value, true); assert.equal(inputFocused, 1)
  assert.equal(selector, 'textarea')
  s.closeDialog(); await tick(); assert.equal(s.open.value, false); assert.equal(restored, 1)
  const file = await read('src/components/FloatingChat.vue')
  assert(file.includes('@keydown.esc.stop.prevent="closeDialog"'))
  let choice; const { state: m } = await setup('src/components/MotionControl.vue', {}, { motion: false, choose: (value) => { choice = value } })
  assert.deepEqual(Array.from(m.choices, (item) => item.value), ['on', 'off']); assert.equal(m.enabled.value, false)
  m.choose('on'); assert.equal(choice, 'on')
})

test('JS锚点/引用滚动遵循关闭动效，考试历史查看及失败重试采用保存作答', async () => {
  let settings
  const context = vm.createContext({})
  await source('src/router/index.js', context, {
    'vue-router': { createWebHistory: () => ({}), createRouter: (options) => { settings = options; return { beforeEach() {} } } },
    'element-plus': { ElMessage: {} }, '../store/user': { useUserStore: () => ({ token: '' }) }, '../utils/motionFx': { motionEnabled: () => false }
  })
  assert.equal(settings.scrollBehavior({ hash: '#module' }, {}).behavior, 'auto')
  const props = Vue.reactive({ modelValue: false, sources: [], activeIndex: 0 })
  const drawer = await setup('src/components/CitationDrawer.vue', {}, { motion: false, props })
  let scroll
  props.modelValue = true; await Vue.nextTick(); drawer.state.itemRefs.value = [{ scrollIntoView: (options) => { scroll = options } }]; await tick()
  assert.equal(scroll.behavior, 'auto')
  const pending = deferred(); let submits = 0, retries = 0
  const { state: s } = await setup('src/views/Exam.vue', {
    examSubmit: () => { submits++; return pending.promise }, examResult: async (id) => ({ examId: id, status: 'grading', canRetry: true }),
    examRetry: async (id) => { retries++; return { examId: id, status: 'submitted', canRetry: false, items: [] } }, examList: async () => [], mistakes: async () => []
  })
  s.examId.value = 8; s.answering.value = true; const job = s.submit(); s.submit(); assert.equal(submits, 1)
  pending.reject(Error('quota')); await job
  assert.equal(s.answering.value, false); assert.equal(s.result.value.examId, 8); assert.equal(s.result.value.status, 'grading')
  await s.retryGrading(); assert.equal(retries, 1); assert.equal(submits, 1); assert.equal(s.result.value.status, 'submitted')
  await s.openResult({ examId: 9 }); assert.equal(s.result.value.examId, 9); assert.equal(s.resultVisible.value, true)
})

test('所有SFC可编译，实际main注册全部Element组件/Loading，图标保留本地import', async () => {
  const apiContext = vm.createContext({})
  const apiImports = {}, apiOwners = new Map()
  for (const file of await fs.readdir(new URL('../src/api', import.meta.url))) {
    if (!file.endsWith('.js') || file === 'index.js') continue
    const namespace = await source('src/api/' + file, apiContext, {
      '../utils/request': { default: {}, expireSession() {} },
      '../store/user': { useUserStore: () => ({ token: 'token' }) }
    })
    apiImports['./' + file] = Object.fromEntries(Object.entries(namespace))
    for (const group of Object.values(namespace)) {
      for (const [name, operation] of Object.entries(group)) {
        assert.equal(typeof operation, 'function', file + ': invalid API method ' + name)
        assert(!apiOwners.has(name), name + ': duplicated in ' + file + ' and ' + apiOwners.get(name))
        apiOwners.set(name, file)
      }
    }
  }
  const { api } = await source('src/api/index.js', apiContext, apiImports)
  assert.deepEqual(Object.keys(api).sort(), Array.from(apiOwners.keys()).sort(), 'API entry must export every business method')
  const main = await read('src/main.js')
  const elementPlus = await import('element-plus')
  const app = Vue.createApp({})
  app.mount = () => {} // 仅核验实际插件/组件注册，不伪造浏览器挂载或渲染。
  const context = vm.createContext({})
  let directives
  const imports = {
    vue: { createApp: () => app }, pinia: { createPinia }, 'element-plus': elementPlus,
    'element-plus/es/locale/lang/zh-cn': { default: { name: 'zh-cn', el: {} } },
    'element-plus/dist/index.css': {}, './styles.css': {}, './App.vue': { default: {} },
    './router': { default: { install() {} } }, './utils/waterFx': { installWaterFx() {} }, './utils/motionFx': { applyMotionFlag() {} },
    './motion.css': {}, './utils/spotlightFx': { installSpotlightFx() {} },
    './directives/motion': { installMotionDirectives: (target) => { directives = target } }
  }
  const module = new vm.SourceTextModule(main, { context, identifier: 'src/main.js', initializeImportMeta(meta) { meta.env = { MODE: 'production' } } })
  await module.link((name) => { assert(imports[name], 'Unexpected main dependency: ' + name); return synthetic(context, imports[name]) })
  await module.evaluate()
  assert(app.directive('loading'), 'v-loading must retain its plugin registration')
  assert.equal(directives, app, 'motion directives must be registered on the app')
  async function walk(dir) {
    for (const entry of await fs.readdir(dir, { withFileTypes: true })) {
      const file = path.join(dir, entry.name)
      if (entry.isDirectory()) await walk(file)
      else if (file.endsWith('.vue')) {
        const text = await fs.readFile(file, 'utf8'); const { descriptor, errors } = parse(text)
        for (const match of text.matchAll(/\bapi\.([A-Za-z][A-Za-z0-9_]*)/g)) {
          assert.equal(typeof api[match[1]], 'function', file + ': missing API method ' + match[1])
        }
        assert.equal(errors.length, 0, file)
        const script = compileScript(descriptor, { id: file })
        const template = compileTemplate({ source: descriptor.template.content, filename: file, id: file, compilerOptions: { bindingMetadata: script.bindings } })
        assert.equal(template.errors.length, 0, file)
        for (const match of descriptor.template.content.matchAll(/<(el-[a-z-]+)\b/g)) {
          const name = match[1].split('-').map((part) => part[0].toUpperCase() + part.slice(1)).join('')
          assert(app.component(name), file + ': component not actually registered: ' + name)
        }
        for (const match of descriptor.template.content.matchAll(/<([A-Z][A-Za-z]+)\b/g)) {
          if (match[1] in icons) assert(script.bindings[match[1]], file + ': missing icon import ' + match[1])
        }
      }
    }
  }
  await walk(fileURLToPath(new URL('../src', import.meta.url)))
  assert(!main.includes('import * as ElementPlusIconsVue')); assert(!main.includes('app.use(ElementPlus'))
})

test('动效指令：关闭动效时元素直接可见，开启时进入视口才揭示', async () => {
  for (const enabled of [false, true]) {
    const observed = []
    class IntersectionObserver { constructor(fn) { this.fn = fn } observe(el) { observed.push(el); this.fn([{ isIntersecting: true, target: el }]) } unobserve() {} }
    const context = vm.createContext({ IntersectionObserver, setTimeout: (fn) => fn(), parseFloat })
    const { installMotionDirectives } = await source('src/directives/motion.js', context, {
      '../utils/motionFx': { motionEnabled: () => enabled }
    })
    const directives = {}
    installMotionDirectives({ directive: (name, value) => { directives[name] = value } })
    assert.deepEqual(Object.keys(directives).sort(), ['reveal', 'text-reveal'])
    const attrs = new Map(), classes = new Set(), styles = new Map()
    const el = {
      style: { setProperty: (k, v) => styles.set(k, v), removeProperty: (k) => styles.delete(k), getPropertyValue: (k) => styles.get(k) || '' },
      setAttribute: (k, v) => attrs.set(k, v), removeAttribute: (k) => attrs.delete(k),
      classList: { add: (c) => classes.add(c), remove: (c) => classes.delete(c) },
      addEventListener() {}, removeEventListener() {}
    }
    directives.reveal.mounted(el, { value: 2 })
    assert.equal(observed.length, enabled ? 1 : 0)
    // 无论开关，最终都清除揭示标记，元素回到自身样式。
    assert.equal(attrs.has('data-reveal'), false); assert.equal(styles.size, 0)
  }
})

async function authRouter(user = { token: '', userInfo: null }) {
  let guard
  const namespace = await source('src/router/index.js', vm.createContext({ URL }), {
    'vue-router': { createWebHistory: () => ({}), createRouter: () => ({ beforeEach: (fn) => { guard = fn } }) },
    'element-plus': { ElMessage: { error() {} } },
    '../store/user': { useUserStore: () => user },
    '../utils/motionFx': { motionEnabled: () => false }
  })
  return { guard, safeReturnTo: namespace.safeReturnTo }
}

test('登录回跳保留课程与公开阅读位置，仅允许安全内部地址', async () => {
  const user = { token: '', userInfo: null }
  const { guard, safeReturnTo } = await authRouter(user)
  const wanted = '/chat?courseId=2#answer'
  const redirect = guard({ path: '/chat', fullPath: wanted, query: { courseId: '2' }, meta: {} })
  assert.equal(redirect.path, '/login')
  assert.equal(redirect.query.returnTo, wanted)
  for (const unsafe of ['https://evil.test', '//evil.test', '/\\evil.test', '/%2f%2fevil.test', '/%5cevil.test',
    '/login?returnTo=/chat', '/%2e%2e/login', '/%00evil', '/%zz', ['/', '//evil.test'], null]) {
    assert.equal(safeReturnTo(unsafe), '/kb')
  }
  assert.equal(safeReturnTo('/explore?courseId=1&resourceId=2'), '/explore?courseId=1&resourceId=2')
  user.token = 'token'
  assert.equal(guard({ path: '/login', query: { returnTo: wanted }, meta: {} }), wanted)
})

test('登录成功replace回原位置，重复点击不重复请求', async () => {
  const { safeReturnTo } = await authRouter()
  const result = deferred(), destinations = []
  let calls = 0, loggedIn = false
  const app = await setup('src/views/Login.vue', {
    login: () => { calls++; return result.promise }
  }, {
    route: Vue.reactive({ path: '/login', query: { returnTo: '/explore?courseId=1&resourceId=2' } }),
    router: { replace: async (to) => destinations.push(to) },
    userStore: { setLogin: () => { loggedIn = true } },
    imports: { '../router': { safeReturnTo } }
  })
  app.state.loginForm.username = 'student'; app.state.loginForm.password = 'password'
  const first = app.state.doLogin(); await app.state.doLogin()
  assert.equal(calls, 1)
  result.resolve({ token: 'token', userId: 1, role: 0 })
  await first
  assert.equal(loggedIn, true)
  assert.deepEqual(destinations, ['/explore?courseId=1&resourceId=2'])
})

test('公开课程与资料从query恢复，登录后继续阅读且不再显示登录入口', async () => {
  const user = Vue.reactive({ token: '' }), destinations = []
  const app = await setup('src/views/Explore.vue', {
    publicCourses: async () => [{ courseId: 1, courseName: '公开课程', docCount: 1 }],
    publicCourseDocs: async () => [{ resourceId: 2, title: '公开教材', chunkCount: 1 }],
    publicDocPreview: async () => ({ title: '公开教材', content: '真实试读文本', ownerName: '作者' })
  }, {
    route: Vue.reactive({ path: '/explore', query: { courseId: '1', resourceId: '2' } }), userStore: user,
    router: { replace: async () => {}, push: async (to) => destinations.push(to),
      resolve: (to) => ({ fullPath: to.path + '?' + new URLSearchParams(to.query) }) }
  })
  await app.mount()
  assert.equal(app.state.selected.value.id, 1)
  assert.equal(app.state.reader.value, true)
  assert.equal(app.state.currentDoc.value.resourceId, 2)
  assert.equal(app.state.currentDoc.value.content, '真实试读文本')
  app.state.login()
  assert.equal(destinations[0].query.returnTo, '/explore?courseId=1&resourceId=2')
  user.token = 'token'
  assert.equal(app.state.loggedIn.value, true)
  app.dispose()
})

test('公开资料错误可重试，旧试读响应不覆盖新阅读，空接口不伪造示例', async () => {
  const old = deferred()
  const app = await setup('src/views/Explore.vue', {
    publicCourses: async () => [], publicDocPreview: (id) => id === 1 ? old.promise : Promise.resolve({ content: 'B' })
  })
  await app.mount()
  assert.equal(app.state.courses.value.length, 0)
  const first = app.state.read({ resourceId: 1, title: 'A' }, false)
  await app.state.read({ resourceId: 2, title: 'B' }, false)
  old.resolve({ content: 'A' }); await first
  assert.equal(app.state.currentDoc.value.content, 'B')
  app.dispose()
  let fail = true
  const broken = await setup('src/views/Explore.vue', { publicCourses: async () => {
    if (fail) throw Error('offline')
    return [{ courseId: 1, courseName: '恢复的课程' }]
  } })
  await broken.mount()
  assert(broken.state.listError.value)
  assert.equal(broken.state.courses.value.length, 0)
  fail = false; await broken.state.loadCourses()
  assert.equal(broken.state.listError.value, '')
  assert.equal(broken.state.courses.value.length, 1)
  broken.dispose()
})

test('知识库按实际课程恢复学科与资料，重解析失败不报成功且可再次重试', async () => {
  let parsed = false
  const app = await setup('src/views/KnowledgeBase.vue', {
    listSubjects: async () => [{ subjectId: 1 }, { subjectId: 2 }],
    listCourses: async () => [{ course_id: 7, subject_id: 2, course_name: '课程七' }],
    listDocs: async () => [{ resourceId: 3, parseStatus: parsed ? 1 : 2, chunkCount: parsed ? 2 : 0, failReason: '扫描件无文本' }],
    listChapters: async () => [], reparseDoc: async () => {}
  }, { route: Vue.reactive({ path: '/kb', query: { courseId: '7' } }) })
  await app.mount()
  assert.equal(app.state.activeSubject.value, '2')
  assert.equal(app.state.selectedCourse.value.course_id, 7)
  assert.equal(app.state.uploadCourseId.value, 7)
  assert.equal(app.state.readyResources.value.length, 0)
  await app.state.reparse({ resourceId: 3 })
  assert.equal(app.state.operationError.value, '扫描件无文本')
  parsed = true
  await app.state.reparse({ resourceId: 3 })
  assert.equal(app.state.readyResources.value.length, 1)
  assert.equal(app.state.operationError.value, '')
  app.route.query.courseId = '999'; await tick()
  assert.equal(app.state.selectedCourse.value, null)
  assert(app.state.courseError.value)
  app.dispose()
})

test('知识问答展示真实课程范围，流式及同步回退发送相同courseId', async () => {
  const requests = []
  const app = await setup('src/views/Chat.vue', {
    listCourses: async () => [{ course_id: 2, owner_id: 1, course_name: '图形学' }],
    listDocs: async (id) => { assert.equal(id, 2); return [{ courseId: 2, title: '图形学教材.pdf', parseStatus: 1, chunkCount: 3 }] },
    askStream: async (request) => { requests.push(request); return { completed: false, fallbackAllowed: true } },
    ask: async (request) => { requests.push(request); return { answer: '课程内回答', references: [], recordId: 1 } },
    sessions: async () => []
  }, { route: Vue.reactive({ path: '/chat', query: { courseId: '2' } }) })
  await app.state.loadScope()
  assert.equal(app.state.scopeLabel.value, '图形学')
  assert.equal(app.state.uploadTarget.value.query.courseId, '2')
  assert.match(app.state.sampleQuestions.value[0], /图形学教材/)
  app.state.input.value = '问题'
  await app.state.send()
  assert.equal(requests.length, 2)
  assert(requests.every(request => request.courseId === 2 && request.question === '问题'))
  assert.equal(app.state.messages.value[1].recordId, 1)
  app.dispose()
})

test('知识问答拒绝不可用课程及无资料范围，切课程中止旧流并新建会话', async () => {
  const pending = deferred(); let signal, calls = 0
  const app = await setup('src/views/Chat.vue', {
    listCourses: async () => [{ course_id: 1, owner_id: 1 }, { course_id: 2, owner_id: 1 }],
    listDocs: async (id) => id === 2 ? [] : [{ courseId: 1, title: '课程一教材', parseStatus: 1, chunkCount: 1 }],
    askStream: (_request, _event, value) => { calls++; signal = value; return pending.promise }
  }, { route: Vue.reactive({ path: '/chat', query: { courseId: '999' } }) })
  await app.state.loadScope()
  app.state.input.value = '不能越权提问'; await app.state.send()
  assert.equal(calls, 0); assert(app.state.scopeError.value)
  await app.state.changeScope(1)
  app.state.input.value = '课程一问题'
  const first = app.state.send(), previousSession = app.state.sessionId.value
  await app.state.changeScope(2)
  assert.equal(signal.aborted, true)
  assert.notEqual(app.state.sessionId.value, previousSession)
  assert.equal(app.state.messages.value.length, 0)
  app.state.input.value = '没有资料'; await app.state.send()
  assert.equal(calls, 1)
  pending.resolve({ completed: false }); await first
  assert.equal(app.state.messages.value.length, 0)
  app.dispose()
})

test('旧问答历史明确未保存范围，切回全部课程后仍隔离历史响应', async () => {
  const history = deferred()
  const app = await setup('src/views/Chat.vue', {
    listCourses: async () => [{ course_id: 1 }], listDocs: async () => [{ parseStatus: 1, chunkCount: 1 }],
    history: () => history.promise
  })
  app.state.courses.value = [{ course_id: 1 }]
  await app.state.changeScope(1)
  const old = app.state.openSession('old')
  assert.equal(app.state.courseId.value, 0)
  assert.equal(app.state.historyScopeNotice.value, true)
  app.state.newSession()
  history.resolve([{ question: '旧问题', answer: '旧回答' }]); await old
  assert.equal(app.state.messages.value.length, 0)
  assert.equal(app.state.historyScopeNotice.value, false)
  app.dispose()
})

test('迟到的课程初始化不能清空用户已打开的历史对话', async () => {
  const courses = deferred()
  const app = await setup('src/views/Chat.vue', {
    listCourses: () => courses.promise, listDocs: async () => [],
    history: async () => [{ question: '历史问题', answer: '历史回答' }]
  }, { route: Vue.reactive({ path: '/chat', query: { courseId: '10' } }) })
  const loading = app.state.loadScope()
  await app.state.openSession('saved-history')
  courses.resolve([{ course_id: 10, owner_id: 1 }])
  await loading
  assert.equal(app.state.sessionId.value, 'saved-history')
  assert.equal(app.state.messages.value.length, 2)
  assert.equal(app.state.historyScopeNotice.value, true)
  assert.equal(app.state.courseId.value, 0)
  app.dispose()
})

test('问答范围排除他人公开课程和资料，管理员可选择可管理课程', async () => {
  const courses = [{ course_id: 1, owner_id: 1 }, { course_id: 2, owner_id: 2, visibility: 1 }]
  const docs = courses.map(c => ({ courseId: c.course_id, title: '课程' + c.course_id, parseStatus: 1, chunkCount: 1 }))
  for (const isAdmin of [false, true]) {
    const app = await setup('src/views/Chat.vue', {
      listCourses: async () => courses, listDocs: async () => docs
    }, { userStore: { userInfo: { userId: 1 }, isAdmin } })
    await app.state.loadScope()
    assert.equal(app.state.courses.value.length, isAdmin ? 2 : 1)
    assert.equal(app.state.readyDocs.value.length, isAdmin ? 2 : 1)
    app.route.query.courseId = '2'; await tick()
    assert.equal(!!app.state.scopeError.value, !isAdmin)
    app.dispose()
  }
})

test('练习入口仅预选当前账号真实课程，作答期间不被query改写', async () => {
  const app = await setup('src/views/Exam.vue', {
    listCourses: async () => [{ course_id: 7, owner_id: 1 }, { course_id: 8, owner_id: 2 }], listDocs: async () => [{ resourceId: 9 }],
    examList: async () => [], mistakes: async () => []
  }, { route: Vue.reactive({ path: '/exam', query: { courseId: '7' } }) })
  await app.mount()
  assert.equal(app.state.courseId.value, 7)
  assert.equal(app.state.courses.value.length, 1)
  assert.equal(app.state.resources.value[0].resourceId, 9)
  app.state.courseId.value = null
  app.state.answering.value = true
  await app.state.restoreCourse()
  assert.equal(app.state.courseId.value, null)
  app.state.answering.value = false
  app.route.query.courseId = '999'; await tick()
  assert.equal(app.state.courseId.value, null)
  app.dispose()
})
