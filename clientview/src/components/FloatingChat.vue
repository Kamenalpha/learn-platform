<template>
  <div class="fc-root">
    <!-- 悬浮球(可拖动,拖动不触发点击) -->
    <button
      type="button"
      ref="ballRef"
      v-show="!open"
      class="fc-ball"
      aria-label="打开浮动问答"
      :style="{ left: ball.x + 'px', top: ball.y + 'px' }"
      @mousedown="startBallDrag"
      @click="onBallClick"
    >
      <el-icon :size="20"><MagicStick /></el-icon>
      <span>问答</span>
    </button>

    <!-- 智能问答弹窗(可拖动/可缩放) -->
    <div
      v-if="open"
      ref="dialogRef"
      class="fc-dialog water-deck"
      role="dialog" aria-label="浮动知识问答"
      @keydown.esc.stop.prevent="closeDialog"
      :style="{ left: dlg.x + 'px', top: dlg.y + 'px', width: dlg.w + 'px', height: dlg.h + 'px' }"
    >
      <div class="fc-head" @mousedown="startDlgDrag">
        <span class="fc-title"><el-icon :size="15"><MagicStick /></el-icon>知识问答</span>
        <button type="button" class="fc-close" aria-label="关闭浮动问答" @click.stop="closeDialog"><el-icon :size="15"><Close /></el-icon></button>
      </div>
      <div class="fc-body">
        <Chat />
      </div>
      <div class="fc-resize" @mousedown="startResize" />
    </div>
  </div>
</template>

<script setup>
import { nextTick, onMounted, onBeforeUnmount, reactive, ref } from 'vue'
import { MagicStick, Close } from '@element-plus/icons-vue'
import Chat from '../views/Chat.vue'

const open = ref(false)
const ballRef = ref(null)
const dialogRef = ref(null)
const closeDialog = () => {
  open.value = false
  nextTick(() => ballRef.value?.focus({ preventScroll: true }))
}
const ball = reactive({ x: 0, y: 0 })
const dlg = reactive({ x: 0, y: 0, w: 420, h: 560 })

const BALL_W = 66
const BALL_H = 40
const STORE_KEY = 'fc-widget-pos'

const clamp = (v, min, max) => Math.min(Math.max(v, min), max)
const fitToViewport = () => {
  const vw = window.innerWidth, vh = window.innerHeight
  dlg.w = clamp(Number(dlg.w) || 420, Math.min(340, vw - 16), vw - 16)
  dlg.h = clamp(Number(dlg.h) || 560, Math.min(400, vh - 16), vh - 16)
  dlg.x = clamp(Number(dlg.x) || 8, 8, vw - dlg.w - 8)
  dlg.y = clamp(Number(dlg.y) || 8, 8, vh - dlg.h - 8)
  ball.x = clamp(Number(ball.x) || 4, 4, vw - BALL_W - 4)
  ball.y = clamp(Number(ball.y) || 4, 4, vh - BALL_H - 4)
}

const initPos = () => {
  const vw = window.innerWidth
  const vh = window.innerHeight
  let saved = null
  try { saved = JSON.parse(localStorage.getItem(STORE_KEY) || 'null') } catch (e) { saved = null }
  if (saved?.ball) {
    ball.x = saved.ball.x
    ball.y = saved.ball.y
  } else {
    ball.x = vw - BALL_W - 24
    // 默认悬在底部输入区上方,避免遮挡页脚操作按钮
    ball.y = vh - BALL_H - 118
  }
  if (saved?.dlg) {
    dlg.x = saved.dlg.x
    dlg.y = saved.dlg.y
    dlg.w = saved.dlg.w
    dlg.h = saved.dlg.h
  } else {
    dlg.w = 420
    dlg.h = 560
    dlg.x = vw - dlg.w - 20
    dlg.y = vh - dlg.h - 40
  }
  fitToViewport()
}

const savePos = () => {
  try {
    localStorage.setItem(STORE_KEY, JSON.stringify({
      ball: { x: ball.x, y: ball.y },
      dlg: { x: dlg.x, y: dlg.y, w: dlg.w, h: dlg.h }
    }))
  } catch (e) { /* ignore */ }
}

let dragged = false

const startBallDrag = (e) => {
  e.stopPropagation()
  dragged = false
  const sx = e.clientX, sy = e.clientY
  const ox = ball.x, oy = ball.y
  const move = (ev) => {
    const dx = ev.clientX - sx, dy = ev.clientY - sy
    if (Math.abs(dx) > 3 || Math.abs(dy) > 3) dragged = true
    ball.x = clamp(ox + dx, 4, window.innerWidth - BALL_W - 4)
    ball.y = clamp(oy + dy, 4, window.innerHeight - BALL_H - 4)
  }
  const up = () => {
    window.removeEventListener('mousemove', move)
    window.removeEventListener('mouseup', up)
    savePos()
  }
  window.addEventListener('mousemove', move)
  window.addEventListener('mouseup', up)
}

const onBallClick = () => {
  if (dragged) {
    dragged = false
    return
  }
  open.value = true
  nextTick(() => (dialogRef.value?.querySelector('textarea') || dialogRef.value?.querySelector('.fc-close'))?.focus({ preventScroll: true }))
}

const startDlgDrag = (e) => {
  if (e.target.closest('.fc-close')) return
  e.preventDefault()
  const sx = e.clientX, sy = e.clientY
  const ox = dlg.x, oy = dlg.y
  const move = (ev) => {
    dlg.x = clamp(ox + ev.clientX - sx, 8, window.innerWidth - dlg.w - 8)
    dlg.y = clamp(oy + ev.clientY - sy, 8, window.innerHeight - dlg.h - 8)
  }
  const up = () => {
    window.removeEventListener('mousemove', move)
    window.removeEventListener('mouseup', up)
    savePos()
  }
  window.addEventListener('mousemove', move)
  window.addEventListener('mouseup', up)
}

