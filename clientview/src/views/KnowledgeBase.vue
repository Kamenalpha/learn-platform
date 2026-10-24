<template>
  <div class="page-card kb-root" data-page-surface data-card-title="我的知识库">
    <header class="kb-heading">
      <div class="heading-copy">
        <span class="heading-icon"><el-icon><Collection /></el-icon></span>
        <div><h1>我的知识库</h1><p>把课程资料整理在一起，让每次问答都有依据。</p></div>
      </div>
      <span class="course-total">{{ courses.length }} 门课程</span>
    </header>
    <p v-if="courseError" class="load-error" role="alert">{{ courseError }} <el-button link type="primary" @click="loadSubjects">重试</el-button></p>

    <div class="subject-bar">
      <span class="subject-caption">学科</span>
      <el-tabs v-model="activeSubject" class="subject-tabs" @tab-change="onSubjectChange">
        <el-tab-pane v-for="s in subjects" :key="s.subjectId" :name="String(s.subjectId)">
          <template #label>{{ s.subjectName }}</template>
        </el-tab-pane>
      </el-tabs>
    </div>

    <section v-if="!selectedCourse" class="course-area">
      <div class="sec-head">
        <div><h2>我的课程</h2><p>选择一门课程，查看章节与教材。</p></div>
        <el-button type="primary" :icon="Plus" @click="openCourseDialog()">新建课程</el-button>
      </div>
      <div class="course-grid" v-loading="courseLoading">
        <button v-for="c in visibleCourses" :key="c.course_id" type="button"
          class="course-card ui-fx" :data-card-title="c.course_name" @click="openCourse(c)">
          <span class="course-symbol"><el-icon><Collection /></el-icon></span>
          <span class="course-desc">{{ c.subject_name || '课程资料' }}</span>
          <span class="course-name">{{ c.course_name }}</span>
          <span class="course-meta">
            <el-tag size="small" :type="visTag(c)">{{ visText(c) }}</el-tag>
            <span>{{ c.doc_count || 0 }} 份资料</span>
          </span>
          <span class="course-enter">查看课程 <el-icon><ArrowRight /></el-icon></span>
        </button>
      </div>
      <el-empty v-if="!courseLoading && visibleCourses.length === 0" description="该学科暂无课程，点击右上角新建" />
    </section>

    <section v-else class="course-detail">
      <div class="detail-head">
        <div class="detail-title">
          <el-button :icon="ArrowLeft" text class="back-button" @click="closeCourse">返回课程</el-button>
          <h2>{{ selectedCourse.course_name }}</h2>
          <el-tag size="small" :type="visTag(selectedCourse)">{{ visText(selectedCourse) }}</el-tag>
        </div>
        <div class="detail-actions">
          <el-button v-if="canManageCourse" size="small" :type="courseVisButtonType" plain @click="toggleCoursePublic">
            {{ courseVisButtonLabel }}
          </el-button>
          <el-button v-if="userStore.isAdmin" size="small" @click="openCourseDialog(selectedCourse)">编辑</el-button>
          <el-button size="small" type="danger" plain @click="removeCourse(selectedCourse)">删除</el-button>
          <el-button type="primary" :icon="Upload" @click="uploadVisible = true">上传资料</el-button>
        </div>
      </div>

      <div v-if="readyResources.length && canManageCourse" class="course-next water-deck">
        <div><strong>资料已就绪，继续理解这门课</strong><p>{{ readyResources.length }} 份资料可用于检索，提问时限定在本课程。</p></div>
        <div class="detail-actions">
          <router-link :to="{ path: '/chat', query: { courseId: String(selectedCourse.course_id) } }" class="next-link">基于本课程提问 →</router-link>
          <router-link :to="{ path: '/exam', query: { courseId: String(selectedCourse.course_id) } }" class="next-link">练习本课程 →</router-link>
        </div>
      </div>
      <p v-if="resourceError" class="load-error" role="alert">{{ resourceError }} <el-button link type="primary" @click="loadCourseDetail">重试加载</el-button></p>
      <p v-if="operationError" class="load-error" role="alert">{{ operationError }}</p>
      <div class="detail-grid">
        <section class="tree-card">
          <div class="sub-head"><h3>章节与知识点</h3><el-icon><Share /></el-icon></div>
          <el-tree :data="chapterTree" :props="{ label: 'label', children: 'children' }" node-key="key"
            :expand-on-click-node="false" default-expand-all>
            <template #default="{ data }"><span class="tree-node">{{ data.label }}</span></template>
          </el-tree>
          <p v-if="chapterTree.length === 0" class="tree-empty">暂无章节，可在下方新建。</p>
          <div class="add-node">
            <el-input v-model="newChapterName" size="small" placeholder="新增章节名" aria-label="新增章节名" />
            <el-button size="small" type="primary" plain @click="addChapter">添加</el-button>
          </div>
        </section>

        <section class="table-card">
          <div class="sub-head"><h3>课程资料</h3><span>{{ resources.length }} 份资料</span></div>
          <el-table :data="resources" v-loading="resLoading" class="resource-table"
            empty-text="该课程暂无资料，点击上方上传">
            <el-table-column prop="title" label="资料名称" min-width="220">
              <template #default="{ row }">
                <span class="doc-title"><el-icon><Document /></el-icon><span>{{ row.title }}</span></span>
              </template>
            </el-table-column>
            <el-table-column label="类型" width="84">
              <template #default="{ row }"><el-tag :type="typeTag(row.fileType)" size="small">{{ row.fileType }}</el-tag></template>
            </el-table-column>
            <el-table-column label="解析状态" width="112">
              <template #default="{ row }">
                <el-tooltip :content="row.failReason || ''" :disabled="!row.failReason">
                  <el-tag :type="statusTag(row.parseStatus)" size="small">{{ statusText(row.parseStatus) }}</el-tag>
                </el-tooltip>
                <p v-if="row.parseStatus === 2" class="parse-failure">{{ row.failReason || '未能提取有效文本，请检查文件后重试解析。' }}</p>
              </template>
            </el-table-column>
            <el-table-column prop="chunkCount" label="分块" width="76" />
            <el-table-column label="操作" width="276">
              <template #default="{ row }">
                <div class="doc-actions">
                  <el-button size="small" @click="preview(row)">预览</el-button>
                  <el-button size="small" @click="openFile(row)">原文件</el-button>
                  <el-button size="small" type="primary" plain :loading="reparsing === row.resourceId" :disabled="reparsing !== null && reparsing !== row.resourceId" @click="reparse(row)">{{ row.parseStatus === 2 ? '重试解析' : '重解析' }}</el-button>
                  <el-button size="small" type="danger" plain @click="removeDoc(row)">删除</el-button>
                </div>
              </template>
            </el-table-column>
          </el-table>
        </section>
      </div>
    </section>

    <!-- 上传 -->
    <el-dialog v-model="uploadVisible" title="上传教材/资料" width="440px">
      <el-form label-width="80px">
        <el-form-item label="标题">
          <el-input v-model="uploadTitle" placeholder="留空则取文件名" />
        </el-form-item>
        <el-form-item label="所属课程">
          <el-select v-model="uploadCourseId" style="width:100%" placeholder="选择课程">
            <el-option v-for="c in visibleCourses" :key="c.course_id" :label="c.course_name" :value="c.course_id" />
          </el-select>
        </el-form-item>
        <el-form-item label="文件">
          <input type="file" :accept="accept" @change="onFileChange" />
        </el-form-item>
        <div style="color:var(--mist);font-size:12px;line-height:1.5">
          支持 PDF / Word / PPT / TXT,≤100MB;上传后自动解析入库(扫描件走 OCR)。扫描件需平台已配置 OCR 服务,否则会解析为空。
        </div>
      </el-form>
      <template #footer>
        <el-button @click="uploadVisible = false">取消</el-button>
        <el-button type="primary" :loading="uploading" @click="doUpload">上传并解析</el-button>
      </template>
    </el-dialog>

    <!-- 分块预览 -->
    <el-drawer v-model="previewVisible" :title="'分块预览 - ' + (currentDoc?.title || '')" size="min(800px, 92vw)">
      <div v-for="ch in chunks" :key="ch.chunkId" class="chunk-item">
        <div class="chunk-head">#{{ ch.chunkIndex }}<el-tag v-if="ch.pageNum" size="small" style="margin-left:8px">第{{ ch.pageNum }}页</el-tag></div>
        <div class="pre-wrap chunk-body">{{ ch.content }}</div>
      </div>
      <el-empty v-if="chunks.length === 0" description="暂无分块,请先解析" />
    </el-drawer>
  </div>
