<template>
  <router-view />
  <!-- 水深过场:整站是一根水柱,页面处在不同深度,深度变化由这段动画衔接 -->
  <WaterTransition />
</template>

<script setup>
import WaterTransition from './components/WaterTransition.vue'
</script>