const startResize = (e) => {
  e.preventDefault()
  e.stopPropagation()
  const sx = e.clientX, sy = e.clientY
  const ow = dlg.w, oh = dlg.h
  const move = (ev) => {
    dlg.w = ow + ev.clientX - sx
    dlg.h = oh + ev.clientY - sy
    fitToViewport()
  }
  const up = () => {
    window.removeEventListener('mousemove', move)
    window.removeEventListener('mouseup', up)
    savePos()
  }
  window.addEventListener('mousemove', move)
  window.addEventListener('mouseup', up)
}

onMounted(() => {
  initPos()
  window.addEventListener('resize', fitToViewport)
})
onBeforeUnmount(() => window.removeEventListener('resize', fitToViewport))
</script>

<style scoped>
.fc-root {
  position: fixed;
  inset: 0;
  pointer-events: none;
  z-index: 3000;
}

/* 手机已有底部问答入口，避免悬浮按钮遮挡“更多”及作答操作。 */
@media (max-width: 900px) {
  .fc-root { display: none; }
}

/* 悬浮球出现在任何水深上:深水(海底/深海)与浅水(海面)都要看得见。
   --accent 是给"浅色工作面"用的强调色,直接放在深青水体上会糊进去
   (实测 #2f8f96 压在 #12495c 上几乎分不出边界),所以这里自成一枚更亮的青,
   再加 1px 白圈——白圈是唯一在两种底色上都能勾出轮廓的做法。 */
.fc-ball {
  position: fixed;
  width: 66px;
  height: 40px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
  border-radius: 999px;
  border: 0;
  padding: 0;
  background: linear-gradient(180deg, #6ba6cf 0%, #3d7ea6 100%);
  color: #fff;
  font-weight: 600;
  font-size: 13px;
  box-shadow:
    inset 0 0 0 1px rgba(255, 255, 255, .55),
    inset 0 1px 0 rgba(255, 255, 255, .45),
    0 8px 22px rgba(4, 24, 32, 0.42);
  cursor: grab;
  user-select: none;
  pointer-events: auto;
  transition: box-shadow .2s, transform .2s;
}
.fc-ball:hover {
  transform: translateY(-2px);
  background: linear-gradient(180deg, #83b8dc 0%, #4a8db6 100%);
  box-shadow:
    inset 0 0 0 1px rgba(255, 255, 255, .7),
    inset 0 1px 0 rgba(255, 255, 255, .5),
    0 12px 28px rgba(4, 24, 32, 0.5);
}
.fc-ball:active {
  cursor: grabbing;
}

/* 弹窗本体也是一块工作面:走全站 .water-deck 的配方(styles.css),不再是纯色盒子 */
.fc-dialog {
  position: fixed;
  display: flex;
  flex-direction: column;
  border-radius: var(--radius-card);
  overflow: hidden;
  pointer-events: auto;
  min-width: min(340px, calc(100vw - 16px));
  min-height: min(400px, calc(100dvh - 16px));
}

.fc-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 42px;
  padding: 0 12px 0 14px;
  /* 透明:让工作面自己的内光渐变从标题栏一路连贯到正文,而不是上面压一块纯色 */
  background: transparent;
  border-bottom: 1px solid var(--line);
  cursor: move;
  user-select: none;
  flex-shrink: 0;
}
.fc-title {
  display: flex;
  align-items: center;
  gap: 6px;
  color: var(--accent-strong);
  font-weight: 600;
  font-size: 14px;
}
.fc-close {
  border: 0;
  padding: 0;
  background: transparent;
  display: grid;
  place-items: center;
  width: 24px;
  height: 24px;
  border-radius: 6px;
  color: var(--ink-3);
  cursor: pointer;
  transition: background .15s, color .15s;
}
.fc-close:hover {
  background: var(--surface-2);
  color: var(--paper);
}

/* 弹窗内部是一个浅色工作面,所以这里不能再用 --content-bg:
   那是"页面水体的底色",海底层已是深水,拿它当面板底色会把内容按进暗底。
   改用面板内的次级底色,与 Chat 里的会话面板同族。 */
.fc-body {
  flex: 1;
  min-height: 0;
  overflow: hidden;
  padding: 8px;
  background: var(--surface);
}
.fc-body :deep(.chat-wrap) {
  height: 100% !important;
  min-height: 0;
  flex-direction: column;
  gap: 12px;
}
.fc-body :deep(.session-panel) { width: 100%; max-height: 116px; padding: 12px; flex-shrink: 0; }
.fc-body :deep(.chat-main) { flex: 1; height: auto; min-height: 0; border-radius: 12px; }
.fc-body :deep(.chat-toolbar) { display: none; }
.fc-body :deep(.msg-list) { padding: 14px; }
.fc-body :deep(.empty-tip) { margin: 12px auto; }
.fc-body :deep(.empty-tip h3) { font-size: 20px; }
.fc-body :deep(.input-bar) { padding: 12px; gap: 8px; flex-wrap: nowrap; }
.fc-body :deep(.send-button) { min-height: 74px; width: 56px; }

.fc-resize {
  position: absolute;
  right: 0;
  bottom: 0;
  width: 20px;
  height: 20px;
  cursor: nwse-resize;
}
.fc-resize::after {
  content: '';
  position: absolute;
  right: 4px;
  bottom: 4px;
  width: 9px;
  height: 9px;
  border-right: 2px solid var(--line-strong);
  border-bottom: 2px solid var(--line-strong);
  border-radius: 0 0 4px 0;
}
.fc-resize:hover::after {
  border-color: var(--accent);
}
</style>
