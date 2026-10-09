<template>
  <!-- 水体场景:首页(深海)与公开页(浅海)共用同一套层次语言,
       只是色调与强度不同——避免各页各铺一层背景,那正是"看起来不像同一个产品"的根源 -->
  <div class="sea-scene" :class="'is-' + tone" aria-hidden="true">
    <div class="sea-depth"></div>
    <div class="sea-caustics"></div>
    <div class="sea-rays"></div>
    <div class="sea-snow"></div>
    <span v-for="b in bubbles" :key="b.id" class="sea-bubble" :style="b.style"></span>
  </div>
</template>

<script setup>
import { computed } from 'vue'

/**
 * 水体场景。四层叠加:水面透光+体渐变+暗角 → 焦散光斑 → 斜向光柱 → 悬浮微粒/气泡。
 *
 * tone:
 *   'deep'    深海(首页)     — 深青绿、强纵深、气泡与微粒明显
 *   'shallow' 浅海(公开页)   — 海雾白底、弱纵深、气泡与微粒极轻
 *
 * 气泡用确定性参数生成(不用 Math.random),保证渲染与热更新下位置稳定;
 * 时长/延迟走 --motion-* 自定义属性,以便 styles.css 的 reduced-motion 豁免段还原。
 */
const props = defineProps({
  tone: { type: String, default: 'shallow' }
})

const count = computed(() => (props.tone === 'deep' ? 14 : 7))

const bubbles = computed(() =>
  Array.from({ length: count.value }, (_, i) => {
    const size = props.tone === 'deep'
      ? (i % 3 === 0 ? 22 + (i % 5) : i % 3 === 1 ? 11 + (i % 4) : 5 + (i % 3))
      : 4 + (i % 3) * 3
    const step = props.tone === 'deep' ? 6.9 : 13.5
    return {
      id: i,
      style: {
        left: `${3 + i * step}%`,
        width: `${size}px`,
        height: `${size}px`,
        '--motion-delay': `${(i % 7) * 1.9}s`,
        '--motion-dur': `${13 + (i % 5) * 2.6}s`
      }
    }
  })
)
</script>

<style scoped>
.sea-scene {
  position: fixed;
  inset: 0;
  z-index: 0;
  pointer-events: none;
  overflow: hidden;
  /* 隔离混合上下文:焦散层的 mix-blend-mode 只与场景内的水体混合,不窜到页面之外 */
  isolation: isolate;
}

/* ① 水体纵深:三层背景,第一层在最上 */
.sea-depth {
  position: absolute;
  inset: 0;
}

.sea-caustics,
.sea-rays,
.sea-snow::before,
.sea-snow::after,
.sea-bubble {
  will-change: transform, opacity;
}

/* ② 焦散光斑:SVG feTurbulence 的有机噪声斑块(几何条纹会变成织物纹理),
   feColorMatrix 只留较亮部分形成稀疏亮斑,再按水深 mask 衰减 */
.sea-caustics {
  --motion-dur: 34s;
  position: absolute;
  inset: -10%;
  mix-blend-mode: screen;
  background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='620' height='620'%3E%3Cfilter id='c'%3E%3CfeTurbulence type='fractalNoise' baseFrequency='.009' numOctaves='4' seed='11'/%3E%3CfeColorMatrix type='matrix' values='0 0 0 0 .42 0 0 0 0 .62 0 0 0 0 .66 0 0 0 .9 -.62'/%3E%3C/filter%3E%3Crect width='620' height='620' filter='url(%23c)'/%3E%3C/svg%3E");
  background-size: 620px 620px;
  mask-image: linear-gradient(180deg,
    rgba(0, 0, 0, .95) 0%, rgba(0, 0, 0, .45) 42%, rgba(0, 0, 0, 0) 72%);
  -webkit-mask-image: linear-gradient(180deg,
    rgba(0, 0, 0, .95) 0%, rgba(0, 0, 0, .45) 42%, rgba(0, 0, 0, 0) 72%);
  animation: causticsDrift var(--motion-dur) cubic-bezier(.45, .05, .55, .95) infinite alternate;
}
@keyframes causticsDrift {
  from { transform: translate3d(-1.4%, -1%, 0) scale(1.02) rotate(-.5deg); }
  to   { transform: translate3d(1.4%, 1.2%, 0) scale(1.07) rotate(.5deg); }
}

