<template>
  <div class="chat-wrap" data-page-surface>
    <!-- 左侧会话列表 -->
    <div class="session-panel water-deck">
      <h3 class="session-heading">最近对话</h3>
      <el-button type="primary" class="new-session" @click="newSession">+ 新建对话</el-button>
      <div
        v-for="s in sessions"
        :key="s.sessionId"
        class="session-item ui-fx"
        role="button" tabindex="0" :aria-label="'打开对话：' + (s.lastQuestion || '新对话')"
        @keydown.enter.self="openSession(s.sessionId)" @keydown.space.self.prevent="openSession(s.sessionId)"
        :class="{ active: s.sessionId === sessionId }"
        @click="openSession(s.sessionId)"
      >
        <div class="session-title">{{ s.lastQuestion || '新对话' }}</div>
        <div class="session-meta">{{ s.msgCount }} 条 · {{ formatTime(s.lastTime) }}</div>
      </div>
    </div>

    <!-- 右侧消息区 -->
    <div class="chat-main water-deck">
      <header class="chat-toolbar">
        <h2>知识问答</h2><p>检索范围：{{ scopeLabel }}。回答附带实际使用的资料来源。</p>
        <div class="scope-controls">
          <el-select :model-value="courseId" aria-label="选择提问课程范围" :disabled="scopeLoading" @change="changeScope">
            <el-option label="我的全部课程" :value="0" />
            <el-option v-for="course in courses" :key="course.course_id" :label="course.course_name" :value="course.course_id" />
          </el-select>
          <router-link :to="uploadTarget">管理课程资料</router-link>
        </div>
        <p v-if="historyScopeNotice" class="scope-note">历史记录未保存当时的课程范围。继续提问将使用上方所选范围。</p>
        <p v-if="scopeError" role="alert" class="stream-error">{{ scopeError }} <el-button link @click="loadScope">重试</el-button></p>
      </header>
      <div ref="msgListRef" class="msg-list">
        <div v-if="messages.length === 0" class="empty-tip">
          <h3>{{ scopeLoaded && !readyDocs.length ? '先准备可检索的课程资料' : '从一个问题开始' }}</h3>
          <p v-if="scopeLoaded && !readyDocs.length">当前范围还没有解析成功的资料。上传教材并完成解析后，就可以基于资料提问。</p>
          <p v-else>选择下方问题，或输入你想弄清楚的课程知识点。</p>
          <router-link v-if="scopeLoaded && !readyDocs.length" :to="uploadTarget" class="upload-entry">去上传或处理资料 →</router-link>
          <el-space v-else wrap>
            <el-button v-for="q in sampleQuestions" :key="q" class="sample" plain @click="quickAsk(q)">{{ q }}</el-button>
          </el-space>
        </div>
        <div v-for="(m, i) in messages" :key="i" class="msg-row" :class="m.role">
          <div class="bubble" :class="m.role">
            <div class="pre-wrap">
              <template v-if="m.pending && !m.content">
                正在检索知识库…
                <span class="ma-wait" aria-hidden="true"><i></i><i></i><i></i></span>
              </template>
              <template v-else>
                <template v-for="(seg, k) in splitCitations(m.content, m.references?.length || 0)" :key="k">
                  <span v-if="seg.type === 'text'">{{ seg.value }}</span>
                  <el-tag v-else size="small" class="cite-chip" role="button" tabindex="0" :aria-label="'查看引用 ' + seg.n"
                          @click="openCitation(i, seg.n)" @keydown.enter="openCitation(i, seg.n)" @keydown.space.prevent="openCitation(i, seg.n)">{{ seg.n }}</el-tag>
                </template>
                <span v-if="m.pending" class="ma-wait" aria-hidden="true"><i></i><i></i><i></i></span>
              </template>
            </div>
            <div v-if="m.error" class="stream-error" role="alert">
              {{ m.error }}
              <el-button v-if="m.question" link type="primary" :disabled="asking" @click="quickAsk(m.question)">重试</el-button>
            </div>
            <template v-if="m.role === 'assistant' && m.references?.length">
              <el-divider style="margin: 8px 0" />
              <div style="font-size: 12px; color: var(--mist); margin-bottom: 4px">
                参考来源(点击跳转原文,共 {{ m.references.length }} 条,耗时 {{ m.elapsedMs }}ms):
              </div>
              <div
                v-for="(r, j) in m.references"
                :key="j"
                class="source-card"
                role="button" tabindex="0" :aria-label="'查看来源：' + r.docTitle"
                @keydown.enter="openCitation(i, j + 1)" @keydown.space.prevent="openCitation(i, j + 1)"
                @click="openCitation(i, j + 1)"
              >
                [{{ j + 1 }}] {{ r.docTitle }}{{ r.page ? ' · 第' + r.page + '页' : '' }}
                <span v-if="r.score != null">(得分 {{ Number(r.score).toFixed(4) }})</span>
              </div>
            </template>
          </div>
        </div>
      </div>

      <div class="input-bar">
        <el-input
          v-model="input"
          type="textarea"
          :rows="3"
          resize="none"
          placeholder="输入你的问题,Ctrl+Enter 发送"
          @keydown.ctrl.enter.prevent="send"
        />
        <el-button type="primary" :loading="asking" :disabled="scopeLoading || !!scopeError || (scopeLoaded && !readyDocs.length)" class="send-button" @click="send">
          发送
        </el-button>
      </div>
    </div>

    <!-- 引用来源抽屉:点击回答中的 [n] 或来源卡片打开,支持跳转原文 -->
    <CitationDrawer v-model="citeVisible" :sources="citeSources" :active-index="citeIndex" />
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, onBeforeUnmount, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import CitationDrawer from '../components/CitationDrawer.vue'
import { splitCitations } from '../utils/citations'
import { api } from '../api'
import { useUserStore } from '../store/user'

