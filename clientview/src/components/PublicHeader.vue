<template>
  <header class="pub-header">
    <div class="pub-header-inner">
      <router-link to="/" class="pub-brand"><span class="brand-mark">知</span><span>学习平台</span></router-link>
      <nav class="pub-nav" aria-label="公开页面导航">
        <router-link to="/" :class="{ active: active === '/' }">首页</router-link>
        <router-link :to="{ path: '/', hash: '#features' }">平台模块</router-link>
        <router-link :to="{ path: '/', hash: '#path' }">学习路径</router-link>
        <router-link to="/news" :class="{ active: active === '/news' }">知识资讯</router-link>
        <router-link to="/explore" :class="{ active: active === '/explore' }">公开资源</router-link>
      </nav>
      <div class="pub-actions">
        <MotionControl />
        <router-link v-if="userStore.isLoggedIn" to="/kb" class="public-primary">进入学习空间</router-link>
        <template v-else>
          <router-link :to="{path:'/login',query:{tab:'login'}}" class="pub-login">登录</router-link>
          <router-link :to="{path:'/login',query:{tab:'register'}}" class="public-primary">免费注册</router-link>
        </template>
      </div>
    </div>
  </header>
</template>

<script setup>
import { useUserStore } from '../store/user'
import MotionControl from './MotionControl.vue'
defineProps({ active: { type: String, default: '' } })
const userStore = useUserStore()
</script>

<style scoped>
.pub-header { position: relative; z-index: 4; width: 100%; }
.pub-header-inner { max-width: 1480px; margin: auto; padding: 0 48px; min-height: 80px; display: flex; justify-content: space-between; align-items: center; gap: 24px; }
.pub-brand { display: flex; align-items: center; gap: 12px; flex-shrink: 0; color: var(--on-water); font-size: 18px; font-weight: 550; text-decoration: none; white-space: nowrap; }
.brand-mark { font-size: 32px; font-weight: 600; line-height: 1; color: #9bcced; }
.pub-nav { display: flex; gap: clamp(16px, 2vw, 30px); align-items: center; min-width: 0; }
.pub-nav a { position: relative; padding: 10px 0; font-size: 14px; white-space: nowrap; color: var(--on-water-2); text-decoration: none; }
.pub-nav a:hover, .pub-nav a.active { color: var(--on-water); }
.pub-nav a.active::after { content: ''; position: absolute; bottom: 1px; left: 0; right: 0; height: 2px; background: #a7d4f0; border-radius: 2px; }
.pub-actions { display: flex; align-items: center; gap: 18px; flex-shrink: 0; }
.pub-login { color: var(--on-water); text-decoration: none; font-size: 14px; }
.public-primary { padding: 10px 17px; border-radius: 12px; color: #12314a; background: linear-gradient(135deg,#b5def8,#8fc5e9); box-shadow: inset 0 1px 0 rgba(255,255,255,.45),0 4px 16px rgba(1,15,26,.13); text-decoration: none; font-size: 13px; font-weight: 600; white-space: nowrap; }
.public-primary:hover { background: #c0e4fb; }
@media (max-width: 1060px) { .pub-header-inner { padding: 0 28px; gap: 20px; } .pub-brand { font-size: 16px; } .pub-nav { gap: 16px; } .pub-actions { gap: 12px; } }
@media (max-width: 900px) {
  .pub-header-inner { display: grid; grid-template-columns: 1fr auto; min-height: auto; padding: 18px 24px 0; gap: 16px; }
  .pub-nav { grid-column: 1 / -1; grid-row: 2; width: 100%; justify-content: space-between; gap: 10px; border-bottom: 1px solid var(--water-line); padding-bottom: 10px; }
  .pub-actions { grid-column: 2; grid-row: 1; }
}
@media (max-width: 450px) { .pub-header-inner { padding: 16px 16px 0; gap: 12px; } .pub-brand { gap: 8px; font-size: 15px; } .brand-mark { font-size: 26px; } .pub-actions { gap: 9px; } .public-primary { padding: 8px 10px; font-size: 12px; } .pub-nav a { font-size: 12px; } .pub-login { font-size: 12px; } }
</style>