</template>

<script setup>
import { computed, onMounted, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Upload, ArrowLeft, ArrowRight, Collection, Document, Share } from '@element-plus/icons-vue'
import { api } from '../api'
import { useUserStore } from '../store/user'

const userStore = useUserStore()
const route = useRoute(), router = useRouter()
const accept = '.pdf,.doc,.docx,.ppt,.pptx,.txt'

const subjects = ref([])
const courses = ref([])
const activeSubject = ref('')
const courseLoading = ref(false)
const courseError = ref(''), resourceError = ref(''), operationError = ref('')

const selectedCourse = ref(null)
const resources = ref([])
const resLoading = ref(false)
const chapterTree = ref([])
const newChapterName = ref('')
let courseVersion = 0

const uploadVisible = ref(false)
const uploadTitle = ref('')
const uploadCourseId = ref(null)
const uploadFile = ref(null)
const uploading = ref(false)

const previewVisible = ref(false)
const currentDoc = ref(null)
const chunks = ref([])
const reparsing = ref(null)
const readyResources = computed(() => resources.value.filter(doc => doc.parseStatus === 1 && doc.chunkCount > 0))

const visibleCourses = computed(() =>
  courses.value.filter((c) => String(c.subject_id) === activeSubject.value))

const loadSubjects = async () => {
  courseError.value = ''
  try {
    subjects.value = await api.listSubjects()
    if (!activeSubject.value && subjects.value.length) activeSubject.value = String(subjects.value[0].subjectId)
    await loadCourses()
    await restoreCourse()
  } catch { courseError.value = '课程加载失败，请检查连接后重试。' }
}