const sessions = ref([])
const route = useRoute(), router = useRouter()
const user = useUserStore()
const courses = ref([]), courseId = ref(0), scopeDocs = ref([])
const scopeLoading = ref(false), scopeLoaded = ref(false), scopeError = ref('')
const historyScopeNotice = ref(false)
let scopeVersion = 0, scopeLoadVersion = 0, scopeSelectionVersion = 0
const readyDocs = computed(() => scopeDocs.value.filter(doc => doc.parseStatus === 1 && doc.chunkCount > 0 &&
  courses.value.some(course => Number(course.course_id) === Number(doc.courseId))))
const scopeLabel = computed(() => courseId.value
  ? (courses.value.find(course => course.course_id === courseId.value)?.course_name || '所选课程')
  : '我的全部课程')
const uploadTarget = computed(() => ({ path: '/kb', query: courseId.value ? { courseId: String(courseId.value) } : {} }))
const sessionId = ref('')
const messages = ref([])
const input = ref('')
const asking = ref(false)
const msgListRef = ref(null)
const citeVisible = ref(false)
const citeSources = ref([])
const citeIndex = ref(0)
let activeRequest = null
let sessionVersion = 0
const cancelRequest = () => {
  sessionVersion++
  activeRequest?.abort()
  activeRequest = null
  asking.value = false
  citeVisible.value = false
}

const sampleQuestions = computed(() => readyDocs.value.slice(0, 3).map(doc =>
  `请根据《${doc.title.replace(/\.[^.]+$/, '')}》解释主要知识点，并标出资料依据。`))

const newSession = () => {
  cancelRequest()
  sessionId.value = crypto.randomUUID()
  messages.value = []
  historyScopeNotice.value = false
}

