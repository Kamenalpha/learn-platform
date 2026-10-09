<template>
  <!-- 海水冲刷转场:登录成功时,水从屏幕左侧涌入、覆盖当前页面,再向右侧褪去,
       露出登录后的页面。转场期间有少量气泡上浮迸发;转场结束即整体移除,
       背景气泡回到常态(由 WaterBackground 的常规粒子场承担)。 -->
  <div v-if="active" ref="rootRef" class="water-flush" aria-hidden="true">
    <svg class="wf-svg" viewBox="0 0 1000 800" preserveAspectRatio="none">
      <defs>
        <linearGradient id="wfBody" x1="0" y1="0" x2="1" y2="0.4">
          <stop offset="0%" stop-color="#0b2033" />
          <stop offset="62%" stop-color="#14385a" />
          <stop offset="100%" stop-color="#1b4a72" />
        </linearGradient>
        <linearGradient id="wfCrest" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0%" stop-color="rgba(232,246,255,.95)" />
          <stop offset="100%" stop-color="rgba(206,232,248,0)" />
        </linearGradient>
        <linearGradient id="wfGlow" x1="1" y1="0" x2="0" y2="0">
          <stop offset="0%" stop-color="rgba(196,228,250,.36)" />
          <stop offset="100%" stop-color="rgba(196,228,250,0)" />
        </linearGradient>
        <filter id="wfSoft" x="-12%" y="-12%" width="124%" height="124%">
          <feGaussianBlur stdDeviation="14" />
        </filter>
      </defs>
      <!-- 水头后方的柔光带:让"涌进来的水"与页面原有的水区分开——
           两种水色太接近时,涌水读不出来(第一版就是这样,像什么都没发生) -->
      <path d="M690 0 L770 0
        C 828 96, 906 152, 862 244
        C 818 336, 918 404, 876 500
        C 834 596, 928 692, 884 800
        L690 800 Z" fill="url(#wfGlow)" filter="url(#wfSoft)" />
      <!-- 主体:右侧是波浪形的推进面(波峰波谷交替),向左铺满 -->
      <path class="wf-body" d="M0 0 L770 0
        C 828 96, 906 152, 862 244
        C 818 336, 918 404, 876 500
        C 834 596, 928 692, 884 800
        L0 800 Z" fill="url(#wfBody)" />
      <!-- 浪尖的一线光:贴着推进面,让"水头"有厚度 -->
      <path class="wf-crest" d="M770 0
        C 828 96, 906 152, 862 244
        C 818 336, 918 404, 876 500
        C 834 596, 928 692, 884 800" fill="none" stroke="url(#wfCrest)" stroke-width="9" />
    </svg>
    <span v-for="b in bubbles" :key="b.id" class="wf-bubble" :style="b.style"></span>
  </div>
</template>

<script setup>
import { nextTick, ref } from 'vue'
import gsap from 'gsap'
import { motionEnabled } from '../utils/motionFx'

/**
 * 海水冲刷转场。
 *
 * 为什么用内联 SVG 而不是 CSS 渐变画波浪:波浪要的是**不规则起伏的推进面**,
 * 用 background 的规则重复去造只会得到噪点或光斑(这条在本项目被验证过两次)。
 * SVG 的一条曲线路径反而是干净做法——曲线是"画"出来的,不是"重复"出来的。
 *
 * 运动:元素宽 130vw,translateX 从 -100% 到 0(水头自左向右推进覆盖),
 * 停顿(此时切路由),再到 +84%(继续向右退出,露出新页面)。
 *
 * prefers-reduced-motion:整段跳过,直接切页(brief 要求:偏好减少动画的用户关闭全部转场)。
 */
const REDUCED = !motionEnabled()

const active = ref(false)
const rootRef = ref(null)

// 气泡:上浮迸发。确定性参数(不用随机),避免每次观感抖动
const bubbles = Array.from({ length: 14 }, (_, i) => ({
  id: i,
  style: {
    left: `${5 + i * 6.6}%`,
    width: `${5 + (i % 4) * 5}px`,
    height: `${5 + (i % 4) * 5}px`,
    '--wf-delay': `${(i % 7) * 0.07}s`,
    '--wf-dur': `${0.9 + (i % 5) * 0.16}s`
  }
}))

const tween = (el, from, to) => new Promise((resolve) => {
  gsap.fromTo(el, from, { ...to, onComplete: resolve })
})

/**
 * 播放转场。navigate 会在"页面被水完全覆盖"的那一刻被 await,
 * 因此新页面是在水下完成渲染的,褪去水幕时直接露出成品(不会看到加载过程)。
 */
async function play(navigate) {
  if (REDUCED) {
    await navigate()
    return
  }
  active.value = true
  await nextTick()
  const el = rootRef.value
  if (!el) {
    await navigate()
    return
  }
  await tween(el, { xPercent: -100 }, { duration: 0.58, ease: 'power3.inOut', xPercent: 0 })
  await navigate()
  await tween(el, { xPercent: 0 }, { duration: 0.58, ease: 'power2.in', xPercent: 84 })
  active.value = false
}

defineExpose({ play })
</script>

<style scoped>
.water-flush {
  position: fixed;
  top: 0;
  left: 0;
  width: 130vw;
  height: 100vh;
  z-index: 5000;
  pointer-events: none;
  will-change: transform;
}
.wf-svg {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
}
/* 水头的一线光:轻微色散(冷色偏移副本) */
.wf-crest { opacity: .85; }

.wf-bubble {
  --wf-delay: 0s;
  --wf-dur: 1s;
  position: absolute;
  bottom: 6vh;
  border-radius: 50%;
  background: radial-gradient(circle at 34% 30%,
    rgba(255, 255, 255, .95) 0 16%, rgba(186, 222, 246, .3) 62%, rgba(186, 222, 246, .08) 100%);
  box-shadow: inset 0 0 0 1px rgba(255, 255, 255, .55);
  animation: flushBubble var(--wf-dur) var(--ease-out-cubic) var(--wf-delay) 2 both;
}
@keyframes flushBubble {
  0%   { transform: translateY(0) scale(.6); opacity: 0; }
  22%  { opacity: .85; }
  100% { transform: translateY(-64vh) scale(1.1); opacity: 0; }
}
</style>