<template>
  <div class="route-progress" :class="state" aria-hidden="true"></div>
</template>

<script setup>
import { onBeforeUnmount, ref } from 'vue'
import { useRouter } from 'vue-router'

// 路由切换进度条：懒加载页面超过 80ms 才出现，快速切换不闪烁。
const router = useRouter()
const state = ref('')
let timer = 0
let doneTimer = 0

const start = () => {
  clearTimeout(timer); clearTimeout(doneTimer)
  timer = setTimeout(() => { state.value = 'is-loading' }, 80)
}
const done = () => {
  clearTimeout(timer)
  if (state.value !== 'is-loading') return
  state.value = 'is-done'
  doneTimer = setTimeout(() => { state.value = '' }, 600)
}
const offBefore = router.beforeEach(() => { start() })
const offAfter = router.afterEach(done)
const offError = router.onError(done)
onBeforeUnmount(() => { offBefore(); offAfter(); offError(); clearTimeout(timer); clearTimeout(doneTimer) })
</script>