const loadScopeDocs = async () => {
  const version = ++scopeVersion
  scopeLoading.value = true
  scopeLoaded.value = false
  scopeDocs.value = []
  try {
    const docs = await api.listDocs(courseId.value || undefined)
    if (version !== scopeVersion) return
    scopeDocs.value = docs
    scopeLoaded.value = true
    scopeError.value = ''
  } catch {
    if (version === scopeVersion) scopeError.value = '课程资料加载失败，暂时无法确认提问范围。'
  } finally {
    if (version === scopeVersion) scopeLoading.value = false
  }
}
const changeScope = async (id) => {
  if (id && !courses.value.some(course => course.course_id === id)) return
  scopeSelectionVersion++
  courseId.value = id || 0
  scopeError.value = ''
  newSession()
  if (route.path === '/chat') {
    const query = { ...route.query }
    if (courseId.value) query.courseId = String(courseId.value)
    else delete query.courseId
    router.replace({ path: '/chat', query })
  }
  await loadScopeDocs()
}
const restoreScope = async () => {
  const requested = route.query.courseId
  const course = courses.value.find(item => String(item.course_id) === requested)
  if (requested != null && !course) {
    cancelRequest()
    scopeVersion++
    scopeDocs.value = []
    scopeLoaded.value = false
    scopeLoading.value = false
    scopeError.value = '这门课程不在你的可提问范围内，请选择自己的课程。'
    return
  }
  const id = course?.course_id || 0
  if (courseId.value !== id) { courseId.value = id; newSession() }
  await loadScopeDocs()
}
const loadScope = async () => {
  const version = ++scopeLoadVersion
  const selection = scopeSelectionVersion
  scopeLoading.value = true
  try {
    const list = await api.listCourses()
    if (version !== scopeLoadVersion) return
    courses.value = list.filter(course => user.isAdmin || Number(course.owner_id) === Number(user.userInfo?.userId))
    if (selection === scopeSelectionVersion) await restoreScope()
    else await loadScopeDocs()
  } catch { if (version === scopeLoadVersion) scopeError.value = '课程范围加载失败，请重试。' }
  finally { if (version === scopeLoadVersion) scopeLoading.value = false }
}
watch(() => route.query.courseId, () => {
  const requested = route.query.courseId
  if (String(courseId.value || '') !== String(requested || '')) restoreScope()
})

const openSession = async (id) => {
  changeScope(0)
  cancelRequest()
  const version = sessionVersion
  sessionId.value = id
  messages.value = []
  historyScopeNotice.value = true
  const records = await api.history(id)
  if (version !== sessionVersion) return
  for (const r of records) {
    messages.value.push({ role: 'user', content: r.question })
    messages.value.push({
      role: 'assistant',
      content: r.answer,
      references: parseRef(r.reference),
      recordId: r.recordId,
      elapsedMs: r.elapsedMs
    })
  }
  scrollBottom()
}

const quickAsk = (q) => {
  input.value = q
  send()
}

