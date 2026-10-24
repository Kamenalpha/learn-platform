<template>
  <div class="assistant-root" data-page-surface>
    <!-- 左边:助手列表 + 管理 -->
    <div class="asst-panel water-deck">
      <div class="panel-head">
        <span class="panel-title">定制助手</span>
        <el-button type="primary" size="small" :icon="Plus" @click="openManage(null)">新建</el-button>
      </div>
      <div v-for="a in assistants" :key="a.assistantId"
           class="asst-item ui-fx" :class="{ active: current && current.assistantId === a.assistantId }"
           role="button" tabindex="0" :aria-label="'选择助手：' + a.name"
           @click="switchAssistant(a)" @keydown.enter.self="switchAssistant(a)" @keydown.space.self.prevent="switchAssistant(a)">
        <div class="asst-name">{{ a.name }}</div>
        <div class="asst-sub">绑定 {{ (a.courseIds || []).length }} 门课程</div>
        <el-button class="edit" text circle :icon="Edit" :aria-label="'编辑助手：' + a.name" @click.stop="openManage(a)" />
      </div>
      <el-empty v-if="assistants.length === 0" description="暂无助手,点击新建" :image-size="60" />
    </div>

    <!-- 右边:对话 -->
    <div class="chat-panel water-deck">
      <div v-if="!current" class="chat-empty">
        <el-empty description="选择或新建定制助手，设置课程范围与回答方式" />
      </div>
      <template v-else>
        <div class="chat-head">
          <div><h2 class="asst-title">{{ current.name }}</h2><p class="chat-intro">在已绑定的课程中查找答案和来源。</p></div>
          <el-tag size="small" type="info">{{ styleName(current.style) }} · 引用{{ current.withReference ? '开' : '关' }}</el-tag>
        </div>
        <div class="chat-body" ref="bodyRef">
          <div v-for="(m, i) in messages" :key="i" class="msg-row" :class="m.role">
            <div class="bubble">
              <div class="pre-wrap">
                <template v-for="(seg, k) in splitCitations(m.content, m.references?.length || 0)" :key="k">
                  <span v-if="seg.type === 'text'">{{ seg.value }}</span>
                  <el-tag v-else size="small" class="cite-chip" role="button" tabindex="0" :aria-label="'查看引用 ' + seg.n"
                          @click="openCitation(i, seg.n)" @keydown.enter="openCitation(i, seg.n)" @keydown.space.prevent="openCitation(i, seg.n)">{{ seg.n }}</el-tag>
                </template>
              </div>
              <div v-if="m.role === 'assistant' && m.references && m.references.length" class="refs">
                <el-tag v-for="(r, j) in m.references" :key="j" size="small" type="info" class="ref-tag"
                        role="button" tabindex="0" :aria-label="'查看来源：' + r.docTitle"
                        @keydown.enter="openCitation(i, j + 1)" @keydown.space.prevent="openCitation(i, j + 1)"
                        @click="openCitation(i, j + 1)">[{{ j + 1 }}] {{ r.docTitle }}<template v-if="r.page">·第{{ r.page }}页</template></el-tag>
              </div>
            </div>
          </div>
          <div v-if="loading" class="msg-row assistant"><div class="bubble">正在思考…</div></div>
        </div>
        <div class="chat-input">
          <el-input v-model="question" placeholder="向助手提问(如:什么是导数? 注意回答带引用)" @keyup.enter="send"
                    :disabled="loading" clearable>
            <template #append>
              <el-button :loading="loading" @click="send">{{ loading ? '' : '发送' }}</el-button>
            </template>
          </el-input>
        </div>
      </template>
    </div>

    <!-- 助手管理 -->
    <el-dialog v-model="manageVisible" :title="editing ? '编辑助手' : '新建助手'" width="min(560px, 92vw)">
      <el-form label-width="90px">
        <el-form-item label="名称"><el-input v-model="form.name" placeholder="如:高数答疑助手" /></el-form-item>
        <el-form-item label="绑定课程">
          <el-select v-model="form.courseIds" multiple placeholder="选择课程(知识隔离)" style="width:100%">
            <el-option v-for="c in courses" :key="c.course_id" :label="c.course_name" :value="c.course_id" />
          </el-select>
        </el-form-item>
        <el-form-item label="系统提示词">
          <el-input v-model="form.systemPrompt" type="textarea" :rows="3"
                    placeholder="可补充教学方式与表达偏好；不能覆盖知识库限定与防编造规则" />
        </el-form-item>
        <el-form-item label="回答风格">
          <el-select v-model="form.style" style="width:100%; max-width:200px">
            <el-option label="标准" value="default" />
            <el-option label="简洁" value="concise" />
            <el-option label="详细" value="detailed" />
            <el-option label="启发式导师" value="tutor" />
          </el-select>
        </el-form-item>
        <el-form-item label="上下文轮数"><el-input-number v-model="form.contextRounds" :min="0" :max="10" /></el-form-item>
        <el-form-item label="引用来源">
          <el-switch v-model="form.withReference" :active-value="1" :inactive-value="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="manageVisible = false">取消</el-button>
        <el-button type="primary" @click="saveAssistant">保存</el-button>
      </template>
    </el-dialog>

    <!-- 引用来源抽屉:点击回答中的 [n] 或引用标签打开,支持跳转原文 -->
    <CitationDrawer v-model="citeVisible" :sources="citeSources" :active-index="citeIndex" />
  </div>
