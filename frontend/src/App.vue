<template>
  <router-view />
</template>

<script setup>
// 页面转场不再由全局组件承担:登录成功的那一刻走 components/WaterFlush.vue 的
// 海水冲刷(波浪推进面 + 气泡迸发),其余跳转不做全局遮罩(brief 只要求登录这一处)。
</script>
