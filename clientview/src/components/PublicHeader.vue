<template>
  <header class="pub-header">
    <div class="pub-header-inner">
      <router-link to="/" class="pub-brand" aria-label="学习平台首页">
        <span class="brand-mark" aria-hidden="true">知</span>
        <span class="brand-copy"><strong>学习平台</strong><span>让知识成为自己的</span></span>
      </router-link>
      <nav class="pub-nav" aria-label="公开页面导航">
        <router-link v-for="item in links" :key="item.label" :to="item.to"
          :class="{ active: isActive(item) }" :aria-current="isActive(item) ? (item.hash ? 'location' : 'page') : undefined">
          {{ item.label }}
        </router-link>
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
import { useRoute } from 'vue-router'
import MotionControl from './MotionControl.vue'
const props = defineProps({ active: { type: String, default: '' } })
const userStore = useUserStore()
const route = useRoute()
const links = [
  { label: '首页', to: '/', path: '/' },
  { label: '学习路径', to: { path: '/', hash: '#path' }, path: '/', hash: '#path' },
  { label: '平台模块', to: { path: '/', hash: '#features' }, path: '/', hash: '#features' },
  { label: '知识资讯', to: '/news', path: '/news' },
  { label: '公开资源', to: '/explore', path: '/explore' }
]
const isActive = (item) => (props.active || route.path) === item.path && (route.hash || '') === (item.hash || '')
</script>

<style scoped>
.pub-header { position: relative; z-index: 4; width: 100%; }
.pub-header-inner { max-width: 1480px; min-height: 104px; margin: auto; padding: 0 48px; display: flex; align-items: center; justify-content: space-between; gap: 28px; }
.pub-brand { display: inline-flex; align-items: center; gap: 12px; min-height: 44px; flex-shrink: 0; color: var(--on-water); text-decoration: none; white-space: nowrap; }
.brand-mark { display: grid; place-items: center; width: 42px; height: 42px; border: 1px solid var(--water-line); border-radius: 13px 13px 13px 4px; background: var(--water-glass); color: var(--on-water-accent); font-size: 25px; font-weight: 600; line-height: 1; box-shadow: inset 0 1px 0 var(--water-hi); }
.brand-copy { display: grid; gap: 4px; }
.brand-copy strong { font-size: 17px; font-weight: 650; letter-spacing: .05em; }
.brand-copy > span { color: var(--on-water-3); font-size: 12px; letter-spacing: .03em; }
.pub-nav { display: flex; align-items: center; min-width: 0; gap: clamp(6px, 1.2vw, 20px); }
.pub-nav a { position: relative; display: inline-flex; align-items: center; justify-content: center; min-width: 44px; min-height: 44px; padding: 10px 8px; border-radius: 8px; color: var(--on-water-2); font-size: 14px; text-decoration: none; white-space: nowrap; }
.pub-nav a::after { content: ''; position: absolute; bottom: 1px; left: 10px; right: 10px; height: 2px; border-radius: 2px; background: var(--on-water-accent); transform: scaleX(0); transform-origin: left; }
.pub-nav a:hover, .pub-nav a.active { color: var(--on-water); }
.pub-nav a:hover { background: var(--water-glass); }
.pub-nav a.active::after { transform: scaleX(1); }
.pub-actions { display: flex; align-items: center; gap: 12px; flex-shrink: 0; }
.pub-actions :deep(.motion-control) { min-width: 44px; min-height: 44px; justify-content: center; }
.pub-login { display: inline-flex; align-items: center; justify-content: center; min-width: 44px; min-height: 44px; border-radius: 10px; color: var(--on-water-2); text-decoration: none; font-size: 14px; }
.pub-login:hover { color: var(--on-water); background: var(--water-glass); }
.public-primary { display: inline-flex; align-items: center; justify-content: center; min-height: 44px; padding: 10px 19px; border: 1px solid rgba(220,240,252,.35); border-radius: 11px; color: var(--deep-ink); background: var(--deep-surface-light); box-shadow: inset 0 1px 0 rgba(255,255,255,.35); text-decoration: none; font-size: 14px; font-weight: 650; white-space: nowrap; }
.public-primary:hover { background: #d7edfc; }
.pub-brand:focus-visible, .pub-nav a:focus-visible, .pub-login:focus-visible, .public-primary:focus-visible { outline: 2px solid var(--on-water-accent); outline-offset: 3px; }
html.fx-on .pub-brand .brand-mark, html.fx-on .pub-nav a, html.fx-on .pub-nav a::after, html.fx-on .pub-login, html.fx-on .public-primary { transition: transform .25s var(--ease-out-quart), color .2s, background .2s, box-shadow .25s; }
html.fx-on .pub-brand:hover .brand-mark { transform: rotate(-5deg); }
html.fx-on .public-primary:hover { transform: translateY(-2px); box-shadow: 0 8px 24px rgba(1,15,26,.18); }
html.fx-on .public-primary:active, html.fx-on .pub-nav a:active { transform: translateY(1px); }
@media (max-width: 1180px) {
  .pub-header-inner { padding-inline: 28px; gap: 16px; }
  .brand-copy > span { display: none; }
  .pub-nav { gap: 5px; }
  .pub-actions { gap: 6px; }
}
@media (max-width: 1000px) {
  .pub-header-inner { display: grid; grid-template-columns: minmax(0, 1fr) auto; min-height: auto; padding: 20px 28px 0; gap: 14px 12px; }
  .pub-nav { grid-column: 1 / -1; grid-row: 2; width: 100%; gap: clamp(6px, 3vw, 26px); overflow-x: auto; padding: 0 2px 10px; border-bottom: 1px solid var(--water-line); scrollbar-width: thin; }
  .pub-nav a { flex-shrink: 0; }
  .pub-actions { grid-column: 2; grid-row: 1; }
}
@media (max-width: 560px) {
  .pub-header-inner { padding: 16px 20px 0; gap: 12px 8px; }
  .pub-brand { gap: 9px; }
  .brand-mark { width: 38px; height: 38px; font-size: 23px; }
  .brand-copy strong { font-size: 16px; letter-spacing: 0; }
  .pub-actions { gap: 2px; }
  .public-primary { padding-inline: 12px; font-size: 13px; }
  .pub-nav { gap: 9px; }
}
@media (max-width: 370px) {
  .pub-header-inner { padding-inline: 14px; }
  .pub-brand { gap: 6px; }
  .brand-copy strong { font-size: 14px; }
  .public-primary { padding-inline: 8px; font-size: 12px; }
  .pub-login { font-size: 13px; }
}
</style>
