<template>
  <div class="user-page" data-page-surface>
    <header class="page-heading"><div><h2>出题模拟</h2><p>从课程资料生成练习，检验掌握程度并回看错题。</p></div></header>
    <div class="exam-navigation">
    <el-tabs v-model="tab">
      <el-tab-pane label="出题模拟" name="gen" />
      <el-tab-pane label="考试记录" name="record" />
      <el-tab-pane label="错题本" name="mistake" />
    </el-tabs>
    </div>

    <!-- 出题 -->
    <div v-if="tab === 'gen'" class="gen-wrap">
      <el-form :inline="true" class="gen-form water-deck">
        <el-form-item label="出处">
          <el-radio-group v-model="sourceType">
            <el-radio :label="0">教材块</el-radio>
            <el-radio :label="2">样卷</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="课程">
          <el-select v-model="courseId" placeholder="选择课程" style="width:180px" @change="loadResources">
            <el-option v-for="c in courses" :key="c.course_id" :label="c.course_name" :value="c.course_id" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="sourceType === 2" label="样卷">
          <el-select v-model="resourceId" placeholder="选择样卷资料" style="width:180px">
            <el-option v-for="r in resources" :key="r.resourceId" :label="r.title" :value="r.resourceId" />
          </el-select>
        </el-form-item>
        <el-form-item label="题量">
          <el-input-number v-model="count" :min="2" :max="20" />
        </el-form-item>
        <el-form-item label="难度">
          <el-radio-group v-model="difficulty">
            <el-radio :label="1">简单</el-radio>
            <el-radio :label="2">中等</el-radio>
            <el-radio :label="3">难</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="generating" @click="generate">生成题目</el-button>
        </el-form-item>
      </el-form>

      <el-alert v-if="generated" type="success" :closable="false" show-icon
                :title="genFrom === 'variant' ? '变式训练卷已生成,本卷不限时,开始后即可作答。' : '试卷已生成。正式考试开始后计时,答案将在交卷后判定。'"
                style="margin-bottom:12px" />

      <!-- 预览 -->
      <div v-if="questions.length && !answering" class="q-list">
        <div v-for="(q, i) in questions" :key="q.questionId" class="q-item water-deck">
          <div class="q-stem"><b>{{ i + 1 }}.</b> [{{ typeName(q.qtype) }}] {{ q.stem }}</div>
          <div v-if="q.options?.length" class="q-opts">
            <div v-for="(op, j) in q.options" :key="j">{{ op }}</div>
          </div>
        </div>
        <el-button type="primary" :loading="starting" @click="startExam">开始模拟考试</el-button>
      </div>

      <!-- 作答 -->
      <div v-else-if="questions.length && answering" class="q-list">
        <el-alert type="warning" :closable="false" show-icon style="margin-bottom:12px"
                  :title="remainingText ? '剩余时间: ' + remainingText : '本试卷不限时'" />
        <div v-for="(q, i) in questions" :key="q.questionId" class="q-item water-deck">
          <div class="q-stem"><b>{{ i + 1 }}.</b> [{{ typeName(q.qtype) }}] {{ q.stem }}</div>
          <template v-if="q.qtype === 0">
            <el-radio-group v-model="answers[q.questionId]">
              <el-radio v-for="(op, j) in q.options" :key="j" :value="optionKey(op)">{{ op }}</el-radio>
            </el-radio-group>
          </template>
          <template v-else-if="q.qtype === 1">
            <el-checkbox-group v-model="answers[q.questionId]">
              <el-checkbox v-for="(op, j) in q.options" :key="j" :value="optionKey(op)">{{ op }}</el-checkbox>
            </el-checkbox-group>
          </template>
          <template v-else-if="q.qtype === 2">
            <el-radio-group v-model="answers[q.questionId]">
              <el-radio label="对">对</el-radio>
              <el-radio label="错">错</el-radio>
            </el-radio-group>
          </template>
          <template v-else>
            <el-input v-model="answers[q.questionId]" placeholder="请输入答案" />
          </template>
        </div>
        <el-button type="primary" :loading="submitting" @click="submit">交卷</el-button>
      </div>

      <el-empty v-if="tab === 'gen' && !questions.length" description="选择出处与参数,点击生成题目" />
    </div>

    <!-- 考试记录 -->
    <div v-if="tab === 'record'" class="exam-table water-deck">
      <el-table :data="exams" v-loading="loadingExams">
        <el-table-column prop="title" label="试卷" min-width="200">
          <template #default="{ row }">
            <el-tag v-if="row.sourceType === 3" size="small" type="warning" style="margin-right:6px">变式训练</el-tag>{{ row.title }}
          </template>
        </el-table-column>
        <el-table-column prop="score" label="得分" width="120" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }"><el-tag :type="row.status === 1 ? 'success' : row.status === 2 ? 'danger' : 'warning'">
            {{ examStatus(row.status) }}
          </el-tag></template>
        </el-table-column>
        <el-table-column label="开始时间" width="170"><template #default="{ row }">{{ formatTime(row.startTime) }}</template></el-table-column>
        <el-table-column label="结束时间" width="170"><template #default="{ row }">{{ formatTime(row.endTime) }}</template></el-table-column>
        <el-table-column prop="durationMin" label="限时(分钟)" width="110" />
        <el-table-column label="操作" width="130">
          <template #default="{ row }">
            <el-button size="small" type="primary" plain :loading="resultLoadingId === row.examId"
                       :disabled="!!resultLoadingId" @click="openResult(row)">查看结果</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!loadingExams && exams.length === 0" description="暂无考试记录" />
    </div>

    <!-- 错题本 -->
    <div v-if="tab === 'mistake'" class="exam-table water-deck">
      <el-alert type="info" :closable="false" show-icon style="margin-bottom:12px"
                title="错题已按间隔重复自动排期。去「复习中心」按到期时间复习,比反复重做整卷更高效。" />
      <el-table :data="mistakeList" v-loading="loadingMistakes">
        <el-table-column prop="stem" label="题干" min-width="240" />
        <el-table-column prop="answer" label="正确答案" width="120" />
        <el-table-column prop="wrongCount" label="错次" width="70" />
        <el-table-column label="复习状态" width="110">
          <template #default="{ row }">
            <el-tag size="small" :type="reviewStatusTag(row.status)">{{ reviewStatusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="下次复习" width="150">
          <template #default="{ row }">{{ formatTime(row.nextReviewTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="190">
          <template #default="{ row }">
            <el-button size="small" type="warning" plain :loading="variantLoadingId === row.mistakeId" @click="genVariants(row)">变式训练</el-button>
            <el-button size="small" type="primary" plain @click="master(row)">已掌握</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!loadingMistakes && mistakeList.length === 0" description="暂无错题" />
    </div>

    <!-- 评分结果 -->
    <el-dialog v-model="resultVisible" title="考试结果" width="min(760px, 92vw)">
      <div v-if="result" class="result">
        <el-alert v-if="result.status === 'expired'" type="error" :closable="false" :title="result.message || '本次考试已截止，未生成评分结果。'" />
        <el-alert v-else-if="result.status === 'in_progress'" type="info" :closable="false" title="考试仍在进行，交卷后可查看答案和评分。" />
        <el-alert v-else-if="result.status === 'grading'" type="warning" :closable="false"
                  :title="result.canRetry ? '评分中断，可使用已保存的作答重试评分。' : '评分正在进行，请稍后重新查看。服务异常重启后，最多等待 30 分钟即可重试。'" />
        <template v-else>
          <div v-if="allGradedFailed" class="result-score">暂无法评分（AI 评分失败，可重试）</div>
          <div v-else class="result-score">得分:{{ result.score }} / {{ result.total }}</div>
          <el-alert v-if="aiFailedCount" type="warning" :closable="false" show-icon
                    :title="`本卷有 ${aiFailedCount} 道主观题尚未评分成功，总分暂不完整，可重试失败题目的评分。`" />
          <div class="result-body">
            <div v-for="(item, i) in (result.items || [])" :key="i" class="result-item">
              <div class="ri-head">
                <span class="ri-title">第 {{ item.order ?? (i + 1) }} 题 · {{ typeName(item.qtype) }}</span>
                <el-tag v-if="item.aiFailed" type="warning" size="small">评分失败</el-tag>
                <el-tag v-else :type="item.correct ? 'success' : 'danger'" size="small">{{ item.correct ? '对' : '错' }}</el-tag>
              </div>
              <div class="ri-stem">{{ item.stem || '—' }}</div>
              <div v-if="item.options?.length" class="ri-options">
                <div v-for="(op, j) in item.options" :key="j">{{ op }}</div>
              </div>
              <div class="ri-line"><span class="ri-label">你的作答:</span><span>{{ displayAnswer(item.userAnswer) }}</span></div>
              <div class="ri-line"><span class="ri-label">参考答案:</span><span>{{ item.correctAnswer || '—' }}</span></div>
              <div v-if="item.analysis" class="ri-line ri-analysis"><span class="ri-label">解析:</span><span>{{ item.analysis }}</span></div>
              <template v-if="item.qtype > 2">
                <div v-if="item.aiComment" class="ri-line ri-analysis"><span class="ri-label">AI 评语:</span><span>{{ item.aiComment }}</span></div>
                <div v-if="item.aiScore != null" class="ri-line"><span class="ri-label">AI 得分:</span><span>{{ item.aiScore }}</span></div>
              </template>
            </div>
            <el-empty v-if="!(result.items || []).length" description="暂无作答明细" />
          </div>
        </template>
        <el-button v-if="result.canRetry" type="primary" :loading="retrying" @click="retryGrading" style="margin-top:16px">重试评分</el-button>
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { api } from '../api'
import { useUserStore } from '../store/user'

const tab = ref('gen')
const route = useRoute()
const user = useUserStore()
const courses = ref([])
const resources = ref([])
const sourceType = ref(0)
const courseId = ref(null)
const resourceId = ref(null)
const count = ref(5)
const difficulty = ref(1)

const generated = ref(false)
const questions = ref([])
const answering = ref(false)
const answers = ref({})
const paperId = ref(null)
const examId = ref(null)
const generating = ref(false)
const starting = ref(false)
const submitting = ref(false)
const remainingSec = ref(null)
let timer = null

const exams = ref([])
const loadingExams = ref(false)
const mistakeList = ref([])
const loadingMistakes = ref(false)

const resultVisible = ref(false)
const result = ref(null)
const resultLoadingId = ref(null)
const retrying = ref(false)
// 本卷 AI 判分失败的主观题数量(结果页据此提示「待复核」与「总分可能偏低」)
const aiFailedCount = computed(() => (result.value?.items || []).filter((i) => i.aiFailed).length)
// 整卷题目都被 AI 判分失败 → 0 分不是真实成绩,不展示误导性的「得分: 0 / X」
const allGradedFailed = computed(() => {
  const items = result.value?.items || []
  return items.length > 0 && items.every((i) => i.aiFailed)
})

const typeName = (t) => ({ 0: '单选', 1: '多选', 2: '判断', 3: '填空', 4: '简答' }[t] || '题')
const displayAnswer = (v) => (v == null || String(v).trim() === '') ? '未作答' : String(v)
const examStatus = (status) => ({ 0: '进行中', 1: '已交卷', 2: '已截止', 3: '评分中' }[status] || '未知')
// 复习调度状态(后端派生值):due 待复习 / retrying 巩固中 / scheduled 已排期
const reviewStatusText = (s) => ({
  due: '待复习', retrying: '巩固中', scheduled: '已排期', graduated: '已掌握'
}[s] || '待复习')
const reviewStatusTag = (s) => ({ due: 'warning', retrying: 'danger', scheduled: 'success', graduated: 'info' }[s] || 'warning')
const formatTime = (time) => time ? String(time).replace('T', ' ').slice(0, 19) : '—'
const optionKey = (option) => String(option || '').match(/^\s*([A-Za-z])(?:[.、:：)）]|\s)/)?.[1]?.toUpperCase() || String(option)
const remainingText = computed(() => remainingSec.value == null ? ''
  : `${String(Math.floor(remainingSec.value / 60)).padStart(2, '0')}:${String(remainingSec.value % 60).padStart(2, '0')}`)

const loadResources = async () => {
  const id = courseId.value
  resourceId.value = null
  resources.value = []
  const docs = id ? await api.listDocs(id) : []
  if (id === courseId.value) resources.value = docs
}

const restoreCourse = async () => {
  if (answering.value || generating.value || starting.value || submitting.value) return
  const requested = route.query.courseId
  const course = courses.value.find(c => String(c.course_id) === requested)
  if (!course || courseId.value === course.course_id) return
  courseId.value = course.course_id
  await loadResources()
}
watch(() => route.query.courseId, restoreCourse)

const generate = async () => {
  if (generating.value || submitting.value || starting.value) return
  if (!courseId.value) {
    ElMessage.warning('请选择课程')
    return
  }
  generating.value = true
  try {
    const data = await api.examGenerate({
      courseId: courseId.value, resourceId: resourceId.value, sourceType: sourceType.value,
      count: count.value, difficulty: difficulty.value
    })
    paperId.value = data.paperId
    questions.value = data.questions || []
    answers.value = {}
    examId.value = null
    stopTimer()
    generated.value = true
    answering.value = false
    ElMessage.success(data.questions?.length ? '已生成 ' + data.questions.length + ' 道题' : '生成成功')
  } finally {
    generating.value = false
  }
}

const startExam = async () => {
  if (!paperId.value || starting.value) return
  starting.value = true
  try {
    const data = await api.examStart(paperId.value)
    examId.value = data.examId
    questions.value = data.questions || []
    answers.value = {}
    answering.value = true
    startTimer(data.deadline)
  } finally {
    starting.value = false
  }
}

const submit = async () => {
  if (!examId.value || submitting.value) return
  const id = examId.value
  submitting.value = true
  const list = (questions.value || []).map((q) => ({
    questionId: q.questionId,
    userAnswer: normalizeAnswer(q, answers.value[q.questionId])
  }))
  try {
    result.value = await api.examSubmit({ examId: id, answers: list })
    resultVisible.value = true
    answering.value = false
    examId.value = null
    stopTimer()
    await Promise.all([loadExams(), loadMistakes()])
  } catch (e) {
    // 交卷可能已经保存；读取服务端状态，避免再次提交/修改答案。
    const saved = await api.examResult(id).catch(() => null)
    if (saved && saved.status !== 'in_progress') {
      result.value = saved
      resultVisible.value = true
      answering.value = false
      examId.value = null
      stopTimer()
      await loadExams()
    }
  } finally {
    submitting.value = false
  }
}

const openResult = async (row) => {
  if (resultLoadingId.value || retrying.value) return
  resultLoadingId.value = row.examId
  try {
    result.value = await api.examResult(row.examId)
    resultVisible.value = true
  } finally { resultLoadingId.value = null }
}

const retryGrading = async () => {
  if (!result.value?.canRetry || retrying.value) return
  const id = result.value.examId
  retrying.value = true
  try {
    result.value = await api.examRetry(id)
    await Promise.all([loadExams(), loadMistakes()])
  } catch {
    result.value = await api.examResult(id).catch(() => result.value)
  } finally { retrying.value = false }
}

const normalizeAnswer = (q, v) => {
  if (v == null) return ''
  if (q.qtype === 0) return optionKey(v)
  if (q.qtype === 1) return Array.isArray(v) ? v.map(optionKey).sort().join(',') : String(v)
  return String(v)
}

const stopTimer = () => {
  if (timer) clearInterval(timer)
  timer = null
  remainingSec.value = null
}

const startTimer = (deadline) => {
  stopTimer()
  if (!deadline) return
  const tick = () => {
    remainingSec.value = Math.max(0, Math.ceil((new Date(deadline).getTime() - Date.now()) / 1000))
    if (remainingSec.value <= 1) {
      remainingSec.value = 0
      clearInterval(timer)
      timer = null
      submit()
    }
  }
  tick()
  if (remainingSec.value > 0) timer = setInterval(tick, 1000)
}

const loadExams = async () => {
  loadingExams.value = true
  try { exams.value = await api.examList() } finally { loadingExams.value = false }
}

const loadMistakes = async () => {
  loadingMistakes.value = true
  try { mistakeList.value = await api.mistakes() } finally { loadingMistakes.value = false }
}

const master = async (row) => {
  await api.masterMistake(row.mistakeId)
  ElMessage.success('已标记掌握')
  await loadMistakes()
}

const variantLoadingId = ref(null)
const genFrom = ref('normal')

const genVariants = async (row) => {
  if (variantLoadingId.value) return
  variantLoadingId.value = row.mistakeId
  try {
    const data = await api.generateVariants(row.mistakeId)
    paperId.value = data.paperId
    questions.value = data.questions || []
    answers.value = {}
    examId.value = null
    stopTimer()
    generated.value = true
    answering.value = false
    genFrom.value = 'variant'
    tab.value = 'gen'
    ElMessage.success('已生成 ' + (data.questions?.length || 0) + ' 道变式题,开始后即可作答')
  } finally {
    variantLoadingId.value = null
  }
}

onMounted(async () => {
  courses.value = (await api.listCourses()).filter(course =>
    user.isAdmin || Number(course.owner_id) === Number(user.userInfo?.userId))
  await restoreCourse()
  await Promise.all([loadExams(), loadMistakes()])
})
onBeforeUnmount(stopTimer)
</script>

<style scoped>
.exam-navigation :deep(.el-tabs__header) { margin: 0; }
.exam-navigation :deep(.el-tabs__item) { color: var(--on-water-2); }
.exam-navigation :deep(.el-tabs__item.is-active) { color: var(--on-water); }
.exam-navigation :deep(.el-tabs__nav-wrap::after) { background: var(--water-line); }
.gen-wrap { display: grid; gap: 20px; min-width: 0; }
.gen-form {
  padding: 28px 28px 8px;
}
.exam-table { padding: 24px; min-width: 0; }
.q-list { width: 100%; max-width: 920px; }

.q-list .q-item {
  padding: 28px;
  margin-bottom: 20px;
}

.q-stem {
  font-size: 16px;
  line-height: 1.9;
  margin-bottom: 18px;
  overflow-wrap: anywhere;
}
.q-item :deep(.el-radio-group), .q-item :deep(.el-checkbox-group) { display: grid; gap: 12px; }
.q-item :deep(.el-radio), .q-item :deep(.el-checkbox) { margin-right: 0; height: auto; align-items: flex-start; }
.q-item :deep(.el-radio__input), .q-item :deep(.el-checkbox__input) { margin-top: 5px; }
.q-item :deep(.el-radio__label), .q-item :deep(.el-checkbox__label) { white-space: normal; line-height: 1.8; overflow-wrap: anywhere; }

.q-opts {
  color: var(--ink-2);
  font-size: 14px;
  line-height: 1.9;
}

.q-answer {
  color: var(--mist);
  font-size: 12px;
}

.result-score {
  font-size: 20px;
  font-weight: 700;
  color: var(--gold);
  margin-bottom: 12px;
}

.result-body {
  max-height: 62vh;
  overflow: auto;
  padding-right: 4px;
}

.result-item {
  background: var(--well);
  border: 1px solid var(--well-line);
  border-radius: 8px;
  padding: 20px;
  margin-bottom: 16px;
  overflow-wrap: anywhere;
}

.ri-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 8px;
}