</template>

<script setup>
import { nextTick, onMounted, onBeforeUnmount, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus, Edit } from '@element-plus/icons-vue'
import CitationDrawer from '../components/CitationDrawer.vue'
import { splitCitations } from '../utils/citations'
import { api } from '../api'

const assistants = ref([])
const courses = ref([])
const current = ref(null)
const messages = ref([])
const question = ref('')
const sessionId = ref('')
const loading = ref(false)
const bodyRef = ref()

const manageVisible = ref(false)
const editing = ref(false)
const form = ref(defaultForm())

// 引用抽屉状态:打开并定位到第 n 条来源
const citeVisible = ref(false)
const citeSources = ref([])
const citeIndex = ref(0)

function defaultForm() {
  return { assistantId: null, name: '', courseIds: [], systemPrompt: '', model: 'deepseek-chat',
    temperature: 0.7, style: 'default', contextRounds: 3, withReference: 1 }
}

const styleName = (style) => ({ default: '标准', concise: '简洁', detailed: '详细', tutor: '启发式导师' }[style] || '标准')

const load = async () => {
  assistants.value = await api.listAssistants()
  if (assistants.value.length) {
    switchAssistant(assistants.value[0])
  }
}

const switchAssistant = (a) => {
  current.value = a
  messages.value = []
  sessionId.value = (crypto.randomUUID && crypto.randomUUID()) || ('s' + Date.now())
  loading.value = false
  citeVisible.value = false
}

const send = async () => {
  const q = question.value.trim()
  if (!q || !current.value || loading.value) return
  const context = sessionId.value
  const assistantId = current.value.assistantId
  messages.value.push({ role: 'user', content: q })
  question.value = ''
  loading.value = true
  try {
    const resp = await api.ask({ sessionId: context, question: q, assistantId })
    if (sessionId.value !== context) return
    messages.value.push({ role: 'assistant', content: resp.answer, references: resp.references || [] })
  } catch (e) {
    if (sessionId.value !== context) return
    messages.value.push({ role: 'assistant', content: '抱歉,回答失败: ' + (e.message || e) })
  } finally {
    if (sessionId.value === context) {
      loading.value = false
      nextTick(() => { if (bodyRef.value) bodyRef.value.scrollTop = bodyRef.value.scrollHeight })
    }
  }
}

// 打开引用抽屉并定位到第 n 条来源; n 超出范围时夹到有效区间
const openCitation = (msgIndex, n) => {
  const refs = messages.value[msgIndex]?.references || []
  if (!refs.length) return
  citeSources.value = refs
  citeIndex.value = Math.min(Math.max(n, 1), refs.length) - 1
  citeVisible.value = true
}

