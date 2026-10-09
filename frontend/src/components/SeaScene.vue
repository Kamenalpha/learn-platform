<template>
  <!-- 水体场景:三档水深共用同一套层次语言(见 utils/water.js 的水深模型),
       只是色调、光向与标志物不同——避免各页各铺一层背景,那正是"看起来不像同一个产品"的根源。

       每层的签名:
         海面 surface — 仰视水面:浪面波纹带 + 日光光柱 + 悬浮泡沫
         海底 seabed  — 站在海床上:自上而下的光柱 + 海床沙脊 + 沉积颗粒 + 海草剪影
         深海 abyss   — 无光深渊:焦散余晖 + 斜向残光 + 微粒与气泡          -->
  <div class="sea-scene" :class="'is-' + tone" aria-hidden="true">
    <div class="sea-depth"></div>
    <!-- 海面:浪面(从水下仰视水面看到的那几条波纹) -->
    <div v-if="tone === 'surface'" class="sea-crest"></div>
    <!-- 海底:自上而下的光柱(海面的光穿过水柱打在海床上) -->
    <div v-if="tone === 'seabed'" class="sea-shafts"></div>
    <div class="sea-caustics"></div>
    <div v-if="tone !== 'seabed'" class="sea-rays"></div>
    <div class="sea-snow"></div>
    <!-- 海底:海床(沙脊 + 珊瑚余光)、沉积沙纹、海草剪影 -->
    <div v-if="tone === 'seabed'" class="sea-floor"></div>
    <div v-if="tone === 'seabed'" class="sea-sediment"></div>
    <div v-if="tone === 'seabed'" class="sea-flora"></div>
    <span v-for="b in bubbles" :key="b.id" class="sea-bubble" :style="b.style"></span>
  </div>
</template>

<script setup>
import { computed } from 'vue'

/**
 * 水体场景。四到七层叠加,层数按水深增加:水面透光+体渐变+暗角 → 标志层 → 焦散 →
 * 光柱/残光 → 悬浮微粒与气泡。
 *
 * tone(与 styles.css 的 html[data-water] 同名,路由决定,见 utils/water.js):
 *   'surface' 海面(公开页/登录页) — 高调冷白青、波纹清晰、泡沫悬浮
 *   'seabed'  海底(工作台)       — 中深青、垂直光柱、海床与沉积纹理
 *   'abyss'   深海(首页)         — 深墨青、强纵深、微粒与气泡明显
 *
 * 兼容:旧名 'shallow' → 'surface'、'deep' → 'abyss'。改名后旧调用会静默落到默认值,
 * 那正是"改了名字、页面悄悄变样"的一类 bug,所以在这里显式兜住。
 *
 * 气泡用确定性参数生成(不用 Math.random),保证渲染与热更新下位置稳定;
 * 时长/延迟走 --motion-* 自定义属性,以便 styles.css 的 reduced-motion 豁免段还原。
 */
const props = defineProps({
  tone: { type: String, default: 'surface' }
})

const ALIAS = { shallow: 'surface', deep: 'abyss' }
const tone = computed(() => {
  const t = ALIAS[props.tone] || props.tone
  return ['surface', 'seabed', 'abyss'].includes(t) ? t : 'surface'
})

const count = computed(() => ({ abyss: 14, seabed: 9, surface: 7 }[tone.value]))