/* ③ 斜向光柱:渐变叠出柔边,不用 filter:blur(全屏模糊代价高) */
.sea-rays {
  --motion-dur: 21s;
  position: absolute;
  inset: -25% -15% auto -15%;
  height: 150%;
  animation: raysSway var(--motion-dur) cubic-bezier(.45, .05, .55, .95) infinite alternate;
}
@keyframes raysSway {
  from { transform: translateX(-1.8%) scaleY(1); opacity: .7; }
  to   { transform: translateX(1.8%) scaleY(1.08); opacity: 1; }
}

/* ④ 悬浮微粒:box-shadow 一次生成多点,避免几十个 DOM 节点;近层大而快、远层小而慢 */
.sea-snow::before,
.sea-snow::after {
  content: '';
  position: absolute;
  top: 0;
  left: 0;
  border-radius: 50%;
  background: transparent;
}
.sea-snow::before {
  --motion-dur: 52s;
  width: 2px;
  height: 2px;
  animation: snowDrift var(--motion-dur) cubic-bezier(.45, .05, .55, .95) infinite;
}
.sea-snow::after {
  --motion-dur: 78s;
  width: 3px;
  height: 3px;
  animation: snowDrift var(--motion-dur) cubic-bezier(.45, .05, .55, .95) infinite;
}
@keyframes snowDrift {
  0%   { transform: translate3d(0, -6vh, 0); opacity: 0; }
  8%   { opacity: 1; }
  92%  { opacity: 1; }
  100% { transform: translate3d(-3vw, 106vh, 0); opacity: 0; }
}

/* ⑤ 上浮气泡:边缘亮、中心透、顶部一点高光,才像气泡而不是圆点 */
.sea-bubble {
  --motion-dur: 15s;
  --motion-delay: 0s;
  position: absolute;
  bottom: -10vh;
  border-radius: 50%;
  animation: bubbleDrift var(--motion-dur) cubic-bezier(.45, .05, .55, .95)
             var(--motion-delay) infinite;
}
@keyframes bubbleDrift {
  0%   { transform: translateY(0) translateX(0) scale(.72); opacity: 0; }
  10%  { opacity: .85; }
  50%  { transform: translateY(-54vh) translateX(16px) scale(1); opacity: .72; }
  88%  { opacity: .34; }
  100% { transform: translateY(-112vh) translateX(-12px) scale(1.06); opacity: 0; }
}