const openManage = (a) => {
  editing.value = !!a
  form.value = a ? { assistantId: a.assistantId, name: a.name, courseIds: a.courseIds || [],
    systemPrompt: a.systemPrompt || '', model: a.model || 'deepseek-chat', temperature: a.temperature ?? 0.7,
    style: a.style || 'default', contextRounds: a.contextRounds ?? 3, withReference: a.withReference ?? 1 } : defaultForm()
  manageVisible.value = true
}

const saveAssistant = async () => {
  if (!form.value.name.trim()) {
    ElMessage.warning('请填写助手名称')
    return
  }
  if (!form.value.courseIds.length) {
    ElMessage.warning('请至少绑定一门课程')
    return
  }
  if (editing.value) {
    await api.updateAssistant(form.value)
  } else {
    await api.addAssistant(form.value)
  }
  ElMessage.success('已保存')
  manageVisible.value = false
  await load()
}

onMounted(async () => {
  courses.value = await api.listCourses()
  await load()
})
onBeforeUnmount(() => { sessionId.value = '' })
</script>

<style scoped>
.assistant-root {
  display: flex;
  gap: 24px;
  height: calc(100dvh - 128px);
  min-height: 560px;
  min-width: 0;
}

/* 两块面板都是工作面:走全站统一的 .water-deck 语汇(styles.css) */
.asst-panel {
  width: 260px;
  flex-shrink: 0;
  padding: 20px;
  overflow-y: auto;
}

.panel-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  margin-bottom: 22px;
}

.panel-title {
  font-weight: 600;
  font-size: 17px;
}

.asst-item {
  padding: 16px 40px 16px 14px;
  border-radius: 12px;
  cursor: pointer;
  position: relative;
  margin-bottom: 6px;
  border: 1px solid transparent;
}

.asst-item:hover {
  background: var(--well);
}

/* 选中态用强调色描边 + 强调底,而不是沙金——沙金在全站是"警告/待处理"的语义色,
   拿它当选中色会让两处语义打架(工作台里 6 张卡片原来都是金色 hover 边框)。 */
.asst-item.active {
  border-color: var(--accent-line);
  background: var(--accent-wash);
}

.asst-name {
  font-weight: 600;
  font-size: 14px;
  overflow-wrap: anywhere;
}

.asst-sub {
  color: var(--mist);
  font-size: 12px;
  margin-top: 2px;
}

.asst-item .edit {
  position: absolute;
  right: 6px;
  top: 8px;
  color: var(--mist);
  cursor: pointer;
}

.chat-panel {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.chat-empty {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
}

.chat-head {
  padding: 24px 28px;
  border-bottom: 1px solid var(--line);
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
}

.asst-title {
  margin: 0;
  font-size: 20px;
  overflow-wrap: anywhere;
}
.chat-intro { margin: 8px 0 0; font-size: 13px; color: var(--ink-3); line-height: 1.7; }

.chat-body {
  flex: 1;
  overflow-y: auto;
  padding: 28px;
  min-height: 0;
}

.msg-row {
  display: flex;
  margin-bottom: 12px;
}

.msg-row.assistant .bubble {
  background: var(--surface-2);
  border-top-left-radius: 4px;
}

.msg-row.user {
  justify-content: flex-end;
}

.msg-row.user .bubble {
  background: var(--accent-wash);
  border-top-right-radius: 4px;
}

.bubble {
  max-width: 80%;
  padding: 14px 18px;
  border-radius: 16px;
  font-size: 14px;
  line-height: 1.8;
}

.refs {
  margin-top: 8px;
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.ref-tag {
  cursor: pointer;
  max-width: 100%;
  height: auto;
  padding: 5px 8px;
  white-space: normal;
  line-height: 1.6;
}

.chat-input {
  padding: 20px 24px;
  border-top: 1px solid var(--line);
}

.cite-chip {
  cursor: pointer;
  margin: 0 2px;
  vertical-align: baseline;
}

@media (max-width: 900px) {
  .assistant-root { flex-direction: column; height: auto; }
  .asst-panel { width: 100%; max-height: 260px; }
  .chat-panel { flex: none; height: calc(100dvh - 180px); min-height: 480px; }
}
@media (max-width: 560px) {
  .chat-head, .chat-body { padding: 20px; }
  .chat-input { padding: 16px; }
  .bubble { max-width: 94%; }
}
</style>
