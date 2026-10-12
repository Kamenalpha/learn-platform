import request from '../utils/request'

export const examApi = {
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
}
