import request from '../utils/request'

export const projectApi = {
  // 项目辅导
  listProjects: () => request.get('/projects'),
  projectDetail: (id) => request.get(`/projects/${id}`),
  createProject: (data) => request.post('/projects', data, { timeout: 300000 }),
  deleteProject: (id) => request.delete(`/projects/${id}`),
}
