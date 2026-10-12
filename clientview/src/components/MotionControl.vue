<template>
  <el-dropdown trigger="click" @command="choose">
    <button class="motion-control" type="button" aria-label="动态效果设置">
      <el-icon><MagicStick /></el-icon><span>动效</span>
    </button>
    <template #dropdown>
      <el-dropdown-menu>
        <el-dropdown-item v-for="item in choices" :key="item.value" :command="item.value">
          {{ item.label }}{{ enabled === (item.value === 'on') ? ' ✓' : '' }}
        </el-dropdown-item>
      </el-dropdown-menu>
    </template>
  </el-dropdown>
</template>

<script setup>
import { onMounted, onBeforeUnmount, ref } from 'vue'
import { MagicStick } from '@element-plus/icons-vue'
import { motionEnabled, setMotionPreference } from '../utils/motionFx'

const enabled = ref(motionEnabled())
const choices = [
  { value: 'on', label: '开启动效' },
  { value: 'off', label: '关闭动效' }
]
const syncMotion = () => { enabled.value = motionEnabled() }
function choose(value) { setMotionPreference(value); syncMotion() }
onMounted(() => window.addEventListener('motionchange', syncMotion))
onBeforeUnmount(() => window.removeEventListener('motionchange', syncMotion))
</script>

<style scoped>
.motion-control { display: inline-flex; align-items: center; gap: 6px; padding: 8px; min-height: 36px; background: transparent; border: 0; border-radius: 8px; cursor: pointer; font-size: 12px; color: var(--on-water-2); }
.motion-control:hover { background: var(--water-glass); color: var(--on-water); }
@media (max-width: 600px) { .motion-control span { display: none; } }
</style>
