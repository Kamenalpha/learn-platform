<template>
  <WaterBackground />
  <RouteProgress />
  <div class="app-content">
    <!-- 学习空间内的子路由共用一个 key，由 MainLayout 自己负责模块间转场 -->
    <router-view v-slot="{ Component, route }">
      <transition name="route-fade">
        <component :is="Component" :key="route.matched.length > 1 ? 'workspace' : route.path" />
      </transition>
    </router-view>
  </div>
  <CardTransition />
</template>

<script setup>
import WaterBackground from './components/WaterBackground.vue'
import CardTransition from './components/CardTransition.vue'
import RouteProgress from './components/RouteProgress.vue'
</script>
