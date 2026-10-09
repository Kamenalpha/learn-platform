/**
 * 动态效果开关(全站唯一判定点)。
 *
 * 默认行为(brief 要求):**跟随系统** —— `prefers-reduced-motion: reduce` 时,
 * 关闭全部粒子与转场。
 *
 * 但本项目有一个已记录的例外事实:需求方自己机器的系统动画是关闭的
 * (见 [[RAG项目-首页动效与点击反馈]]),严格合规会让他**一个特效都看不到**。
 * 所以额外给一个**显式覆盖**:
 *   · 网址加 `?motion=on`  → 强制开启动态效果,并记住(localStorage)
 *   · 网址加 `?motion=off` → 强制关闭,并记住
 *   · 清掉 localStorage 的 motionFx 键 → 回到"跟随系统"
 * 覆盖只在用户**主动写**的情况下生效,不是默认——默认仍然是合规的。
 *
 * 落地方式:开启动态时给 <html> 打 `fx-on`,styles.css 的 reduced-motion 规则写成
 * `html:not(.fx-on)`,于是 CSS 动画与 JS 粒子/转场由同一个开关控制,不会两套判断。
 */
const KEY = 'motionFx'

export const systemReduce = typeof window !== 'undefined' &&
  typeof window.matchMedia === 'function' &&
  window.matchMedia('(prefers-reduced-motion: reduce)').matches

function readPref() {
  if (typeof window === 'undefined') return null
  try {
    // 网址参数优先,且写回本地(便于刷新后保持)
    const q = new URLSearchParams(window.location.search).get('motion')
    if (q === 'on' || q === 'off') {
      window.localStorage.setItem(KEY, q)
      return q
    }
    return window.localStorage.getItem(KEY)
  } catch (e) {
    return null
  }
}

/** 动态效果是否开启:默认跟随系统,可被显式覆盖。 */
export function motionEnabled() {
  const pref = readPref()
  if (pref) return pref === 'on'
  return !systemReduce
}

/** 把开关写到 <html class="fx-on">:CSS 与 JS 共用这一个判定。 */
export function applyMotionFlag() {
  if (typeof document === 'undefined') return
  document.documentElement.classList.toggle('fx-on', motionEnabled())
}