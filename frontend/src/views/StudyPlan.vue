<template>
  <div class="user-page" data-page-surface>
    <header class="page-heading">
      <div><h2>学习计划</h2><p>把学习目标拆成任务，按自己的节奏逐项完成。</p></div>
      <el-button type="primary" :icon="Plus" @click="openPlan()">新建计划</el-button>
    </header>

    <el-row :gutter="20" v-loading="loading">
      <el-col :xs="24" :sm="12" :md="8" v-for="p in plans" :key="p.planId">
        <div class="plan-card water-deck ui-fx" role="button" tabindex="0" :aria-label="'打开学习计划：' + p.title"
             @click="openPlanDetail(p)" @keydown.enter.self="openPlanDetail(p)" @keydown.space.self.prevent="openPlanDetail(p)">
          <div class="plan-title">
            <h3>{{ p.title }}</h3>
            <el-tag size="small" :type="planStatusTag(p.status)">{{ planStatusText(p.status) }}</el-tag>
          </div>
          <div v-if="p.goal" class="plan-goal">{{ p.goal }}</div>
          <div class="plan-date">{{ p.startDate || '—' }} ~ {{ p.endDate || '—' }}</div>
          <div class="plan-actions">
            <el-button size="small" type="danger" plain @click.stop="removePlan(p)">删除</el-button>
          </div>
        </div>
      </el-col>
    </el-row>
    <el-empty v-if="!loading && plans.length === 0" description="暂无学习计划,点击右上角新建" />

    <!-- 新建计划 -->
    <el-dialog v-model="planVisible" title="新建学习计划" width="min(480px, 92vw)">
      <el-form label-width="80px">
        <el-form-item label="标题"><el-input v-model="planForm.title" placeholder="如:高数期末 80+" /></el-form-item>
        <el-form-item label="目标"><el-input v-model="planForm.goal" placeholder="学习目标(可选)" /></el-form-item>
        <el-form-item label="周期">
          <el-date-picker v-model="range" type="daterange" value-format="YYYY-MM-DD"
                          start-placeholder="开始" end-placeholder="截止" style="width:100%" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="planVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="savePlan">保存</el-button>
      </template>
    </el-dialog>

    <!-- 计划详情:任务 -->
    <el-drawer v-model="detailVisible" :title="currentPlan?.title || ''" size="min(720px, 92vw)">
      <div class="detail-toolbar">
        <el-input v-model="newTask.title" :disabled="taskBusy" placeholder="任务标题(可关联课程/章节/知识点)">
          <template #prepend>任务</template>
        </el-input>
        <el-button type="primary" :loading="taskBusy" @click="addTask">添加</el-button>
      </div>
      <div v-for="t in tasks" :key="t.taskId" class="task-item" :class="{ done: t.done === 1 }">
        <el-checkbox :disabled="taskBusy" :model-value="t.done === 1" @change="toggleTask(t)">{{ t.title }}</el-checkbox>
        <span class="task-date">{{ t.planDate || '未排期' }}</span>
        <el-button size="small" type="danger" text :disabled="taskBusy" @click="removeTask(t)">删除</el-button>
      </div>
      <el-empty v-if="tasks.length === 0" description="暂无任务" />
    </el-drawer>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { api } from '../api'

const plans = ref([])
const loading = ref(false)

const currentPlan = ref(null)

const planVisible = ref(false)
const planForm = ref({ title: '', goal: '' })
const range = ref([])
const saving = ref(false)
const taskBusy = ref(false)
let detailVersion = 0

const detailVisible = ref(false)
const tasks = ref([])
const newTask = ref({ title: '' })

const load = async () => {
  loading.value = true
  try {
    plans.value = await api.listPlans()
  } finally {
    loading.value = false
  }
}

const openPlan = () => {
  if (saving.value) return
  planForm.value = { title: '', goal: '' }
  range.value = []
  planVisible.value = true
}

