import request from '../utils/request'

export const adminApi = {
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