/* ============ 深海(首页) ============ */
.is-deep .sea-depth {
  background:
    radial-gradient(118% 86% at 50% 40%,
      rgba(2, 14, 19, 0) 40%, rgba(2, 14, 19, .44) 100%),
    radial-gradient(126% 60% at 50% -10%,
      rgba(127, 227, 232, .32) 0%, rgba(127, 227, 232, .08) 42%, rgba(127, 227, 232, 0) 66%),
    linear-gradient(180deg, var(--deep-top) 0%, var(--deep-mid) 46%, var(--deep-bottom) 100%);
}
.is-deep .sea-caustics { opacity: .55; }
.is-deep .sea-rays {
  background: linear-gradient(99deg,
    transparent 12%, rgba(150, 236, 240, .17) 17%, rgba(150, 236, 240, .05) 22%, transparent 27%,
    transparent 38%, rgba(150, 236, 240, .12) 44%, rgba(150, 236, 240, .03) 50%, transparent 55%,
    transparent 64%, rgba(150, 236, 240, .09) 70%, transparent 76%,
    transparent 86%, rgba(150, 236, 240, .07) 91%, transparent 95%);
}
.is-deep .sea-snow::before {
  box-shadow:
    12vw 18vh 0 0 rgba(220, 244, 248, .50), 28vw 62vh 0 0 rgba(220, 244, 248, .34),
    41vw 34vh 0 0 rgba(220, 244, 248, .44), 55vw 78vh 0 0 rgba(220, 244, 248, .30),
    63vw 22vh 0 0 rgba(220, 244, 248, .42), 74vw 56vh 0 0 rgba(220, 244, 248, .33),
    86vw 88vh 0 0 rgba(220, 244, 248, .40), 93vw 41vh 0 0 rgba(220, 244, 248, .28),
    19vw 91vh 0 0 rgba(220, 244, 248, .36), 47vw 12vh 0 0 rgba(220, 244, 248, .32);
}
.is-deep .sea-snow::after {
  box-shadow:
    7vw 47vh 0 0 rgba(220, 244, 248, .30), 24vw 14vh 0 0 rgba(220, 244, 248, .26),
    36vw 72vh 0 0 rgba(220, 244, 248, .34), 52vw 26vh 0 0 rgba(220, 244, 248, .22),
    68vw 64vh 0 0 rgba(220, 244, 248, .30), 81vw 33vh 0 0 rgba(220, 244, 248, .24),
    90vw 81vh 0 0 rgba(220, 244, 248, .28);
}
.is-deep .sea-bubble {
  background:
    radial-gradient(circle at 32% 26%,
      rgba(255, 255, 255, .95) 0 11%, rgba(255, 255, 255, 0) 33%),
    radial-gradient(circle at 50% 50%,
      rgba(190, 240, 246, .05) 44%, rgba(190, 240, 246, .30) 80%, rgba(190, 240, 246, .58) 100%);
  box-shadow: inset 0 0 6px rgba(255, 255, 255, .26);
}

/* ============ 浅海(知识资讯 / 公开资源) ============ */
/* 与深海同一套层次,只是色调落到海雾白、强度大幅收轻——
   公开页要长时间阅读,不能让氛围压过内容。 */
.is-shallow .sea-depth {
  background:
    radial-gradient(150% 90% at 50% -6%,
      rgba(255, 255, 255, .95) 0%, rgba(206, 232, 237, .70) 36%, rgba(232, 242, 245, 0) 66%),
    linear-gradient(180deg,
      #e9f3f5 0%, #dfeef1 46%, #d3e6ea 100%);
}
.is-shallow .sea-caustics { opacity: .24; }
.is-shallow .sea-rays {
  background: linear-gradient(99deg,
    transparent 14%, rgba(120, 190, 200, .10) 20%, transparent 28%,
    transparent 46%, rgba(120, 190, 200, .07) 52%, transparent 60%,
    transparent 76%, rgba(120, 190, 200, .05) 82%, transparent 90%);
}
.is-shallow .sea-snow::before {
  box-shadow:
    9vw 22vh 0 0 rgba(90, 150, 160, .22), 31vw 66vh 0 0 rgba(90, 150, 160, .16),
    44vw 30vh 0 0 rgba(90, 150, 160, .20), 58vw 82vh 0 0 rgba(90, 150, 160, .14),
    70vw 46vh 0 0 rgba(90, 150, 160, .18), 88vw 74vh 0 0 rgba(90, 150, 160, .13);
}
.is-shallow .sea-snow::after {
  box-shadow:
    17vw 52vh 0 0 rgba(90, 150, 160, .12), 39vw 18vh 0 0 rgba(90, 150, 160, .12),
    61vw 62vh 0 0 rgba(90, 150, 160, .11), 82vw 36vh 0 0 rgba(90, 150, 160, .11);
}
.is-shallow .sea-bubble {
  background: radial-gradient(circle at 34% 30%,
    rgba(255, 255, 255, .95), rgba(173, 203, 198, .30) 68%, rgba(173, 203, 198, .12));
  box-shadow: inset 0 0 0 1px rgba(255, 255, 255, .6);
}
</style>