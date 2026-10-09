/**
 * 全站点击反馈:水波涟漪 + 按压脉冲。
 *
 * 为什么用事件委托:挂在 document 上,后续动态渲染出来的按钮无需重新绑定,
 * 也不会因为组件各自实现而出现"有的按钮有点击效果、有的没有"。
 *
 * 为什么按压反馈用 animation 而不是 transition:
 *   Element Plus 的 .el-menu-item 等组件的 transition 只声明了
 *   border-color/background-color/color,不含 transform。若靠 transition 做缩放会**瞬间跳变**
 *   (违反"状态变化必须插值"的动效要求),而重新声明它们的 transition 又等于把 EP 的过渡列表
 *   抄一份进来、随 EP 升级失效。用 animation 则不依赖宿主已有的 transition,且只动 transform。
 */

/** 参与点击反馈的宿主元素。 */
const HOST_SELECTOR = [
  '.el-button',
  '.el-menu-item',
  '.el-dropdown-menu__item',
  '.el-carousel__arrow',
  '.el-carousel__indicator',
  '.source-card',
  'a[href]',
  '[data-ripple]'
].join(',');

/** 涟漪动画时长(ms),与 styles.css 的 .ui-ripple 保持一致。 */
const RIPPLE_MS = 620;
/** 按压脉冲时长(ms),与 styles.css 的 .ui-ripple-host.is-pressing 保持一致。 */
const PRESS_MS = 260;

/**
 * 安装点击反馈。幂等,重复调用无副作用。
 *
 * "要不要动"同样交给 CSS:styles.css 在 prefers-reduced-motion 下把 .ui-ripple 设为
 * display:none 并清零所有动画时长,所以这里不重复判断 matchMedia。
 */
export function installRipple() {
  if (typeof window === 'undefined' || typeof document === 'undefined') {
    return;
  }
  document.addEventListener('pointerdown', onPointerDown, true);
}

function onPointerDown(event) {
  // 仅主键与触摸;右键/中键不产生反馈
  if (event.button !== 0) {
    return;
  }
  const host = event.target && event.target.closest ? event.target.closest(HOST_SELECTOR) : null;
  if (!host || isDisabled(host)) {
    return;
  }
  // 行内元素既不能正确承载绝对定位的涟漪,transform 缩放也不生效——
  // 与其出现"点得到但看不到效果"的半残状态,不如整体跳过。
  // (flex/grid 容器里的 <a> 会被块化,因此导航链接正常参与。)
  if (window.getComputedStyle(host).display === 'inline') {
    return;
  }
  const rect = host.getBoundingClientRect();
  if (!rect.width || !rect.height) {
    return;
  }

  // 涟漪需要被裁切到宿主形状内。只给 static 定位补 relative,
  // 避免覆盖 .el-carousel__arrow 这类本就 absolute 的元素的定位上下文。
  if (window.getComputedStyle(host).position === 'static') {
    host.style.position = 'relative';
  }
  host.classList.add('ui-ripple-host');

  const wave = document.createElement('span');
  wave.className = 'ui-ripple';
  // 直径取长边 2.2 倍:保证从任意点击位置扩散都能覆盖整个宿主
  const size = Math.max(rect.width, rect.height) * 2.2;
  wave.style.width = `${size}px`;
  wave.style.height = `${size}px`;
  wave.style.left = `${event.clientX - rect.left - size / 2}px`;
  wave.style.top = `${event.clientY - rect.top - size / 2}px`;
  host.appendChild(wave);
  wave.addEventListener('animationend', () => wave.remove(), { once: true });
  // 兜底:动画被外部样式禁用时 animationend 不触发,避免残留节点
  window.setTimeout(() => wave.remove(), RIPPLE_MS + 200);

  press(host);
}

/** 按压脉冲:动画结束后自动摘除类,避免 transform 长期占用合成层。 */
function press(host) {
  if (host.classList.contains('is-pressing')) {
    return;
  }
  host.classList.add('is-pressing');
  const done = () => host.classList.remove('is-pressing');
  host.addEventListener('animationend', done, { once: true });
  window.setTimeout(done, PRESS_MS + 200);
}

function isDisabled(host) {
  return host.disabled === true
    || host.classList.contains('is-disabled')
    || host.getAttribute('aria-disabled') === 'true';
}
