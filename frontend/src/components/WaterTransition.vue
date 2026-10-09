<template>
  <!-- 水深过场:只在"水深真的变了"的跳转时出现(例如海底的首页 ↔ 海面的公开页),
       其余跳转不播,免得每次点导航都糊一层东西。
       方向由水深差决定:去更浅处=上浮,去更深处=下潜。 -->
  <div
    v-if="playing"
    class="water-veil"
    :class="'is-' + dir"
    :style="veilStyle"
    aria-hidden="true"
  >
    <span v-for="b in bubbles" :key="b.id" class="wt-bubble" :style="b.style"></span>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, ref } from 'vue'
import { useRouter } from 'vue-router'

/**
 * 水深模型:整个项目是一根水柱,页面处在不同深度。
 * 需求原话:「我的海的主题是给整个项目的,你可以从海底到海面,中间加个动画就行」——
 * 所以深度差异是允许的,但**深度的切换必须由一段过场来衔接**,不能硬切。
 *
 * 这里只负责"衔接":跳转时若水深发生变化,播一段纵向的水体扫过
 * (上浮 = 新的浅色水从下方升起;下潜 = 深色水从上方压下)。
 */
const WATER = {
  seabed: { rank: 2, top: '#14596a', mid: '#0d3a4b', bottom: '#06222c' },
  surface: { rank: 0, top: '#e9f3f5', mid: '#dfeef1', bottom: '#d3e6ea' }
}

/** 路由 → 水深。首页是海底;公开页与登录页接近海面。 */
function tierOf(path) {
  const p = String(path || '/')
  if (p === '/' || p === '') return 'seabed'
  return 'surface'
}

const router = useRouter()
const playing = ref(false)
const dir = ref('up')
const veilStyle = ref({})
let timer = null

const bubbles = computed(() =>
  Array.from({ length: 6 }, (_, i) => ({
    id: i,
    style: {
      left: `${12 + i * 15}%`,
      width: `${5 + (i % 3) * 4}px`,
      height: `${5 + (i % 3) * 4}px`,
      // 走自定义属性而非 animation-delay:styles.css 的 reduced-motion 豁免段用
      // `animation-delay: var(--motion-delay) !important` 还原,内联 animation-* 会被它盖掉
      '--motion-delay': `${i * 0.06}s`
    }
  }))
)

function play(fromPath, toPath) {
  const from = WATER[tierOf(fromPath)]
  const to = WATER[tierOf(toPath)]
  if (from.rank === to.rank) return        // 水深没变,不播

  dir.value = to.rank < from.rank ? 'up' : 'down'
  veilStyle.value = {
    background: `linear-gradient(180deg, ${to.top} 0%, ${to.mid} 52%, ${to.bottom} 100%)`
  }
  playing.value = true
  if (timer) window.clearTimeout(timer)
  // 动画 0.72s;留一点余量后卸载,避免节点常驻
  timer = window.setTimeout(() => { playing.value = false }, 820)
}

const stop = router.afterEach((to, from) => {
  if (!from || !from.path || to.path === from.path) return
  play(from.path, to.path)
})

onBeforeUnmount(() => {
  if (timer) window.clearTimeout(timer)
  if (typeof stop === 'function') stop()
})
</script>

<style scoped>
.water-veil {
  --motion-dur: .72s;
  position: fixed;
  inset: 0;
  z-index: 6;
  pointer-events: none;
  overflow: hidden;
  animation-duration: var(--motion-dur);
  animation-timing-function: var(--ease-out-quart);
  animation-fill-mode: forwards;
}
.water-veil.is-up { animation-name: waterAscend; }
.water-veil.is-down { animation-name: waterDescend; }

/* 上浮:浅色水自下方升起并铺满,末段化开交出下面的新页面 */
@keyframes waterAscend {
  0%   { transform: translateY(100%); opacity: 1; }
  62%  { transform: translateY(0); opacity: 1; }
  100% { transform: translateY(-3%); opacity: 0; }
}
/* 下潜:深色水自上方压下 */
@keyframes waterDescend {
  0%   { transform: translateY(-100%); opacity: 1; }
  62%  { transform: translateY(0); opacity: 1; }
  100% { transform: translateY(3%); opacity: 0; }
}

.wt-bubble {
  --motion-dur: 1.1s;
  --motion-delay: 0s;
  position: absolute;
  bottom: -6vh;
  border-radius: 50%;
  background: radial-gradient(circle at 34% 30%,
    rgba(255, 255, 255, .9), rgba(160, 220, 228, .3) 70%, rgba(160, 220, 228, .08));
  animation: wtBubble var(--motion-dur) var(--ease-out-cubic) var(--motion-delay) forwards;
}
@keyframes wtBubble {
  0%   { transform: translateY(0) scale(.7); opacity: 0; }
  25%  { opacity: .8; }
  100% { transform: translateY(-118vh) scale(1.05); opacity: 0; }
}
</style>