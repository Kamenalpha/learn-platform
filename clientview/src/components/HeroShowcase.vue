<template>
  <section ref="stage" class="showcase" :class="{ 'is-paused': !motionActive }"
    role="region" aria-roledescription="轮播" aria-label="学习动画舞台"
    @mouseenter="hovered = true" @mouseleave="hovered = false"
    @focusin="focused = true" @focusout="handleFocusOut"
    @keydown.left.prevent="previous" @keydown.right.prevent="next"
    @pointerdown="startSwipe" @pointerup="endSwipe" @pointercancel="cancelSwipe">
    <div class="stage-topline"><span><i aria-hidden="true"></i> 知识的另一种打开方式</span><span>{{ position }}</span></div>
    <div class="stage-viewport" :aria-live="playing ? 'off' : 'polite'" aria-atomic="true">
      <Transition name="showcase-frame">
        <div v-if="current" :key="current.id" class="stage-slide" role="group" aria-roledescription="幻灯片"
          :aria-label="`${activeIndex + 1} / ${slides.length}：${current.title}`">
          <div v-if="current.type === 'video' || current.type === 'image'" class="stage-media">
            <video v-if="current.type === 'video'" ref="video" :src="current.src" :poster="current.poster"
              muted playsinline loop preload="metadata" :aria-label="current.title" @error="mediaFailed = true" />
            <img v-else :src="current.src" :alt="current.title" @error="mediaFailed = true" />
            <p v-if="mediaFailed" class="media-error">动画暂时无法播放，请切换其他内容。</p>
          </div>
          <div v-else class="stage-art" :class="`art-${current.scene}`" aria-hidden="true">
            <div class="art-halo"></div>
            <template v-if="current.scene === 'library'">
              <div class="paper paper-back"><span>课件</span><i></i><i></i><i></i></div>
              <div class="paper paper-middle"><span>笔记</span><i></i><i></i><i></i></div>
              <div class="paper paper-front">
                <span class="paper-kicker">我的知识库</span><strong>把读过的，<br>变成懂得的。</strong>
                <div class="paper-lines"><i></i><i></i></div><span class="paper-seal">知</span>
              </div>
              <span class="floating-tag tag-a">PDF</span><span class="floating-tag tag-b">课程笔记</span>
              <span class="orbit-dot dot-a"></span><span class="orbit-dot dot-b"></span>
            </template>
            <template v-else-if="current.scene === 'connections'">
              <svg class="connection-lines" viewBox="0 0 500 300" fill="none">
                <path d="M250 150 Q125 150 100 62 M250 150 Q365 130 397 62 M250 150 Q140 220 105 242 M250 150 Q365 180 402 235" />
                <circle cx="250" cy="150" r="95" />
              </svg>
              <div class="knowledge-core">理解<span>从关联开始</span></div>
              <span class="knowledge-node node-a">一个问题</span><span class="knowledge-node node-b">教材原文</span>
              <span class="knowledge-node node-c">知识片段</span><span class="knowledge-node node-d">有据回答</span>
              <span class="orbit-dot dot-a"></span><span class="orbit-dot dot-b"></span>
            </template>
            <template v-else>
              <div class="practice-orbit"><i></i><i></i></div>
              <div class="practice-sheet">
                <span class="paper-kicker">留给下一次的进步</span><strong>理解，<br>不止于读过。</strong>
                <div class="practice-row"><i>✓</i><span>练习</span><b></b></div>
                <div class="practice-row"><i>✓</i><span>复盘</span><b></b></div>
                <div class="practice-row"><i>·</i><span>巩固</span><b></b></div>
              </div>
              <span class="floating-tag tag-a">再向前一步</span>
            </template>
          </div>
          <div class="stage-caption"><h2>{{ current.title }}</h2><p>{{ current.description }}</p>
            <RouterLink v-if="current.to && current.action" class="stage-entry" :to="current.to">{{ current.action }} <el-icon><TopRight /></el-icon></RouterLink>
          </div>
        </div>
        <div v-else class="stage-empty"><span class="empty-symbol">知</span><h2>下一段灵感，即将登场</h2><p>这里留给新的学习动画。</p></div>
      </Transition>
    </div>
    <div v-if="slides.length" class="stage-controls">
      <div class="slide-selectors" aria-label="选择动画">
        <button v-for="(slide, index) in slides" :key="slide.id" type="button" :aria-label="`切换到${slide.label || slide.title}`"
          :aria-pressed="activeIndex === index" :class="{ selected: activeIndex === index }" @click="select(index)">
          <span>{{ slide.label || slide.title }}</span>
          <i aria-hidden="true"><b :style="{ transform: `scaleX(${activeIndex === index ? elapsed / interval : 0})` }"></b></i>
        </button>
      </div>
      <div class="playback-controls">
        <button type="button" aria-label="上一段动画" :disabled="slides.length < 2" @click="previous"><el-icon><ArrowLeft /></el-icon></button>
        <button type="button" :aria-label="paused ? '播放动画' : '暂停动画'" :aria-pressed="paused" @click="togglePause">
          <el-icon><VideoPlay v-if="paused" /><VideoPause v-else /></el-icon>
        </button>
        <button type="button" aria-label="下一段动画" :disabled="slides.length < 2" @click="next"><el-icon><ArrowRight /></el-icon></button>
      </div>
    </div>
  </section>