const bubbles = computed(() =>
  Array.from({ length: count.value }, (_, i) => {
    const size = tone.value === 'abyss'
      ? (i % 3 === 0 ? 22 + (i % 5) : i % 3 === 1 ? 11 + (i % 4) : 5 + (i % 3))
      : tone.value === 'seabed'
        ? 5 + (i % 4) * 3
        : 4 + (i % 3) * 3
    const step = tone.value === 'abyss' ? 6.9 : tone.value === 'seabed' ? 10.5 : 13.5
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

.sea-crest,
.sea-shafts,
.sea-caustics,
.sea-rays,
.sea-snow::before,
.sea-snow::after,
.sea-sediment,
.sea-flora,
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

/* ③ 浪面:仰视水面看到的那几条波纹带。用横向重复的柔边渐变而不是 SVG 折线——
   折线在小尺寸下会露出生硬的节点,而水面波纹本来就该是糊的。
   越靠上越亮越密(离水面越近),往下散开。 */
.sea-crest {
  --motion-dur: 38s;
  position: absolute;
  inset: 0 0 auto 0;
  height: 46%;
  overflow: hidden;
}
.sea-crest::before,
.sea-crest::after {
  content: '';
  position: absolute;
  left: -12%;
  right: -12%;
  background-repeat: repeat-x;
  animation: crestDrift var(--motion-dur) cubic-bezier(.45, .05, .55, .95) infinite alternate;
}
.sea-crest::before {
  top: -22%;
  height: 62%;
  background-image: radial-gradient(58% 84% at 50% 118%,
    rgba(255, 255, 255, .95) 0%, rgba(255, 255, 255, .34) 58%, rgba(255, 255, 255, 0) 78%);
  background-size: 320px 100%;
  opacity: .8;
}
.sea-crest::after {
  top: 14%;
  height: 54%;
  background-image: radial-gradient(48% 76% at 50% 122%,
    rgba(255, 255, 255, .68) 0%, rgba(255, 255, 255, .2) 60%, rgba(255, 255, 255, 0) 80%);
  background-size: 470px 100%;
  opacity: .6;
  animation-duration: calc(var(--motion-dur) * .74);
  animation-direction: alternate-reverse;
}
@keyframes crestDrift {
  from { transform: translate3d(-3%, 0, 0); }
  to   { transform: translate3d(3%, 0, 0); }
}

/* ④ 光柱(海底):海面的阳光穿过水柱打下来。近垂直(93°)而不是斜的——
   斜光读作"远处有缝",垂直光才读作"我正站在光的下面"。 */
.sea-shafts {
  --motion-dur: 27s;
  position: absolute;
  inset: -12% -18% auto -18%;
  height: 132%;
  mask-image: linear-gradient(180deg,
    rgba(0, 0, 0, 1) 0%, rgba(0, 0, 0, .62) 46%, rgba(0, 0, 0, .16) 76%, rgba(0, 0, 0, 0) 92%);
  -webkit-mask-image: linear-gradient(180deg,
    rgba(0, 0, 0, 1) 0%, rgba(0, 0, 0, .62) 46%, rgba(0, 0, 0, .16) 76%, rgba(0, 0, 0, 0) 92%);
  animation: shaftsSway var(--motion-dur) cubic-bezier(.45, .05, .55, .95) infinite alternate;
}
@keyframes shaftsSway {
  from { transform: translateX(-1.2%) scaleY(1); opacity: .78; }
  to   { transform: translateX(1.2%) scaleY(1.06); opacity: 1; }
}

/* ⑤ 斜向残光(海面/深海):渐变叠出柔边,不用 filter:blur(全屏模糊代价高) */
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

/* ⑥ 悬浮微粒:box-shadow 一次生成多点,避免几十个 DOM 节点;近层大而快、远层小而慢 */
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

/* ⑦ 海床(海底):一条起伏的沙脊 + 落在地面上的珊瑚余光。
   沙脊用 SVG path 做 mask(有机起伏),不用几何条纹——规律性本身就是廉价感的来源。
   珊瑚余光只放在左右下角、极低透明度:它是"海底"与"深海"唯一的暖色差别,
   面积一大就会变成暖色污染。 */
.sea-floor {
  position: absolute;
  inset: auto -6% -4% -6%;
  height: 38vh;
  background:
    radial-gradient(42% 62% at 6% 104%, rgba(210, 132, 106, .18), rgba(210, 132, 106, 0) 70%),
    radial-gradient(38% 58% at 96% 106%, rgba(198, 124, 128, .15), rgba(198, 124, 128, 0) 70%),
    linear-gradient(180deg, rgba(6, 30, 40, 0) 0%, rgba(5, 26, 35, .62) 62%, rgba(4, 21, 29, .82) 100%);
  mask-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 1200 320' preserveAspectRatio='none'%3E%3Cpath d='M0 104 C 138 44 268 148 424 100 C 578 52 714 156 872 106 C 1004 64 1112 128 1200 88 L1200 320 L0 320 Z' fill='%23fff'/%3E%3C/svg%3E");
  -webkit-mask-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 1200 320' preserveAspectRatio='none'%3E%3Cpath d='M0 104 C 138 44 268 148 424 100 C 578 52 714 156 872 106 C 1004 64 1112 128 1200 88 L1200 320 L0 320 Z' fill='%23fff'/%3E%3C/svg%3E");
  mask-size: 100% 100%;
  -webkit-mask-size: 100% 100%;
}

/* 沉积沙纹:细颗粒噪声只留最底部一段,让海床有"质地"而不是一条硬边。
   缓慢横移,像水底的沙被水流推着走。 */
.sea-sediment {
  --motion-dur: 64s;
  position: absolute;
  inset: auto 0 0 0;
  height: 26vh;
  opacity: .5;
  background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='300' height='300'%3E%3Cfilter id='s'%3E%3CfeTurbulence type='fractalNoise' baseFrequency='.62' numOctaves='3' seed='5'/%3E%3CfeColorMatrix type='matrix' values='0 0 0 0 .58 0 0 0 0 .78 0 0 0 0 .80 0 0 0 .8 -.5'/%3E%3C/filter%3E%3Crect width='300' height='300' filter='url(%23s)'/%3E%3C/svg%3E");
  mask-image: linear-gradient(180deg, rgba(0, 0, 0, 0) 0%, rgba(0, 0, 0, .7) 62%, rgba(0, 0, 0, 1) 100%);
  -webkit-mask-image: linear-gradient(180deg, rgba(0, 0, 0, 0) 0%, rgba(0, 0, 0, .7) 62%, rgba(0, 0, 0, 1) 100%);
  animation: sedimentDrift var(--motion-dur) cubic-bezier(.45, .05, .55, .95) infinite alternate;
}
@keyframes sedimentDrift {
  from { transform: translate3d(-2%, 0, 0); }
  to   { transform: translate3d(2%, 0, 0); }
}

/* 海草剪影:贴着海床的一丛草,极低对比 + 轻微摆动。
   用填充路径而不是描边:描边在缩放下会变粗细不均,像"线框"而不像植物。 */
.sea-flora {
  --motion-dur: 44s;
  position: absolute;
  inset: auto 0 -2% 0;
  height: 22vh;
  opacity: .5;
  filter: blur(1.5px);
  transform-origin: bottom center;
  background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='300' height='160' viewBox='0 0 300 160'%3E%3Cg fill='%23041e28'%3E%3Cpath d='M34 160 C 20 122 24 78 44 44 C 56 84 54 126 34 160 Z'/%3E%3Cpath d='M70 160 C 60 130 66 96 84 72 C 92 104 86 134 70 160 Z'/%3E%3Cpath d='M118 160 C 110 138 114 114 128 96 C 134 118 130 142 118 160 Z'/%3E%3Cpath d='M186 160 C 172 116 180 68 204 34 C 216 78 210 128 186 160 Z'/%3E%3Cpath d='M232 160 C 226 134 232 106 248 86 C 254 112 250 140 232 160 Z'/%3E%3Cpath d='M272 160 C 266 142 270 122 282 108 C 288 126 284 146 272 160 Z'/%3E%3C/g%3E%3C/svg%3E");
  background-size: 300px 100%;
  background-repeat: repeat-x;
  background-position: bottom center;
  mask-image: linear-gradient(180deg, rgba(0, 0, 0, 0) 0%, rgba(0, 0, 0, .5) 40%, rgba(0, 0, 0, 1) 100%);
  -webkit-mask-image: linear-gradient(180deg, rgba(0, 0, 0, 0) 0%, rgba(0, 0, 0, .5) 40%, rgba(0, 0, 0, 1) 100%);
  animation: floraSway var(--motion-dur) cubic-bezier(.45, .05, .55, .95) infinite alternate;
}
@keyframes floraSway {
  from { transform: translate3d(-6px, 0, 0) skewX(2.5deg); }
  to   { transform: translate3d(6px, 0, 0) skewX(-2deg); }
}

/* ⑧ 上浮气泡:边缘亮、中心透、顶部一点高光,才像气泡而不是圆点 */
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

/* ============================================================
   海面(公开资源 / 知识资讯 / 登录页)
   最亮的一层:日光从上方射入,水面就在头顶,所以模态是"仰视水面"。
   长时间阅读的页面,氛围必须让位给内容——所以卡片的可读性优先,
   水只出现在卡片之外与卡片边缘。
   ============================================================ */
.is-surface .sea-depth {
  background:
    radial-gradient(120% 74% at 50% -8%,
      rgba(255, 255, 255, 1) 0%, rgba(224, 242, 246, .72) 40%, rgba(224, 242, 246, 0) 70%),
    linear-gradient(180deg,
      #f0f9fb 0%, #e3f1f5 44%, #d0e6ec 100%);
}
.is-surface .sea-caustics { opacity: .3; }
.is-surface .sea-rays {
  background: linear-gradient(101deg,
    transparent 10%, rgba(255, 255, 255, .34) 16%, rgba(255, 255, 255, .08) 21%, transparent 26%,
    transparent 40%, rgba(255, 255, 255, .26) 46%, rgba(255, 255, 255, .06) 51%, transparent 57%,
    transparent 68%, rgba(255, 255, 255, .2) 74%, transparent 80%,
    transparent 88%, rgba(255, 255, 255, .16) 92%, transparent 96%);
}
/* 微粒在浅层读作"悬浮泡沫",所以聚在上半部、偏白偏亮 */
.is-surface .sea-snow {
  mask-image: linear-gradient(180deg, rgba(0, 0, 0, .9) 0%, rgba(0, 0, 0, .18) 62%, rgba(0, 0, 0, 0) 84%);
  -webkit-mask-image: linear-gradient(180deg, rgba(0, 0, 0, .9) 0%, rgba(0, 0, 0, .18) 62%, rgba(0, 0, 0, 0) 84%);
}
.is-surface .sea-snow::before {
  box-shadow:
    9vw 16vh 0 0 rgba(255, 255, 255, .95), 31vw 54vh 0 0 rgba(255, 255, 255, .8),
    44vw 24vh 0 0 rgba(255, 255, 255, .9), 58vw 68vh 0 0 rgba(255, 255, 255, .72),
    70vw 38vh 0 0 rgba(255, 255, 255, .85), 88vw 60vh 0 0 rgba(255, 255, 255, .7);
}
.is-surface .sea-snow::after {
  box-shadow:
    17vw 42vh 0 0 rgba(214, 240, 246, .8), 39vw 12vh 0 0 rgba(214, 240, 246, .7),
    61vw 50vh 0 0 rgba(214, 240, 246, .72), 82vw 26vh 0 0 rgba(214, 240, 246, .6);
}
.is-surface .sea-bubble {
  background: radial-gradient(circle at 34% 30%,
    rgba(255, 255, 255, .95), rgba(173, 203, 198, .30) 68%, rgba(173, 203, 198, .12));
  box-shadow: inset 0 0 0 1px rgba(255, 255, 255, .6);
}

/* ============================================================
   海底(工作台)
   站在海床上工作:光从头顶的水面穿下来(垂直光柱),脚下是沙脊与海草,
   四周水体转深——所以"工作面"(卡片/面板)必须是被照亮的浅色,
   与四周的水形成明暗关系,这就是这一层的设计核心。
   ============================================================ */
.is-seabed .sea-depth {
  background:
    /* 底部压暗:海床之外的水更深 */
    radial-gradient(120% 80% at 50% 108%,
      rgba(3, 18, 25, .55) 0%, rgba(3, 18, 25, 0) 62%),
    /* 顶部透光:头顶就是水面 */
    linear-gradient(180deg,
      rgba(163, 230, 238, .34) 0%, rgba(110, 190, 205, .12) 18%, rgba(110, 190, 205, 0) 40%),
    linear-gradient(180deg,
      #2f7d8f 0%, #1b6072 26%, #12495c 58%, #0b3644 84%, #082b37 100%);
}
.is-seabed .sea-caustics { opacity: .42; }
.is-seabed .sea-shafts {
  background: linear-gradient(93deg,
    transparent 7%, rgba(191, 240, 246, .17) 10%, rgba(191, 240, 246, .04) 13%, transparent 16%,
    transparent 27%, rgba(191, 240, 246, .12) 30%, rgba(191, 240, 246, .03) 33%, transparent 36%,
    transparent 52%, rgba(191, 240, 246, .15) 55%, rgba(191, 240, 246, .035) 58%, transparent 61%,
    transparent 74%, rgba(191, 240, 246, .1) 78%, transparent 82%,
    transparent 89%, rgba(191, 240, 246, .12) 93%, transparent 97%);
}
/* 下潜颗粒:海底的微粒更大更慢,而且是"往下沉"的——与海面往上浮的泡沫相反 */
.is-seabed .sea-snow::before {
  box-shadow:
    14vw 26vh 0 0 rgba(214, 243, 246, .34), 33vw 58vh 0 0 rgba(214, 243, 246, .26),
    47vw 36vh 0 0 rgba(214, 243, 246, .30), 62vw 70vh 0 0 rgba(214, 243, 246, .22),
    76vw 30vh 0 0 rgba(214, 243, 246, .26), 91vw 52vh 0 0 rgba(214, 243, 246, .20);
}
.is-seabed .sea-snow::after {
  box-shadow:
    21vw 44vh 0 0 rgba(214, 243, 246, .2), 41vw 18vh 0 0 rgba(214, 243, 246, .16),
    57vw 62vh 0 0 rgba(214, 243, 246, .22), 85vw 38vh 0 0 rgba(214, 243, 246, .18);
}
.is-seabed .sea-bubble {
  background:
    radial-gradient(circle at 32% 26%,
      rgba(255, 255, 255, .9) 0 10%, rgba(255, 255, 255, 0) 32%),
    radial-gradient(circle at 50% 50%,
      rgba(190, 240, 246, .04) 42%, rgba(190, 240, 246, .24) 78%, rgba(190, 240, 246, .46) 100%);
  box-shadow: inset 0 0 6px rgba(255, 255, 255, .2);
}

/* ============================================================
   深海(首页)
   无光的深渊,只能靠自身发光。纵深最强、微粒与气泡最明显。
   ============================================================ */
.is-abyss .sea-depth {
  background:
    radial-gradient(118% 86% at 50% 40%,
      rgba(2, 14, 19, 0) 40%, rgba(2, 14, 19, .44) 100%),
    radial-gradient(126% 60% at 50% -10%,
      rgba(127, 227, 232, .32) 0%, rgba(127, 227, 232, .08) 42%, rgba(127, 227, 232, 0) 66%),
    linear-gradient(180deg, #14596a 0%, #0d3a4b 46%, #06222c 100%);
}
.is-abyss .sea-caustics { opacity: .55; }
.is-abyss .sea-rays {
  background: linear-gradient(99deg,
    transparent 12%, rgba(150, 236, 240, .17) 17%, rgba(150, 236, 240, .05) 22%, transparent 27%,
    transparent 38%, rgba(150, 236, 240, .12) 44%, rgba(150, 236, 240, .03) 50%, transparent 55%,
    transparent 64%, rgba(150, 236, 240, .09) 70%, transparent 76%,
    transparent 86%, rgba(150, 236, 240, .07) 91%, transparent 95%);
}
.is-abyss .sea-snow::before {
  box-shadow:
    12vw 18vh 0 0 rgba(220, 244, 248, .50), 28vw 62vh 0 0 rgba(220, 244, 248, .34),
    41vw 34vh 0 0 rgba(220, 244, 248, .44), 55vw 78vh 0 0 rgba(220, 244, 248, .30),
    63vw 22vh 0 0 rgba(220, 244, 248, .42), 74vw 56vh 0 0 rgba(220, 244, 248, .33),
    86vw 88vh 0 0 rgba(220, 244, 248, .40), 93vw 41vh 0 0 rgba(220, 244, 248, .28),
    19vw 91vh 0 0 rgba(220, 244, 248, .36), 47vw 12vh 0 0 rgba(220, 244, 248, .32);
}
.is-abyss .sea-snow::after {
  box-shadow:
    7vw 47vh 0 0 rgba(220, 244, 248, .30), 24vw 14vh 0 0 rgba(220, 244, 248, .26),
    36vw 72vh 0 0 rgba(220, 244, 248, .34), 52vw 26vh 0 0 rgba(220, 244, 248, .22),
    68vw 64vh 0 0 rgba(220, 244, 248, .30), 81vw 33vh 0 0 rgba(220, 244, 248, .24),
    90vw 81vh 0 0 rgba(220, 244, 248, .28);
}
.is-abyss .sea-bubble {
  background:
    radial-gradient(circle at 32% 26%,
      rgba(255, 255, 255, .95) 0 11%, rgba(255, 255, 255, 0) 33%),
    radial-gradient(circle at 50% 50%,
      rgba(190, 240, 246, .05) 44%, rgba(190, 240, 246, .30) 80%, rgba(190, 240, 246, .58) 100%);
  box-shadow: inset 0 0 6px rgba(255, 255, 255, .26);
}
</style>