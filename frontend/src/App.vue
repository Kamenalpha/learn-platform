<template>
  <WaterBackground />
  <div class="app-content"><router-view /></div>
  <CardTransition />
</template>

<script setup>
import WaterBackground from './components/WaterBackground.vue'
import CardTransition from './components/CardTransition.vue'
</script>