</template>

<script setup>
import { computed, ref, watch, onMounted, onBeforeUnmount, nextTick } from 'vue'
import { ArrowLeft, ArrowRight, TopRight, VideoPause, VideoPlay } from '@element-plus/icons-vue'
import { homeShowcase } from '../data/homeShowcase'
import { motionEnabled } from '../utils/motionFx'

const props = defineProps({
  slides: { type: Array, default: () => homeShowcase },
  interval: { type: Number, default: 7000, validator: (value) => value >= 1000 }
})
const stage = ref(null), video = ref(null)
const activeIndex = ref(0), elapsed = ref(0)
const paused = ref(false), hovered = ref(false), focused = ref(false)
const hidden = ref(false), visible = ref(true), enabled = ref(false), mediaFailed = ref(false)
const current = computed(() => props.slides[activeIndex.value])
const position = computed(() => `${String(props.slides.length ? activeIndex.value + 1 : 0).padStart(2, '0')} / ${String(props.slides.length).padStart(2, '0')}`)
const motionActive = computed(() => enabled.value && !paused.value && !hovered.value && !focused.value && !hidden.value && visible.value)
const playing = computed(() => motionActive.value && props.slides.length > 1)
let timer = null, observer = null, swipe = null

function select(index) {
  const count = props.slides.length
  if (!count) return
  activeIndex.value = (index % count + count) % count
  elapsed.value = 0
}
function next() { select(activeIndex.value + 1) }
function previous() { select(activeIndex.value - 1) }
function togglePause() {
  paused.value = !paused.value
  if (!paused.value) { focused.value = false; hovered.value = false }
}
function handleFocusOut(event) { focused.value = !!event.currentTarget?.contains(event.relatedTarget) }
function updateVisibility() { hidden.value = document.hidden }
function updateMotion() { enabled.value = motionEnabled() }
function startSwipe(event) {
  if (event.pointerType === 'touch' && event.isPrimary !== false) {
    swipe = { id: event.pointerId, x: event.clientX, y: event.clientY }
  }
}
function cancelSwipe() { swipe = null }
function endSwipe(event) {
  if (!swipe || event.pointerId !== swipe.id) return
  const x = event.clientX - swipe.x, y = event.clientY - swipe.y
  swipe = null
  if (Math.abs(x) > 50 && Math.abs(x) > Math.abs(y) * 1.5) x < 0 ? next() : previous()
}
function stopTimer() { if (timer !== null) clearInterval(timer); timer = null }
async function syncMedia() {
  await nextTick()
  const media = video.value
  if (!media) return
  if (motionActive.value) {
    try { await media.play() } catch { /* 自动播放被浏览器限制时保留海报及切换控件。 */ }
  } else media.pause()
}
watch(playing, (play) => {
  stopTimer()
  if (play) timer = setInterval(() => {
    elapsed.value += 100
    if (elapsed.value >= props.interval) next()
  }, 100)
})
watch(current, () => { mediaFailed.value = false })
watch([current, motionActive], syncMedia, { flush: 'post' })
watch(() => props.slides.length, (count) => {
  activeIndex.value = count ? Math.min(activeIndex.value, count - 1) : 0
  elapsed.value = 0
})
onMounted(() => {
  updateVisibility()
  updateMotion()
  window.addEventListener('motionchange', updateMotion)
  document.addEventListener('visibilitychange', updateVisibility)
  if (typeof IntersectionObserver !== 'undefined') {
    observer = new IntersectionObserver(([entry]) => { visible.value = entry.isIntersecting }, { threshold: 0.15 })
    observer.observe(stage.value)
  }
})
onBeforeUnmount(() => {
  stopTimer()
  observer?.disconnect()
  video.value?.pause()
  window.removeEventListener('motionchange', updateMotion)
  document.removeEventListener('visibilitychange', updateVisibility)
})
</script>