const loadCourses = async () => {
  courseLoading.value = true
  try {
    courses.value = await api.listCourses()
  } finally {
    courseLoading.value = false
  }
}

const onSubjectChange = () => {
  closeCourse()
}

const openCourse = async (c, syncQuery = true) => {
  closeCourse(false)
  selectedCourse.value = c
  activeSubject.value = String(c.subject_id ?? activeSubject.value)
  uploadCourseId.value = c.course_id
  if (syncQuery) router.replace({ path: '/kb', query: { ...route.query, courseId: String(c.course_id) } })
  await loadCourseDetail()
}

const closeCourse = (syncQuery = true) => {
  courseVersion++
  selectedCourse.value = null
  resources.value = []
  chapterTree.value = []
  resLoading.value = false
  newChapterName.value = ''
  previewVisible.value = false
  currentDoc.value = null
  chunks.value = []
  resourceError.value = ''
  operationError.value = ''
  if (syncQuery && route.query.courseId != null) {
    const query = { ...route.query }; delete query.courseId
    router.replace({ path: '/kb', query })
  }
}

const restoreCourse = async () => {
  const requested = route.query.courseId
  if (requested == null) { if (selectedCourse.value) closeCourse(false); return }
  if (String(selectedCourse.value?.course_id) === requested) return
  const course = courses.value.find(item => String(item.course_id) === requested)
  if (!course) {
    closeCourse(false)
    courseError.value = '该课程不存在或不在当前账号的课程列表中。'
    return
  }
  courseError.value = ''
  await openCourse(course, false)
}
watch(() => route.query.courseId, restoreCourse)

const loadCourseDetail = async () => {
  const version = courseVersion
  resourceError.value = ''
  try { await Promise.all([loadResources(), loadChapters()]) }
  catch { if (version === courseVersion) resourceError.value = '课程资料或章节加载失败，请重试。' }
}

const loadResources = async () => {
  const courseId = selectedCourse.value?.course_id
  const version = courseVersion
  if (!courseId) return
  resLoading.value = true
  try {
    const docs = await api.listDocs(courseId)
    if (version === courseVersion) resources.value = docs
  } finally {
    if (version === courseVersion) resLoading.value = false
  }
}

