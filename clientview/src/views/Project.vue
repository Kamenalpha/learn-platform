<template>
  <div class="user-page" data-page-surface>
    <header class="page-heading">
      <div><h2>项目辅导</h2><p>从项目需求到技术方案、任务清单和阶段计划。</p></div>
      <el-button type="primary" :icon="Plus" @click="openCreate">新建项目</el-button>
    </header>

    <el-row :gutter="20" v-loading="loading">
      <el-col :xs="24" :sm="12" :md="8" v-for="p in projects" :key="p.projectId">
        <div class="proj-card water-deck ui-fx" role="button" tabindex="0" :aria-label="'打开项目：' + p.projectTitle"
             @click="openDetail(p)" @keydown.enter.self="openDetail(p)" @keydown.space.self.prevent="openDetail(p)">
          <h3 class="proj-title">{{ p.projectTitle }}</h3>
          <div class="proj-req">{{ p.requirement || '未填写需求' }}</div>
          <div class="proj-footer"><span class="proj-time">{{ formatTime(p.createTime) }}</span>
            <el-button size="small" type="danger" text @click.stop="removeProject(p)">删除</el-button>
          </div>
        </div>
      </el-col>
    </el-row>
    <el-empty v-if="!loading && projects.length === 0" description="暂无项目,点击右上角新建" />

    <!-- 新建 -->
    <el-dialog v-model="createVisible" title="新建项目辅导" width="min(560px, 92vw)">
      <el-form label-width="90px">
        <el-form-item label="项目题目"><el-input v-model="form.projectTitle" placeholder="如:校园二手交易平台" /></el-form-item>
        <el-form-item label="需求">
          <el-input v-model="form.requirement" type="textarea" :rows="5" placeholder="描述项目需求(越详细,AI辅导越准)" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="creating" @click="create">AI 生成辅导方案</el-button>
      </template>
    </el-dialog>

    <!-- 详情 -->
    <el-drawer v-model="detailVisible" :title="current?.projectTitle || ''" size="min(800px, 92vw)">
      <div v-if="current" class="proj-detail">
        <div class="sub-title">技术方案</div>
        <div class="pre-wrap">{{ current.techSolution }}</div>
        <div class="sub-title">任务清单</div>
        <ul><li v-for="(t, i) in parseList(current.taskList)" :key="i">{{ t }}</li></ul>
        <div class="sub-title">阶段计划</div>
        <ul><li v-for="(t, i) in parseList(current.stagePlan)" :key="i">{{ t }}</li></ul>
        <div class="sub-title">报告/文档大纲</div>
        <div class="pre-wrap">{{ current.docContent }}</div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { api } from '../api'

const projects = ref([])
const loading = ref(false)
const createVisible = ref(false)
const form = ref({ projectTitle: '', requirement: '' })
const creating = ref(false)
const detailVisible = ref(false)
const current = ref(null)

const load = async () => {
  loading.value = true
  try { projects.value = await api.listProjects() } finally { loading.value = false }
}

const openCreate = () => {
  form.value = { projectTitle: '', requirement: '' }
  createVisible.value = true
}

const create = async () => {
  if (!form.value.projectTitle.trim()) {
    ElMessage.warning('请填写项目题目')
    return
  }
  creating.value = true
  try {
    await api.createProject(form.value)
    ElMessage.success('项目辅导方案已生成')
    createVisible.value = false
    await load()
  } finally { creating.value = false }
}

const openDetail = async (p) => {
  current.value = await api.projectDetail(p.projectId)
  detailVisible.value = true
}

const removeProject = (p) => {
  ElMessageBox.confirm(`删除项目「${p.projectTitle}」?`, '提示', { type: 'warning' })
    .then(async () => { await api.deleteProject(p.projectId); ElMessage.success('已删除'); await load() })
    .catch(() => {})
}

const parseList = (s) => {
  if (!s) return []
  try {
    const arr = JSON.parse(s)
    return Array.isArray(arr) ? arr : []
  } catch { return [] }
}

const formatTime = (t) => (t ? String(t).replace('T', ' ').slice(0, 16) : '')

onMounted(load)
</script>

<style scoped>
.proj-card {
  min-height: 220px;
  padding: 24px;
  margin-bottom: 20px;
  display: flex;
  flex-direction: column;
  cursor: pointer;
}

.proj-card:hover {
  border-color: var(--accent-line);
  transform: translateY(-4px);
}

.proj-title {
  margin: 0;
  font-size: 19px;
  line-height: 1.5;
  overflow-wrap: anywhere;
}

.proj-req {
  color: var(--mist);
  font-size: 13px;
  margin: 16px 0 22px;
  line-height: 1.75;
  display: -webkit-box;
  -webkit-line-clamp: 3;
  -webkit-box-orient: vertical;
  overflow-wrap: anywhere;
  overflow: hidden;
}
.proj-footer { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 8px; margin-top: auto; }

.proj-time {
  color: var(--mist);
  font-size: 12px;
}

.proj-detail .sub-title {
  font-weight: 600;
  margin: 28px 0 12px;
  font-size: 17px;
}
.proj-detail { line-height: 1.85; overflow-wrap: anywhere; }
.proj-detail ul { padding-left: 22px; }
.proj-detail li { padding: 5px 0; }
@media (max-width: 560px) { .proj-card { min-height: 200px; padding: 20px; } }
</style>
