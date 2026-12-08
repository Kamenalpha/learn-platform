import request from '../utils/request'

export const knowledgeApi = {
  // 公开内容(游客可访问,无需登录);资料不做公开流转,只有课程元信息
  publicCourses: () => request.get('/public/courses'),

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
  // 带鉴权头拉取源文件(blob),用于预览/下载
  fetchDocFile: (id) => request.get(`/docs/${id}/file`, { responseType: 'blob' }),
  // 源文件直链:token 走查询参数(AuthInterceptor 支持 ?token=),供浏览器新窗口直接打开;
  // PDF 可在链接后追加 #page=N 锚点,由浏览器自带阅读器跳页
  docFileUrl: (id, token) => '/api/docs/' + id + '/file?token=' + encodeURIComponent(token || ''),

  // AI 助手
  listAssistants: () => request.get('/assistants'),
  addAssistant: (data) => request.post('/assistants', data),
  updateAssistant: (data) => request.put('/assistants', data),

  // 学习辅助
  graph: (courseId, refresh) =>
    request.get('/assist/graph', { params: { courseId, refresh }, timeout: 300000 }),
}