const send = async () => {
  const question = input.value.trim()
  if (!question || asking.value || scopeLoading.value || scopeError.value || (scopeLoaded.value && !readyDocs.value.length)) return
  if (!sessionId.value) sessionId.value = crypto.randomUUID()
  input.value = ''
  messages.value.push({ role: 'user', content: question })
  asking.value = true
  // 流式消息:pending 期间气泡显示占位/闪烁光标,完成后转为普通消息
  const msg = reactive({ role: 'assistant', question, content: '', references: null, recordId: null, elapsedMs: null, pending: true, error: '' })
  messages.value.push(msg)
  scrollBottom()
  const context = sessionId.value
  const request = { sessionId: context, question, ...(courseId.value ? { courseId: courseId.value } : {}) }
  const version = sessionVersion
  const controller = new AbortController()
  activeRequest = controller
  let completed = false
  let outcome = null
  try {
    outcome = await api.askStream(
      request,
      (type, data) => {
        if (version !== sessionVersion || completed) return
        if (type === 'refs') {
          msg.references = typeof data === 'string' ? parseRef(data) : data
        } else if (type === 'delta') {
          msg.content += data || ''
          scrollBottom()
        } else if (type === 'done') {
          try {
            const d = typeof data === 'string' ? JSON.parse(data) : data
            if (!d || !Number.isFinite(d.recordId)) return
            completed = true
            msg.error = ''
            msg.recordId = d.recordId
            msg.elapsedMs = d.elapsedMs
            // 拒答(知识库暂无相关内容)时上下文未被采用,撤下先前推送的引用来源
            if (d.refused) msg.references = []
          } catch (e) {
            msg.error = '回答完成信息无效，请重试'
          }
        } else if (type === 'error') {
          msg.error = (typeof data === 'string' ? data : data?.message) || '回答生成失败，请重试'
          msg.references = []
          citeVisible.value = false
        }
      }, controller.signal
    )
  } catch (e) {
    msg.error = e.message || '回答生成失败，请重试'
  }
  if (version !== sessionVersion) return
  if (!completed && !msg.content && outcome?.fallbackAllowed) {
    try {
      const resp = await api.ask(request)
      if (version !== sessionVersion) return
      msg.content = resp.answer
      msg.references = resp.references
      msg.recordId = resp.recordId
      msg.elapsedMs = resp.elapsedMs
      completed = true
      msg.error = ''
    } catch (e2) {
      msg.error = e2.message || '回答生成失败，请重试'
    }
  }
  if (version !== sessionVersion) return
  if (!completed) {
    msg.error = msg.content ? '回答已中断，以上内容未确认完成，请重试。' : (msg.error || '未收到完整回答，请重试')
    msg.references = []
  }
  msg.pending = false
  asking.value = false
  activeRequest = null
  if (completed) loadSessions()
  scrollBottom()
}

// 打开引用抽屉并定位到第 n 条来源; n 超出范围时夹到有效区间
const openCitation = (msgIndex, n) => {
  const refs = messages.value[msgIndex]?.references || []
  if (!refs.length) return
  citeSources.value = refs
  citeIndex.value = Math.min(Math.max(n, 1), refs.length) - 1
  citeVisible.value = true
}

const loadSessions = async () => {
  try {
    sessions.value = await api.sessions()
  } catch (e) {
    sessions.value = []
  }
}

const scrollBottom = () => {
  nextTick(() => {
    if (msgListRef.value) msgListRef.value.scrollTop = msgListRef.value.scrollHeight
  })
}

const parseRef = (json) => {
  try {
    return JSON.parse(json || '[]')
  } catch (e) {
    return []
  }
}

const formatTime = (t) => (t ? String(t).replace('T', ' ').slice(5, 16) : '')

onMounted(() => {
  newSession()
  loadSessions()
  loadScope()
})
onBeforeUnmount(() => { scopeVersion++; scopeLoadVersion++; cancelRequest() })
</script>

<style scoped>
.stream-error { margin-top: 8px; color: var(--el-color-danger); font-size: 13px; }
.scope-controls { display: flex; flex-wrap: wrap; align-items: center; gap: 12px; margin-top: 12px; }
.scope-controls .el-select { width: min(250px, 100%); }
.scope-controls a,.upload-entry { color: var(--accent-strong); font-size: 13px; }
.scope-note { font-size: 12px; color: var(--ink-3); }
.chat-wrap {
  display: flex;
  gap: 24px;
  height: calc(100dvh - 128px);
  min-height: 560px;
  min-width: 0;
}

/* 窄屏:会话面板是固定 230px,不改成纵向堆叠的话消息区只剩几十像素
   (320px 实测 .chat-main 被压到 12px、问候语宽度为 0、折成 17 行)。 */
/* 会话列表与消息区都是"工作面":走全站统一的 .water-deck 语汇(styles.css),
   本页只管尺寸与内部节奏。 */
.session-panel {
  width: 260px;
  padding: 20px;
  overflow-y: auto;
  flex-shrink: 0;
}
.session-heading { margin: 4px 0 20px; font-size: 17px; }
.new-session { width: 100%; margin-bottom: 12px; }

