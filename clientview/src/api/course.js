import request from '../utils/request'

export const courseApi = {
  // 课程
  listCourses: () => request.get('/courses'),
  addCourse: (data) => request.post('/courses', data),
  updateCourse: (data) => request.put('/courses', data),
  deleteCourse: (id) => request.delete(`/courses/${id}`),

  // 学科(分类顶层)
  listSubjects: () => request.get('/subjects'),

  // 章节(分类第三层)
  listChapters: (courseId) => request.get(`/chapters/course/${courseId}`),
  addChapter: (data) => request.post('/chapters', data),

  // 知识点(分类叶子)
  listKnowledgePoints: (chapterId) => request.get(`/knowledge-points/chapter/${chapterId}`),
}