const savePlan = async () => {
  if (saving.value) return
  if (!planForm.value.title.trim()) {
    ElMessage.warning('请填写标题')
    return
  }
  const d = {
    title: planForm.value.title.trim(),
    goal: planForm.value.goal,
    startDate: range.value?.[0] || null,
    endDate: range.value?.[1] || null
  }
  saving.value = true
  try {
    await api.addPlan(d)
    ElMessage.success('已创建')
    planVisible.value = false
    await load()
  } finally { saving.value = false }
}

const openPlanDetail = async (p) => {
  const version = ++detailVersion
  currentPlan.value = p
  tasks.value = []
  newTask.value.title = ''
  detailVisible.value = true
  const detail = await api.planDetail(p.planId)
  if (version === detailVersion) tasks.value = detail.tasks || []
}

// ponytail: 一个计划面板一次写入一项任务；需要并行操作时改为按任务ID锁。
const writeTask = async (action) => {
  if (taskBusy.value || !currentPlan.value) return
  const version = detailVersion
  const planId = currentPlan.value.planId
  taskBusy.value = true
  try {
    await action(planId)
    const detail = await api.planDetail(planId)
    if (version === detailVersion) tasks.value = detail.tasks || []
  } finally { taskBusy.value = false }
}

const addTask = async () => {
  if (!newTask.value.title.trim()) {
    ElMessage.warning('请输入任务标题')
    return
  }
  const title = newTask.value.title.trim()
  const version = detailVersion
  await writeTask(async (id) => {
    await api.addPlanTask(id, { title })
    if (version === detailVersion) newTask.value.title = ''
  })
}

const toggleTask = async (t) => {
  await writeTask(() => api.togglePlanTask(t.taskId))
}

const removeTask = async (t) => {
  await writeTask(() => api.deletePlanTask(t.taskId))
}

const removePlan = (p) => {
  ElMessageBox.confirm(`删除计划「${p.title}」?`, '提示', { type: 'warning' })
    .then(async () => {
      await api.deletePlan(p.planId)
      ElMessage.success('已删除')
      await load()
    }).catch(() => {})
}

const planStatusTag = (s) => ({ 0: 'primary', 1: 'success', 2: 'info' }[s] || 'info')
const planStatusText = (s) => ({ 0: '进行中', 1: '已完成', 2: '已取消' }[s] || '未知')

onMounted(load)
</script>

<style scoped>
.plan-card {
  min-height: 220px;
  padding: 24px;
  margin-bottom: 20px;
  display: flex;
  flex-direction: column;
  cursor: pointer;
}

.plan-card:hover {
  border-color: var(--accent-line);
  transform: translateY(-4px);
}

.plan-title {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}
.plan-title h3 { min-width: 0; margin: 0; font-size: 19px; line-height: 1.5; overflow-wrap: anywhere; }
.plan-title .el-tag { flex-shrink: 0; margin-top: 3px; }

.plan-goal {
  color: var(--mist);
  font-size: 13px;
  margin: 18px 0;
  line-height: 1.75;
  overflow-wrap: anywhere;
}

.plan-date {
  color: var(--mist);
  font-size: 12px;
  margin-top: auto;
}

.plan-actions {
  margin-top: 16px;
  text-align: right;
}

.detail-toolbar {
  display: flex;
  gap: 8px;
  margin-bottom: 24px;
}
.detail-toolbar .el-input { flex: 1; min-width: 0; }

.task-item {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  padding: 14px 4px;
  border-bottom: 1px solid var(--line);
}
.task-item :deep(.el-checkbox) { max-width: 100%; height: auto; }
.task-item :deep(.el-checkbox__label) { white-space: normal; overflow-wrap: anywhere; line-height: 1.7; }
.task-item :deep(.el-checkbox__input) { align-self: flex-start; margin-top: 5px; }

.task-item.done {
  color: var(--mist);
  text-decoration: line-through;
}

.task-date {
  color: var(--mist);
  font-size: 12px;
  flex: 1;
  text-align: right;
}
@media (max-width: 560px) {
  .plan-card { min-height: 200px; padding: 20px; }
  .detail-toolbar { flex-wrap: wrap; }
  .detail-toolbar .el-input { flex-basis: 100%; }
  .task-date { flex-basis: 65%; text-align: left; }
}
</style>