const loadChapters = async () => {
  const courseId = selectedCourse.value?.course_id
  const version = courseVersion
  if (!courseId) return
  const list = await api.listChapters(courseId)
  if (version !== courseVersion) return
  const nodes = new Map(list.map((c) => [c.chapterId, {
      key: 'ch-' + c.chapterId,
      label: c.chapterName || ('章节' + c.chapterId),
      chapter: c,
      children: []
    }]))
  const roots = []
  for (const c of list) {
    const node = nodes.get(c.chapterId)
    const parent = nodes.get(c.parentId)
    if (parent && parent !== node) parent.children.push(node)
    else roots.push(node)
  }
  chapterTree.value = roots
  // 使用已有知识点 API；每次课程加载只读一次各章节，失败仍保留章节树。
  await Promise.all(list.map(async (c) => {
    try {
      const points = await api.listKnowledgePoints(c.chapterId)
      if (version !== courseVersion) return
      nodes.get(c.chapterId).children.push(...points.map((kp) => ({
        key: 'kp-' + kp.kpId, label: kp.kpName || ('知识点' + kp.kpId), knowledgePoint: kp
      })))
    } catch { /* request 已提示；保留可读章节 */ }
  }))
  if (version === courseVersion) chapterTree.value = [...roots]
}

const addChapter = async () => {
  const courseId = selectedCourse.value?.course_id
  const version = courseVersion
  if (!courseId) return
  if (!newChapterName.value.trim()) {
    ElMessage.warning('请输入章节名')
    return
  }
  await api.addChapter({ courseId, chapterName: newChapterName.value.trim() })
  if (version !== courseVersion) return
  newChapterName.value = ''
  ElMessage.success('章节已添加')
  await loadChapters()
}

// 课程 CRUD
const openCourseDialog = (course) => {
  ElMessageBox.prompt('课程名称', course ? '编辑课程' : '新建课程', {
    inputValue: course ? course.course_name : '',
    inputPlaceholder: '如:高等数学(第一章)'
  }).then(async ({ value }) => {
    if (!value.trim()) return
    await (course ? api.updateCourse : api.addCourse)({
      courseId: course ? course.course_id : undefined,
      subjectId: Number(activeSubject.value),
      courseName: value.trim()
    })
    ElMessage.success(course ? '已更新' : '已创建')
    await loadCourses()
  }).catch(() => {})
}

const removeCourse = (c) => {
  ElMessageBox.confirm(`删除课程「${c.course_name}」?`, '提示', { type: 'warning' })
    .then(async () => {
      await api.deleteCourse(c.course_id)
      ElMessage.success('已删除')
      if (selectedCourse.value?.course_id === c.course_id) closeCourse()
      await loadCourses()
    }).catch(() => {})
}

// 上传
const onFileChange = (e) => {
  uploadFile.value = e.target.files[0] || null
  if (!uploadTitle.value && uploadFile.value) {
    uploadTitle.value = uploadFile.value.name.replace(/\.[^.]+$/, '')
  }
}

const doUpload = async () => {
  if (uploading.value) return
  const courseId = uploadCourseId.value || selectedCourse.value?.course_id
  if (!courseId) {
    ElMessage.warning('请选择所属课程')
    return
  }
  if (!uploadFile.value) {
    ElMessage.warning('请选择文件')
    return
  }
  uploading.value = true
  const formData = new FormData()
  formData.append('file', uploadFile.value)
  formData.append('courseId', courseId)
  try {
    const doc = await api.uploadDoc(formData)
    if (doc.parseStatus === 1 && doc.chunkCount > 0) ElMessage.success('上传并解析成功，可以开始课程提问')
    else ElMessage.warning(doc.failReason || '资料已保存，但尚未解析成功，请在资料列表重试解析。')
    uploadVisible.value = false
    uploadFile.value = null
    uploadTitle.value = ''
    if (selectedCourse.value && String(selectedCourse.value.course_id) === String(courseId)) {
      await loadResources()
    }
  } catch {
    ElMessage.error('上传失败，已保留所选文件，请检查连接后重新上传。')
  } finally {
    uploading.value = false
  }
}

// 预览 / 原文件 / 重解析 / 删除
const preview = async (row) => {
  const version = courseVersion
  currentDoc.value = row
  chunks.value = []
  const detail = await api.docDetail(row.resourceId)
  if (version !== courseVersion || currentDoc.value?.resourceId !== row.resourceId) return
  chunks.value = detail.chunks
  previewVisible.value = true
}
onBeforeUnmount(() => closeCourse(false))

