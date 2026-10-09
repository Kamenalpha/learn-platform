import { createRouter, createWebHistory } from 'vue-router'
import { ElMessage } from 'element-plus'
import { applyWaterTier } from '../utils/water'

// meta.water 标注该路由处在哪一层水里(定义见 utils/water.js):
//   海面 surface = 公开页与登录页(还没下潜的人看的地方) · 海底 seabed = 工作台 · 深海 abyss = 首页
// 子路由不必重复标:router 会把 matched 链上的 meta 合并,工作台在父级标一次即可。
const routes = [
  { path: '/', name: 'Home', component: () => import('../views/Home.vue'), meta: { water: 'abyss' } },
  { path: '/explore', name: 'Explore', component: () => import('../views/Explore.vue'), meta: { water: 'surface' } },
  { path: '/news', name: 'News', component: () => import('../views/News.vue'), meta: { water: 'surface' } },
  { path: '/login', name: 'Login', component: () => import('../views/Login.vue'), meta: { water: 'surface' } },
  {
    path: '/',
    component: () => import('../layout/MainLayout.vue'),
    meta: { water: 'seabed' },
    children: [
      { path: 'kb', name: 'Kb', component: () => import('../views/KnowledgeBase.vue'), meta: { title: '我的知识库' } },
      { path: 'assistant', name: 'Assistant', component: () => import('../views/Assistant.vue'), meta: { title: 'AI 助手' } },
      { path: 'plan', name: 'Plan', component: () => import('../views/StudyPlan.vue'), meta: { title: '学习计划' } },
      { path: 'community', name: 'Community', component: () => import('../views/Community.vue'), meta: { title: '社区' } },
      { path: 'analytics', name: 'Analytics', component: () => import('../views/Analytics.vue'), meta: { title: '学习画像' } },
      { path: 'exam', name: 'Exam', component: () => import('../views/Exam.vue'), meta: { title: '出题模拟' } },
      { path: 'review', name: 'ReviewCenter', component: () => import('../views/ReviewCenter.vue'), meta: { title: '复习中心' } },
      { path: 'project', name: 'Project', component: () => import('../views/Project.vue'), meta: { title: '项目辅导' } },
      { path: 'chat', name: 'Chat', component: () => import('../views/Chat.vue'), meta: { title: '智能问答' } },
      { path: 'graph', name: 'Graph', component: () => import('../views/KnowledgeGraph.vue'), meta: { title: '知识图谱' } },
      { path: 'history', name: 'History', component: () => import('../views/History.vue'), meta: { title: '学习历史' } },
      { path: 'admin/stats', name: 'AdminStats', component: () => import('../views/admin/Stats.vue'), meta: { title: '数据看板', admin: true } },
      { path: 'admin/review', name: 'AdminReview', component: () => import('../views/admin/Review.vue'), meta: { title: '内容审核', admin: true } },
      { path: 'admin/kb', name: 'AdminKb', component: () => import('../views/admin/KbManage.vue'), meta: { title: '知识库管理', admin: true } },
      { path: 'admin/kb-debug', name: 'AdminKbDebug', component: () => import('../views/admin/RagDebug.vue'), meta: { title: '检索测试', admin: true } },
      { path: 'admin/users', name: 'AdminUsers', component: () => import('../views/admin/Users.vue'), meta: { title: '用户管理', admin: true } }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/' }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  // 顶栏的「平台模块 / 学习路径」是"回首页并定位到该章节"的锚点(全站同一套导航,
  // 不再分页),没有 scrollBehavior 时 SPA 跳转不会滚到锚点,那两项就等于死的;
  // 顺带把普通跳转后的滚动位置复位到顶部(原先不会复位,是另一个小毛病)。
  scrollBehavior(to, from, savedPosition) {
    if (savedPosition) return savedPosition
    if (to.hash) return { el: to.hash, behavior: 'smooth' }
    return { top: 0 }
  }
})

// 游客(未登录)也可访问的页面:浏览公开内容即可学习,个性化功能需登录
const GUEST_PATHS = new Set(['/', '/explore', '/news', '/login'])

router.beforeEach((to) => {
  const token = localStorage.getItem('token')
  if (!GUEST_PATHS.has(to.path) && !token) {
    return '/login'
  }
  if (to.path === '/login' && token) {
    return '/kb'
  }
  if (to.meta.admin) {
    let userInfo = null
    try {
      userInfo = JSON.parse(localStorage.getItem('userInfo') || 'null')
    } catch (e) {
      userInfo = null
    }
    if (userInfo?.role !== 1) {
      ElMessage.error('该页面仅管理员可访问')
      return '/kb'
    }
  }
  return true
})

// 水层切换同步写在导航落定时:styles.css 的水色 token / 滚动条 / 选区都挂在
// <html data-water> 上。放进组件的 onMounted 会先用上一层的底色画一帧再跳回来(闪一下),
// 所以这里必须是路由级的副作用。首次导航也会走到,不必额外初始化。
router.afterEach((to) => {
  applyWaterTier(to)
})

export default router
