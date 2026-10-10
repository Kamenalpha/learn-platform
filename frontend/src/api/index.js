import request, { expireSession } from '../utils/request'
import { useUserStore } from '../store/user'

/** 后端接口统一封装 */
export const api = {
  // 认证
  login: (data) => request.post('/auth/login', data),
  register: (data) => request.post('/auth/register', data),
  me: () => request.get('/auth/me'),

  // 公开内容(游客可访问,无需登录)
  publicCourses: () => request.get('/public/courses'),
  publicCourseDocs: (courseId) => request.get(`/public/courses/${courseId}/docs`),
  publicDocPreview: (resourceId) => request.get(`/public/docs/${resourceId}/preview`),

  // 知识资讯(列表游客可访问;手动抓取仅管理员)
  newsList: (params) => request.get('/news/list', { params }),
  newsDetail: (id) => request.get(`/news/detail/${id}`),
  newsFetch: () => request.post('/admin/news/fetch'),

  // 课程
  listCourses: () => request.get('/courses'),
  addCourse: (data) => request.post('/courses', data),
  updateCourse: (data) => request.put('/courses', data),
  deleteCourse: (id) => request.delete(`/courses/${id}`),

  // 学科(分类顶层)
  listSubjects: () => request.get('/subjects'),
  addSubject: (data) => request.post('/subjects', data),
  updateSubject: (data) => request.put('/subjects', data),
  deleteSubject: (id) => request.delete(`/subjects/${id}`),

  // 章节(分类第三层)
  listChapters: (courseId) => request.get(`/chapters/course/${courseId}`),
  addChapter: (data) => request.post('/chapters', data),
  updateChapter: (data) => request.put('/chapters', data),
  deleteChapter: (id) => request.delete(`/chapters/${id}`),

  // 知识点(分类叶子)
  listKnowledgePoints: (chapterId) => request.get(`/knowledge-points/chapter/${chapterId}`),
  addKnowledgePoint: (data) => request.post('/knowledge-points', data),
  updateKnowledgePoint: (data) => request.put('/knowledge-points', data),
  deleteKnowledgePoint: (id) => request.delete(`/knowledge-points/${id}`),

  // 文档
  uploadDoc: (formData, onProgress) =>
    request.post('/docs/upload', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
      onUploadProgress: onProgress
    }),
  listDocs: (courseId) => request.get('/docs', { params: { courseId } }),
  docDetail: (id) => request.get(`/docs/${id}`),
  reparseDoc: (id) => request.post(`/docs/${id}/reparse`),
  deleteDoc: (id) => request.delete(`/docs/${id}`),
  setDocVisibility: (id, visibility) => request.put(`/docs/${id}/visibility`, null, { params: { visibility } }),
  // 带鉴权头拉取源文件(blob),用于预览/下载
  fetchDocFile: (id) => request.get(`/docs/${id}/file`, { responseType: 'blob' }),
  // 源文件直链:token 走查询参数(AuthInterceptor 支持 ?token=),供浏览器新窗口直接打开;
  // PDF 可在链接后追加 #page=N 锚点,由浏览器自带阅读器跳页
  docFileUrl: (id, token) => '/api/docs/' + id + '/file?token=' + encodeURIComponent(token || ''),

  // AI 助手
  listAssistants: () => request.get('/assistants'),
  getAssistant: (id) => request.get(`/assistants/${id}`),
  addAssistant: (data) => request.post('/assistants', data),
  updateAssistant: (data) => request.put('/assistants', data),
  deleteAssistant: (id) => request.delete(`/assistants/${id}`),

  // 学习计划
  listPlans: () => request.get('/plans'),
  planDetail: (id) => request.get(`/plans/${id}`),
  addPlan: (data) => request.post('/plans', data),
  updatePlan: (data) => request.put('/plans', data),
  deletePlan: (id) => request.delete(`/plans/${id}`),
  addPlanTask: (planId, data) => request.post(`/plans/${planId}/tasks`, data),
  updatePlanTask: (data) => request.put('/plans/tasks', data),
  togglePlanTask: (taskId) => request.post(`/plans/tasks/${taskId}/toggle`),
  deletePlanTask: (taskId) => request.delete(`/plans/tasks/${taskId}`),

  // 社区
  communityFeed: (params) => request.get('/community/posts', { params }),
  postDetail: (id) => request.get(`/community/posts/${id}`),
  createPost: (data) => request.post('/community/posts', data),
  deletePost: (id) => request.delete(`/community/posts/${id}`),
  addAnswer: (postId, data) => request.post(`/community/posts/${postId}/answers`, data),
  acceptAnswer: (answerId) => request.post(`/community/answers/${answerId}/accept`),
  deleteAnswer: (answerId) => request.delete(`/community/answers/${answerId}`),
  addComment: (postId, data) => request.post(`/community/posts/${postId}/comments`, data),
  toggleLike: (postId) => request.post(`/community/posts/${postId}/like`),

  // 学习画像
  analyticsOverview: () => request.get('/analytics/overview'),
  analyticsDiagnoses: () => request.get('/analytics/diagnoses'),

  // 出题模拟
  examGenerate: (data) => request.post('/exam/generate', data, { timeout: 300000 }),
  examPaper: (id) => request.get(`/exam/paper/${id}`),
  examStart: (id) => request.post(`/exam/paper/${id}/start`),
  examSubmit: (data) => request.post('/exam/submit', data, { timeout: 300000 }),
  examList: () => request.get('/exam/exams'),
  examResult: (id) => request.get(`/exam/exams/${id}`),
  examRetry: (id) => request.post(`/exam/exams/${id}/retry`, null, { timeout: 300000 }),
  mistakes: () => request.get('/exam/mistakes'),
  masterMistake: (id) => request.post(`/exam/mistakes/${id}/master`),
  generateVariants: (id) => request.post(`/exam/mistakes/${id}/variants`, {}, { timeout: 300000 }),

  // 复习中心(错题的间隔重复复习;与"内容审核"无关)
  reviewDue: () => request.get('/review/due'),
  reviewReveal: (mistakeId) => request.get(`/review/${mistakeId}/reveal`),
  // correct 走查询参数:true 想起来 / false 没想起来
  reviewFeedback: (mistakeId, correct) =>
    request.post(`/review/${mistakeId}/feedback`, null, { params: { correct } }),

  // 项目辅导
  listProjects: () => request.get('/projects'),
  projectDetail: (id) => request.get(`/projects/${id}`),
  createProject: (data) => request.post('/projects', data, { timeout: 300000 }),
  deleteProject: (id) => request.delete(`/projects/${id}`),

  // 问答
  ask: (data) => request.post('/chat/ask', data),
  // 流式问答(SSE):onEvent(type, data) 回调 refs/delta/done/error 事件;
  // 返回失败类型，只有明确不支持流接口时允许同步回退；断流不能推断后端是否已落库。
  askStream: (data, onEvent, signal) => {
    const state = { completed: false, fallbackAllowed: false, error: null }
    const fire = (type, payload) => {
      try {
        onEvent && onEvent(type, payload)
      } catch (e) {
        // 回调异常不中断流
      }
    }
    const handleLine = (line) => {
      const t = line.trim()
      if (!t.startsWith('data:')) return
      const payload = t.slice(5).trim()
      if (!payload) return
      try {
        const evt = JSON.parse(payload)
        if (state.completed || state.error) return
        if (evt.type === 'done') {
          const done = typeof evt.data === 'string' ? JSON.parse(evt.data) : evt.data
          if (!done || !Number.isFinite(done.recordId)) return
          state.completed = true
        }
        if (evt.type === 'error' && !state.completed) state.error = { message: String(evt.data || '回答生成失败') }
        fire(evt.type, evt.data)
      } catch (e) {
        // 无法解析的帧忽略
      }
    }
    return (async () => {
      try {
        const resp = await fetch('/api/chat/ask/stream', {
          method: 'POST',
          headers: {
            'Content-Type': 'application/json',
            Authorization: 'Bearer ' + useUserStore().token
          },
          body: JSON.stringify(data), signal
        })
        if (!resp.ok) {
          if (resp.status === 401) expireSession()
          state.fallbackAllowed = [404, 405, 501].includes(resp.status)
          throw Object.assign(new Error('请求失败（HTTP ' + resp.status + '）'), { code: resp.status })
        }
        if (!resp.headers.get('content-type')?.includes('text/event-stream')) {
          const res = await resp.json()
          if (res.code === 401) expireSession()
          throw Object.assign(new Error(res.message || '未收到有效回答流'), { code: res.code })
        }
        if (!resp.body) throw new Error('未收到有效回答流')
        const reader = resp.body.getReader()
        const decoder = new TextDecoder('utf-8')
        let buf = ''
        try {
          for (;;) {
            const { done, value } = await reader.read()
            if (done) break
            buf += decoder.decode(value, { stream: true })
            const lines = buf.split('\n')
            buf = lines.pop() // 末尾半行留到下一轮
            lines.forEach(handleLine)
          }
          buf += decoder.decode()
          if (buf) handleLine(buf)
        } finally { reader.releaseLock() }
        if (!state.completed && !state.error) throw new Error('回答流已中断，请重试')
      } catch (e) {
        if (!state.completed) {
          state.error = { message: e.message || '网络异常', code: e.code, aborted: e.name === 'AbortError' }
          fire('error', state.error)
        }
      }
      return state
    })()
  },
  sessions: () => request.get('/chat/sessions'),
  records: () => request.get('/chat/records'),
  history: (sessionId) => request.get('/chat/history', { params: { sessionId } }),
  favorites: () => request.get('/chat/favorites'),
  toggleFavorite: (recordId) => request.post(`/chat/${recordId}/favorite`),

  // 学习辅助
  graph: (courseId, refresh) =>
    request.get('/assist/graph', { params: { courseId, refresh }, timeout: 300000 }),
  exam: (data) => request.post('/assist/exam', data, { timeout: 300000 }),

  // 管理后台
  kbConfig: () => request.get('/admin/kb/config'),
  saveKbConfig: (data) => request.put('/admin/kb/config', data),
  kbStatus: () => request.get('/admin/kb/status'),
  rebuildKb: (courseId) => request.post(`/admin/kb/rebuild/${courseId}`, {}, { timeout: 600000 }),
  kbDebug: (params) => request.get('/admin/kb/debug', { params }),
  statsOverview: () => request.get('/admin/stats/overview'),
  qaTrend: (days) => request.get('/admin/stats/qa-trend', { params: { days } }),
  docsByCourse: () => request.get('/admin/stats/docs-by-course'),
  qaLogs: (page, size) => request.get('/admin/stats/qa-logs', { params: { page, size } }),
  statsAiUsage: () => request.get('/admin/stats/ai-usage'),
  users: () => request.get('/admin/users'),
  setUserRole: (id, role) => request.put(`/admin/users/${id}/role`, null, { params: { role } }),
  deleteUser: (id) => request.delete(`/admin/users/${id}`),

  // 内容审核(管理员):公开申请的通过/驳回
  auditPending: () => request.get('/admin/audit/pending'),
  auditCourse: (id, action) => request.post(`/admin/audit/course/${id}`, null, { params: { action } }),
  auditResource: (id, action) => request.post(`/admin/audit/resource/${id}`, null, { params: { action } }),
  auditPost: (id, action) => request.post(`/admin/audit/post/${id}`, null, { params: { action } })
}