const openFile = async (row) => {
  try {
    const res = await api.fetchDocFile(row.resourceId)
    const blob = new Blob([res.data])
    const url = URL.createObjectURL(blob)
    window.open(url, '_blank')
  } catch (e) {
    ElMessage.error('打开原文件失败')
  }
}

const reparse = async (row) => {
  if (reparsing.value !== null) return
  const version = courseVersion
  reparsing.value = row.resourceId
  operationError.value = ''
  try {
    await api.reparseDoc(row.resourceId)
    if (version !== courseVersion) return
    await loadResources()
    if (version !== courseVersion) return
    const updated = resources.value.find(doc => doc.resourceId === row.resourceId)
    if (updated?.parseStatus === 1 && updated.chunkCount > 0) ElMessage.success('解析成功，可以开始课程提问')
    else operationError.value = updated?.failReason || '仍未解析出有效文本，请检查文件或更换文字版资料后重试。'
  } catch {
    if (version === courseVersion) operationError.value = '重新解析失败，资料已保留，请稍后点击“重试解析”。'
  } finally {
    reparsing.value = null
  }
}

const removeDoc = (row) => {
  ElMessageBox.confirm(`删除资料「${row.title}」将同时删除其向量与分块,确定?`, '提示', { type: 'warning' })
    .then(async () => {
      await api.deleteDoc(row.resourceId)
      ElMessage.success('已删除')
      await loadResources()
    }).catch(() => {})
}

const typeTag = (t) => ({ pdf: 'danger', word: 'primary', ppt: 'warning', txt: 'info' }[t] || 'info')
const statusTag = (s) => ({ 0: 'info', 1: 'success', 2: 'danger' }[s] || 'info')
const statusText = (s) => ({ 0: '未解析', 1: '已解析', 2: '解析失败' }[s] || '未知')
const visTag = (c) => {
  if (Number(c?.visibility) === 1) {
    return Number(c?.audit_status) === 1 ? 'success' : Number(c?.audit_status) === 2 ? 'danger' : 'warning'
  }
  return { 0: 'info', 2: 'warning' }[c?.visibility] ?? 'info'
}
const visText = (c) => {
  if (Number(c?.visibility) === 1) {
    return Number(c?.audit_status) === 1 ? '公开' : Number(c?.audit_status) === 2 ? '未通过' : '待审核'
  }
  return { 0: '私有', 2: '分享' }[c?.visibility] ?? '未知'
}

// 课程公开申请:归属者或管理员可发起,审核通过后游客可见
const isCourseOwner = computed(() =>
  selectedCourse.value && userStore.userInfo && selectedCourse.value.owner_id === userStore.userInfo.userId)
const canManageCourse = computed(() => !!selectedCourse.value && (isCourseOwner.value || userStore.isAdmin))
const courseVisButtonLabel = computed(() => {
  const c = selectedCourse.value
  if (!c) return ''
  if (Number(c.visibility) !== 1) return '设为公开'
  return Number(c.audit_status) === 1 ? '取消公开' : '重新提交审核'
})
const courseVisButtonType = computed(() => {
  const c = selectedCourse.value
  if (!c) return 'primary'
  if (Number(c.visibility) !== 1) return 'success'
  return Number(c.audit_status) === 1 ? 'info' : 'warning'
})

const toggleCoursePublic = async () => {
  const c = selectedCourse.value
  const version = courseVersion
  if (!c) return
  const goPublic = Number(c.visibility) !== 1
  if (goPublic) {
    try {
      await ElMessageBox.confirm(
        '公开后课程将进入平台「公开资源」并接受管理员审核,通过后游客可见;确认提交?',
        '设为公开', { type: 'info' })
    } catch (e) { return }
  }
  await api.updateCourse({
    courseId: c.course_id,
    subjectId: c.subject_id,
    courseName: c.course_name,
    description: c.description,
    visibility: goPublic ? 1 : 0
  })
  ElMessage.success(goPublic ? '已提交公开申请,待管理员审核' : '已设为私有')
  await loadCourses()
  if (version !== courseVersion) return
  const fresh = courses.value.find((x) => x.course_id === c.course_id)
  if (fresh) {
    selectedCourse.value = fresh
  } else {
    closeCourse()
  }
}