<style scoped>
.showcase { position: relative; overflow: hidden; min-width: 0; border: 1px solid rgba(194,224,242,.24); border-radius: 26px; background: radial-gradient(ellipse at 65% 18%,#315f7b80,transparent 62%),linear-gradient(145deg,#163a53,#0b2337); box-shadow: 0 24px 65px #020e1d45,inset 0 1px 0 #ffffff0c; touch-action: pan-y; }
.stage-topline { display: flex; justify-content: space-between; gap: 12px; padding: 21px 25px 0; color: #b4cbdc; font-size: 12px; font-variant-numeric: tabular-nums; }
.stage-topline > span:first-child { display: flex; align-items: center; gap: 8px; }
.stage-topline i { width: 5px; height: 5px; border-radius: 50%; background: #afe5d3; box-shadow: 0 0 12px #a2ddc799; }
.stage-viewport { position: relative; display: grid; }
.stage-slide { grid-area: 1 / 1; min-width: 0; display: flex; flex-direction: column; }
.stage-art { height: 230px; flex-shrink: 0; position: relative; width: min(100%,500px); align-self: center; }
.art-halo { position: absolute; width: 245px; height: 185px; left: 50%; top: 45%; transform: translate(-50%,-50%); border-radius: 50%; background: #a0ddf51c; filter: blur(36px); }
.paper { position: absolute; width: 146px; height: 175px; left: calc(50% - 73px); top: 31px; border: 1px solid #d1e7f552; border-radius: 7px 14px 14px 7px; padding: 18px; background: #8ebad0; box-shadow: 0 12px 25px #03142230; }
.paper-back { transform: translate(76px,9px) rotate(17deg); background: #345e76; color: #e0edf6; }
.paper-middle { transform: translate(-74px,11px) rotate(-15deg); background: #92b8cb; color: #173f57; }
.paper > span { font-size: 12px; }
.paper > i { display: block; height: 3px; margin-top: 15px; background: currentColor; opacity: .25; border-radius: 3px; }
.paper > i:last-child { width: 60%; }
.paper-front { width: 159px; height: 189px; left: calc(50% - 80px); top: 23px; background: linear-gradient(130deg,#f3f9fa,#c8e1e9); transform: rotate(-5deg); color: #173b52; }
.paper-kicker { display: block; color: #456c82; font-size: 12px; letter-spacing: .05em; }
.paper-front strong { display: block; margin-top: 17px; font-size: 21px; line-height: 1.55; font-weight: 600; letter-spacing: -.04em; }
.paper-lines i { display: block; width: 55%; height: 3px; background: #a7c8d7; margin-top: 10px; }
.paper-lines i:last-child { width: 35%; margin-top: 6px; }
.paper-seal { position: absolute; right: 16px; bottom: 16px; font-size: 16px !important; font-family: serif; color: #658b9c; }
.floating-tag { position: absolute; padding: 9px 13px; border: 1px solid #c3e5f044; background: #14334bdd; border-radius: 9px; color: #cee6f1; box-shadow: 0 10px 24px #03142226; font-size: 12px; }
.tag-a { left: 10%; top: 48px; transform: rotate(-7deg); }.tag-b { right: 6%; bottom: 34px; transform: rotate(6deg); }
.orbit-dot { position: absolute; width: 5px; height: 5px; background: #b0dbd2; border-radius: 50%; box-shadow: 0 0 18px #b3f4e6; }
.dot-a { left: 21%; bottom: 36px; }.dot-b { right: 18%; top: 32px; width: 3px; height: 3px; }
.stage-caption { position: relative; padding: 4px 25px 12px; text-align: center; }
.stage-caption h2 { margin: 0 0 7px; color: #edf6fb; font-size: 19px; letter-spacing: -.02em; font-weight: 550; }
.stage-caption p { margin: 0; font-size: 13px; color: #b4cbdc; line-height: 1.7; }
.stage-entry { display: inline-flex; align-items: center; justify-content: center; gap: 10px; min-height: 44px; padding: 10px 8px; margin-top: 5px; color: #d3ece8; font-size: 13px; text-decoration: underline; text-underline-offset: 5px; text-decoration-color: #9ecac15e; border-radius: 6px; }.stage-entry:hover { color: #fff; text-decoration-color: currentColor; }.stage-entry:focus-visible { outline: 2px solid #b1e3d5; outline-offset: 2px; }
.connection-lines { position: absolute; inset: 0; width: 100%; height: 100%; stroke: #96cad86e; stroke-width: 1; }
.connection-lines circle { stroke-dasharray: 3 9; opacity: .6; }
.connection-lines path { stroke-dasharray: 7 7; }
.knowledge-core { position: absolute; left: calc(50% - 53px); top: calc(50% - 53px); width: 106px; height: 106px; border-radius: 50%; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 6px; font-size: 24px; background: radial-gradient(circle at 35% 20%,#dff5f7,#83b8c9); color: #193c52; box-shadow: 0 0 35px #b7e9e529,inset 0 1px 4px #fff; }
.knowledge-core span { font-size: 11px; color: #315d71; }
.knowledge-node { position: absolute; padding: 10px 15px; border: 1px solid #a8cbdc55; border-radius: 9px; color: #dcecf4; background: #24475de6; font-size: 13px; }
.node-a { left: 9%; top: 29px; }.node-b { right: 8%; top: 28px; }.node-c { left: 10%; bottom: 30px; }.node-d { right: 7%; bottom: 31px; }
.practice-sheet { position: absolute; width: 190px; top: 21px; left: calc(50% - 95px); padding: 21px; border: 1px solid #dff4f77a; border-radius: 14px; background: linear-gradient(130deg,#e5f1ef,#bfd9da); transform: rotate(-6deg); color: #163d50; box-shadow: 0 20px 35px #06182f44; }
.practice-sheet strong { display: block; font-size: 22px; line-height: 1.4; margin: 9px 0 15px; }
.practice-row { display: flex; align-items: center; gap: 8px; margin-top: 8px; font-size: 11px; }.practice-row i { width: 14px; height: 14px; display: grid; place-items: center; border-radius: 50%; background: #6b9f99; color: white; font-style: normal; }.practice-row b { height: 3px; flex: 1; background: #96bcbf; border-radius: 3px; }
.practice-orbit { position: absolute; width: 290px; height: 190px; border: 1px solid #b7d9e838; border-radius: 50%; left: calc(50% - 145px); top: 35px; transform: rotate(-25deg); }
.practice-orbit i { position: absolute; width: 10px; height: 10px; border-radius: 50%; background: #b7ddca; left: 15px; top: 35px; }.practice-orbit i:last-child { width: 6px; height: 6px; left: auto; right: 16px; top: auto; bottom: 35px; }
.art-practice .tag-a { top: auto; bottom: 30px; left: auto; right: 8%; transform: rotate(4deg); }
.stage-controls { display: flex; align-items: center; gap: 12px; padding: 0 16px 11px; }
.slide-selectors { display: flex; flex: 1; min-width: 0; gap: 8px; }
.showcase button { appearance: none; border: 0; background: none; cursor: pointer; color: #b7cedf; min-height: 44px; padding: 0; font: inherit; }
.slide-selectors button { flex: 1; min-width: 0; padding: 7px 3px; font-size: 12px; }
.slide-selectors button span { display: block; white-space: nowrap; text-overflow: ellipsis; overflow: hidden; }
.slide-selectors i { display: block; height: 2px; margin-top: 8px; background: #c8e1ed24; overflow: hidden; border-radius: 2px; }
.slide-selectors i b { display: block; width: 100%; height: 100%; background: #b1e3d5; transform-origin: left; transition: transform .12s linear; }
.slide-selectors .selected { color: #f2fbff; }.slide-selectors .selected i { background: #c8e1ed6b; }
.playback-controls { display: flex; gap: 0; }.playback-controls button { width: 44px; min-width: 44px; border-radius: 8px; font-size: 17px; }
.showcase button:hover { color: #fff; background: #bfdff00c; }.showcase button:focus-visible { outline: 2px solid #b1e3d5; outline-offset: -2px; border-radius: 6px; }.showcase button:disabled { opacity: .35; cursor: default; }
.stage-media { height: 252px; overflow: hidden; padding: 16px 20px 10px; }.stage-media video,.stage-media img { width: 100%; height: 100%; object-fit: contain; border-radius: 12px; }.media-error { position: absolute; inset: 90px 25px auto; text-align: center; background: #0b2337e8; padding: 20px; color: #dcecf4; font-size: 14px; }
.stage-empty { display: grid; place-content: center; text-align: center; min-height: 340px; padding: 24px; }.empty-symbol { font-size: 72px; color: #99c3d5; }.stage-empty h2 { font-size: 20px; }.stage-empty p { font-size: 14px; color: #b4cbdc; }
.showcase-frame-enter-active,.showcase-frame-leave-active { transition: opacity .45s ease,transform .55s var(--ease-out-quart); }.showcase-frame-enter-from { opacity: 0; transform: translateX(20px); }.showcase-frame-leave-to { opacity: 0; transform: translateX(-20px); }
html.fx-on .paper-front { animation: paper-drift 7s ease-in-out infinite; }html.fx-on .floating-tag { animation: tag-drift 6s ease-in-out infinite alternate; }html.fx-on .tag-b { animation-delay: -3s; }
html.fx-on .connection-lines path { animation: connection-flow 5s linear infinite; }html.fx-on .practice-orbit { animation: orbit-turn 28s linear infinite; }
.is-paused * { animation-play-state: paused !important; }
@keyframes paper-drift { 0%,100% { transform: rotate(-5deg) translateY(0); } 50% { transform: rotate(-2deg) translateY(-8px); } }
@keyframes tag-drift { to { translate: 0 -7px; } }@keyframes connection-flow { to { stroke-dashoffset: -56; } }@keyframes orbit-turn { to { transform: rotate(335deg); } }
@media (max-width: 600px) { .showcase { border-radius: 20px; }.stage-topline { padding: 14px 16px 0; font-size: 11px; }.stage-art { height: 220px; transform: scale(.82); transform-origin: 50% 0; margin-bottom: -40px; }.stage-media { height: 180px; }.stage-controls { padding: 0 12px 8px; gap: 0; flex-wrap: wrap; }.playback-controls { margin-inline: auto; }.playback-controls button { width: 44px; min-width: 44px; }.slide-selectors { flex-basis: 100%; gap: 10px; }.slide-selectors button { font-size: 12px; }.stage-caption { padding: 0 15px 4px; }.stage-caption h2 { font-size: 18px; }.tag-a { left: 5%; }.tag-b { right: 3%; }.node-a,.node-c { left: 5%; }.node-b,.node-d { right: 5%; }.knowledge-node { padding: 9px 10px; font-size: 12px; } }
</style>
