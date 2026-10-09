/**
 * 水深模型:整个项目是一根水柱,页面按所处的深度分三层。
 *
 *   surface 海面(rank 0) — 亮、通透、有日光与浪面。给「还没下潜」的人看:
 *                          公开资源 / 知识资讯 / 登录页。长时间阅读,氛围不能压过内容。
 *   seabed  海底(rank 1) — 有光但仍在水下:光柱自上而下打在工作面上,四周水体转深。
 *                          登录后的**工作台**(知识库/助手/计划/考试/社区/画像/后台)。
 *                          这是"你的基地",占了绝大多数路由。
 *   abyss   深海(rank 2) — 无光的深渊,只靠自身发光。只给**首页**这一处沉浸式品牌场景。
 *                          (大陆架海床之上仍有滤光,真正的无光层在更深处的"深海",
 *                           所以海底排在深海之上,物理上说得通。)
 *
 * 这里是三档水层的**唯一事实来源**:过场动画的配色、styles.css 的 token 覆盖、
 * 路由到水深的映射都从这份表派生。上一版把水面配色抄在 WaterTransition 里、
 * styles.css 里另写一遍,两处各改一次就失同步——不再那样做。
 */

export const WATER = {
  surface: { rank: 0, label: '海面', top: '#f5fbfc', mid: '#e2f0f4', bottom: '#cbe3ea' },
  seabed: { rank: 1, label: '海底', top: '#2f7d8f', mid: '#12495c', bottom: '#082b37' },
  abyss: { rank: 2, label: '深海', top: '#14596a', mid: '#0d3a4b', bottom: '#06222c' }
}

/** 未标注水深的路由按「工作台」处理:工作台占绝大多数,兜底选它最不容易出错。 */
export const DEFAULT_TIER = 'seabed'

// 路由里的水深首选写在 meta.water(见 router/index.js);
// 这张表只是兜底——meta 被人漏写时,至少还能按路径判对,不至于整页用错水层。
const PATH_TIER = { '/': 'abyss', '/explore': 'surface', '/news': 'surface', '/login': 'surface' }

export function tierOfPath(path) {
  const p = String(path ?? '/')
  if (PATH_TIER[p]) return PATH_TIER[p]
  return DEFAULT_TIER
}

export function tierOfRoute(route) {
  const tier = route?.meta?.water
  if (tier && WATER[tier]) return tier
  return tierOfPath(route?.path)
}

/** 水深差的绝对值:0 表示不需要播过场。 */
export function rankOf(tier) {
  return WATER[tier]?.rank ?? WATER[DEFAULT_TIER].rank
}

/**
 * 把当前水层写到 <html data-water> 上:styles.css 里的水色 token 与"浏览器表面"
 * (滚动条/选区/焦点环)按这个属性整组切换。
 *
 * 必须**在导航落定时同步执行**,不能在组件的 onMounted 里做:那样会先用上一个
 * 水层的底色画一帧再跳回来,页面闪一下。所以挂在 router.afterEach 上。
 */
export function applyWaterTier(route) {
  const tier = tierOfRoute(route)
  if (typeof document === 'undefined') return tier
  document.documentElement.dataset.water = tier
  return tier
}