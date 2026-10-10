import request from '../utils/request'

export const courseApi = {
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
}