.session-item {
  padding: 14px 12px;
  border-radius: 12px;
  cursor: pointer;
  margin-top: 6px;
  border: 1px solid transparent;
}

.session-item:hover,
.session-item.active {
  background: var(--accent-wash);
  border-color: var(--accent-line);
}

.session-title {
  font-size: 13px;
  color: var(--paper);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.session-meta {
  font-size: 12px;
  color: var(--mist);
  margin-top: 2px;
}

.chat-main {
  flex: 1;
  /* flex 项默认 min-width:auto,不加 0 时内容会参与最小宽度计算,
     窄屏下与固定宽度的会话面板抢占空间,消息区会被压到几十像素 */
  min-width: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.msg-list {
  flex: 1;
  overflow-y: auto;
  padding: 28px;
  min-height: 0;
}

.empty-tip {
  color: var(--ink-2);
  margin: 42px auto;
  max-width: 640px;
}
.chat-toolbar { padding: 24px 28px 20px; border-bottom: 1px solid var(--line); }
.chat-toolbar h2 { margin: 0 0 6px; font-size: 20px; }
.chat-toolbar p { margin: 0; color: var(--ink-3); font-size: 13px; line-height: 1.7; }
.empty-tip h3 { margin: 0 0 16px; font-size: 26px; color: var(--paper); }
.empty-tip p { line-height: 1.8; margin-bottom: 28px; }
.empty-tip :deep(.el-space) { display: grid; width: 100%; }
.empty-tip :deep(.el-space__item) { min-width: 0; }

.sample {
  height: auto;
  width: 100%;
  white-space: normal;
  text-align: left;
  justify-content: flex-start;
  padding: 14px 18px;
  line-height: 1.7;
}
.sample :deep(span) { min-width: 0; overflow-wrap: anywhere; }

/* 等待指示:三根相位错开的波形条(参考站的 sound-wave/bars-wave 词汇)。
   取代原先一根闪烁光标——同样是"在动",但波形条能表达"正在生成"的连续性,
   而且不依赖 step-start 的硬闪。关键帧 ma-bars-wave 在 styles.css。 */
.ma-wait {
  display: inline-flex;
  align-items: flex-end;
  gap: 3px;
  height: 12px;
  margin-left: 6px;
  vertical-align: -2px;
}
.ma-wait i {
  width: 2px;
  height: 12px;
  border-radius: 1px;
  background: var(--accent);
  transform-origin: bottom;
  animation: ma-bars-wave 1.05s var(--ease-in-out-circ) infinite;
}
.ma-wait i:nth-child(2) { animation-delay: .16s; }
.ma-wait i:nth-child(3) { animation-delay: .32s; }

.cite-chip {
  cursor: pointer;
  margin: 0 2px;
  vertical-align: baseline;
}

.msg-row {
  display: flex;
  margin-bottom: 14px;
}

.msg-row.user {
  justify-content: flex-end;
}

.msg-row.assistant {
  justify-content: flex-start;
}

.input-bar {
  display: flex;
  gap: 10px;
  padding: 20px 24px;
  border-top: 1px solid var(--line);
}
.input-bar .el-textarea { min-width: 0; }
.send-button { min-height: 74px; width: 90px; flex-shrink: 0; }
@media (max-width: 900px) {
  .chat-wrap { flex-direction: column; height: auto; min-height: calc(100dvh - 128px); gap: 20px; }
  .session-panel { width: 100%; max-height: 260px; }
  .chat-main { flex: none; height: calc(100dvh - 180px); min-height: 480px; }
}
@media (max-width: 560px) {
  .chat-toolbar, .msg-list { padding: 20px; }
  .input-bar { padding: 16px; flex-wrap: wrap; }
  .send-button { min-height: 40px; width: 100%; }
  .empty-tip { margin: 24px auto; }
  .empty-tip h3 { font-size: 23px; }
  .bubble { max-width: 94%; }
}
</style>