onMounted(async () => {
  await loadSubjects()
})
</script>

<style scoped>
.kb-root { min-height: 100%; }
.course-next { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 18px; padding: 20px; margin-bottom: 20px; }
.course-next p { margin: 6px 0 0; font-size: 13px; color: var(--ink-2); }
.next-link { color: var(--accent-strong); padding: 10px 0; font-size: 14px; font-weight: 600; }
.load-error,.parse-failure { color: var(--el-color-danger); font-size: 13px; line-height: 1.6; }
.parse-failure { margin: 5px 0 0; overflow-wrap: anywhere; font-size: 11px; }
.kb-heading { display: flex; align-items: center; justify-content: space-between; gap: 20px; margin-bottom: 28px; }
.heading-copy { display: flex; align-items: center; gap: 16px; min-width: 0; }
.heading-icon { display: grid; place-items: center; flex-shrink: 0; width: 48px; height: 48px; border-radius: 14px; color: var(--accent-strong); background: var(--accent-wash-2); font-size: 25px; }
.kb-heading h1 { margin: 0; color: var(--ink); font-size: clamp(22px, 2.2vw, 30px); font-weight: 650; line-height: 1.25; }
.kb-heading p { margin: 8px 0 0; color: var(--ink-3); font-size: 13px; line-height: 1.6; }
.course-total { flex-shrink: 0; color: var(--ink-3); font-size: 12px; white-space: nowrap; }
.subject-bar { display: flex; align-items: center; gap: 24px; margin-bottom: 28px; border-bottom: 1px solid var(--line); }
.subject-caption { color: var(--ink-3); font-size: 12px; flex-shrink: 0; padding-bottom: 9px; }
.subject-tabs { flex: 1; min-width: 0; }
.subject-tabs :deep(.el-tabs__header) { margin: 0; }
.subject-tabs :deep(.el-tabs__nav-wrap::after) { display: none; }
.subject-tabs :deep(.el-tabs__item) { height: 44px; padding: 0 24px; color: var(--ink-2); font-size: 14px; font-weight: 500; }
.subject-tabs :deep(.el-tabs__item.is-active) { color: var(--accent-strong); font-weight: 650; }
.subject-tabs :deep(.el-tabs__active-bar) { height: 3px; border-radius: 3px; }
.sec-head { display: flex; align-items: center; justify-content: space-between; gap: 16px; margin-bottom: 20px; }
.sec-head h2, .detail-title h2 { margin: 0; font-size: 20px; font-weight: 650; color: var(--ink); line-height: 1.4; }
.sec-head p { margin: 6px 0 0; color: var(--ink-3); font-size: 13px; }
.course-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 16px; min-height: 80px; }
.course-card {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 10px;
  min-width: 0;
  min-height: 214px;
  padding: 22px;
  border: 1px solid var(--line);
  border-radius: 15px;
  background: var(--well);
  color: var(--ink);
  font: inherit;
  text-align: left;
  cursor: pointer;
  transition: transform var(--dur) var(--ease-out-quart), border-color var(--dur) var(--ease-out-quart), background var(--dur) var(--ease-out-quart), box-shadow var(--dur) var(--ease-out-quart);
}
.course-card:hover { transform: translateY(-3px); background: var(--surface); border-color: var(--accent-line); box-shadow: var(--shadow-card); }
.course-card:active { transform: translateY(0) scale(.99); }
.course-card:focus-visible { outline-color: var(--accent-strong); }
.course-symbol { display: grid; place-items: center; width: 38px; height: 38px; border-radius: 10px; color: var(--accent-strong); background: var(--accent-wash-2); font-size: 21px; }
.course-desc { color: var(--ink-3); font-size: 11px; }
.course-name { font-size: 17px; font-weight: 600; line-height: 1.5; overflow-wrap: anywhere; }
.course-meta { display: flex; flex-wrap: wrap; align-items: center; gap: 10px; color: var(--ink-3); font-size: 12px; }
.course-enter { display: flex; align-items: center; justify-content: space-between; gap: 12px; width: 100%; margin-top: auto; padding-top: 10px; color: var(--accent-strong); font-size: 12px; }
.detail-head { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 18px; margin-bottom: 22px; }
.detail-title { display: flex; flex-wrap: wrap; align-items: center; gap: 12px; min-width: 0; }
.detail-title h2 { overflow-wrap: anywhere; }
.back-button { order: 2; }
.detail-actions { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; }
.detail-actions .el-button + .el-button, .doc-actions .el-button + .el-button { margin-left: 0; }
.detail-grid { display: grid; grid-template-columns: minmax(210px, .9fr) minmax(0, 2.7fr); gap: 18px; align-items: start; }
.tree-card, .table-card { min-width: 0; padding: 20px; border: 1px solid var(--well-line); border-radius: 14px; background: var(--well); }
.tree-card { min-height: 320px; }
.sub-head { display: flex; align-items: center; justify-content: space-between; gap: 12px; margin-bottom: 18px; }
.sub-head h3 { margin: 0; color: var(--ink); font-size: 15px; font-weight: 650; }
.sub-head > span, .sub-head > .el-icon { color: var(--ink-3); font-size: 12px; }
.tree-card :deep(.el-tree) { background: transparent; color: var(--ink-2); }
.tree-card :deep(.el-tree-node__content) { min-height: 38px; border-radius: 7px; }
.tree-node { min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; font-size: 13px; }
.tree-empty { margin: 26px 0; color: var(--ink-3); font-size: 12px; line-height: 1.7; }
.add-node { display: flex; align-items: center; gap: 8px; margin-top: 24px; }
.add-node .el-input { flex: 1; min-width: 0; }
.resource-table { border: 1px solid var(--line); border-radius: 10px; }
.resource-table :deep(.el-table__cell) { padding: 15px 0; }
.resource-table :deep(.el-table__header .cell) { color: var(--ink-2); font-size: 12px; font-weight: 500; }
.doc-title { display: flex; align-items: center; gap: 9px; color: var(--ink); }
.doc-title .el-icon { flex-shrink: 0; color: var(--accent); font-size: 20px; }
.doc-title > span { min-width: 0; overflow-wrap: anywhere; }
.doc-actions { display: flex; align-items: center; gap: 6px; }
.chunk-item { margin-bottom: 20px; }
.chunk-head { margin-bottom: 8px; color: var(--accent-strong); font-size: 13px; font-weight: 600; }
.chunk-body { max-height: 300px; padding: 16px; overflow-y: auto; border: 1px solid var(--line); border-radius: 10px; background: var(--surface-2); color: var(--ink-2); font-size: 13px; line-height: 1.8; white-space: pre-wrap; }
:global(html.fx-on) .course-area, :global(html.fx-on) .course-detail { animation: courseOpen var(--dur-mid) var(--ease-out-quart); }
@keyframes courseOpen { from { opacity: .6; transform: translateY(6px); } to { opacity: 1; transform: none; } }