.ri-title {
  font-size: 14px;
  font-weight: 600;
}

.ri-stem {
  font-size: 14px;
  line-height: 1.6;
  margin-bottom: 6px;
}

.ri-options {
  color: var(--mist);
  font-size: 13px;
  line-height: 1.6;
  margin-bottom: 6px;
}

.ri-line {
  font-size: 13px;
  line-height: 1.6;
  margin-top: 4px;
}

.ri-label {
  color: var(--mist);
  margin-right: 4px;
}

.ri-analysis {
  color: var(--mist);
}

/* 窄屏:行内表单里的下拉/数字框带内联固定宽度(180px 等),一行放不下时会溢出卡片边框
   (320px 实测表单比卡片宽 25px)。改为纵向排列 + 控件占满宽度;
   内联 style 只能用 !important 压过。 */
@media (max-width: 560px) {
  .gen-form { padding: 20px 20px 4px; }
  .exam-table, .q-list .q-item { padding: 20px; }
  .gen-form :deep(.el-form-item) {
    display: block;
    margin-right: 0;
  }
  .gen-form :deep(.el-form-item__content) {
    width: 100%;
  }
  .gen-form :deep(.el-select),
  .gen-form :deep(.el-input-number),
  .gen-form :deep(.el-input) {
    width: 100% !important;
  }
}
</style>
