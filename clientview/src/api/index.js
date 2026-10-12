import { systemApi } from './system.js'
import { courseApi } from './course.js'
import { knowledgeApi } from './knowledge.js'
import { learningApi } from './learning.js'
import { projectApi } from './project.js'
import { examApi } from './exam.js'
import { communityApi } from './community.js'
import { chatApi } from './chat.js'
import { newsApi } from './news.js'
import { adminApi } from './admin.js'

// 页面共用入口；接口实现按后端业务领域归属。
export const api = {
  ...systemApi,
  ...courseApi,
  ...knowledgeApi,
  ...learningApi,
  ...projectApi,
  ...examApi,
  ...communityApi,
  ...chatApi,
  ...newsApi,
  ...adminApi
}
