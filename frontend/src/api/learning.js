import request from '../utils/request'

export const learningApi = {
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

  // 学习画像
  analyticsOverview: () => request.get('/analytics/overview'),
  analyticsDiagnoses: () => request.get('/analytics/diagnoses'),

  // 复习中心(错题的间隔重复复习;与"内容审核"无关)
  reviewDue: () => request.get('/review/due'),
  reviewReveal: (mistakeId) => request.get(`/review/${mistakeId}/reveal`),
  // correct 走查询参数:true 想起来 / false 没想起来
  reviewFeedback: (mistakeId, correct) =>
    request.post(`/review/${mistakeId}/feedback`, null, { params: { correct } }),
}
