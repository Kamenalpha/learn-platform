/**
 * 首页入场动画的"首次"判定。
 *
 * 语义:仅当**通过网址直达首页**时播放一次。
 *   · 站内路由切换(点导航回首页)不算首次;
 *   · 整页刷新算(用户确实是通过网址再次进入)。
 *
 * 机制:
 *   · entryPath 在模块求值(即文档加载)时捕获。此刻 SPA 尚未导航,拿到的是真实入口地址,
 *     因此 main.js 必须在任何路由跳转之前完成对本模块的求值(见 main.js 顶部 import)。
 *   · played 是文档级标志:ES 模块每个文档只求值一次,站内切页后返回首页仍是同一份模块状态,
 *     所以不会重播;而整页刷新会重新求值 → 刷新即重播。
 *     这比 sessionStorage 更准确:后者会让"刷新"也被判成非首次。
 */

/** 视为首页的入口路径(去掉尾部斜杠后的形式)。 */
const HOME_PATHS = new Set(['', '/', '/home']);

const entryPath = typeof window === 'undefined'
  ? ''
  : window.location.pathname.replace(/\/+$/, '');

const enteredFromHome = HOME_PATHS.has(entryPath);

let played = false;

/**
 * 是否播放首页入场动画。同一次文档加载内最多返回一次 true。
 *
 * 只判断"是不是通过网址直达首页"。**"要不要动"由 CSS 负责**:
 * styles.css 的全局 `@media (prefers-reduced-motion: reduce)` 已把所有动画压成 0.01ms、
 * 并把延迟清零,减少动态效果的用户看到的就是静态终态。
 * 刻意不在 JS 里再判一次 matchMedia——同一件事两层决策会与项目既有机制不一致,
 * 且会让功能在无头/内嵌浏览器(默认上报 reduce)里完全不可验证。
 * @returns {boolean}
 */
export function claimHomeIntro() {
  if (played) {
    return false;
  }
  played = true;
  return enteredFromHome;
}