@media (min-width: 1800px) { .course-grid { grid-template-columns: repeat(4, minmax(0, 1fr)); } }
@media (max-width: 1200px) {
  .course-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .detail-grid { grid-template-columns: minmax(180px, .8fr) minmax(0, 2.4fr); gap: 14px; }
  .tree-card, .table-card { padding: 16px; }
}
@media (max-width: 760px) {
  .kb-heading { gap: 12px; margin-bottom: 20px; }
  .heading-copy { gap: 12px; }
  .heading-icon { width: 40px; height: 40px; font-size: 22px; }
  .course-total { display: none; }
  .subject-bar { gap: 14px; margin-bottom: 22px; }
  .subject-tabs :deep(.el-tabs__item) { padding: 0 16px; font-size: 13px; }
  .detail-grid { grid-template-columns: minmax(0, 1fr); }
  .tree-card { min-height: 0; }
  .detail-head { gap: 14px; }
}
@media (max-width: 480px) {
  .kb-heading { align-items: flex-start; }
  .kb-heading p { font-size: 12px; }
  .subject-caption { display: none; }
  .course-grid { grid-template-columns: minmax(0, 1fr); gap: 12px; }
  .course-card { min-height: 190px; padding: 20px; }
  .sec-head { align-items: flex-start; }
  .sec-head h2, .detail-title h2 { font-size: 18px; }
  .sec-head p { max-width: 12em; line-height: 1.6; font-size: 12px; }
  .sec-head > .el-button { flex-shrink: 0; }
  .tree-card, .table-card { padding: 14px; }
}
</style>
