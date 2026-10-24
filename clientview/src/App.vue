<template>
  <WaterBackground />
  <RouteProgress />
  <div class="app-content">
    <!-- 工作台共用实例；整页转场统一由路由控制器负责。 -->
    <router-view v-slot="{ Component, route }">
      <component :is="Component" :key="route.matched.length > 1 ? 'workspace' : route.path" />
    </router-view>
  </div>
  <CardTransition />
</template>

<script setup>
import WaterBackground from './components/WaterBackground.vue'
import CardTransition from './components/CardTransition.vue'
import RouteProgress from './components/RouteProgress.vue'
</script>
