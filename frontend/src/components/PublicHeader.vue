<template>
  <header class="pub-header">
    <div class="pub-header-inner">
      <router-link to="/" class="pub-brand">
        <span class="brand-mark">智</span>
        <span class="brand-name">学习平台</span>
      </router-link>

      <nav class="pub-nav">
        <!-- 全站同一套导航:首页 / 平台模块 / 学习路径 / 知识资讯 / 公开资源。
             那两个锚点做成「回首页并定位到该章节」的真实目的地,而不是只在首页出现——
             否则首页四项、其它页两项,一眼就看出是两套页头。 -->
        <router-link to="/" :class="{ active: active === '/' }">首页</router-link>
        <router-link :to="{ path: '/', hash: '#features' }">平台模块</router-link>
        <router-link :to="{ path: '/', hash: '#path' }">学习路径</router-link>
        <router-link to="/news" :class="{ active: active === '/news' }">知识资讯</router-link>
        <router-link to="/explore" :class="{ active: active === '/explore' }">公开资源</router-link>
      </nav>

      <div class="pub-actions">
        <template v-if="userStore.isLoggedIn">
          <el-button type="primary" @click="go('/kb')">进入我的学习空间</el-button>
        </template>
        <template v-else>
          <el-button text class="pub-login" @click="go({ path: '/login', query: { tab: 'login' } })">登录</el-button>
          <el-button type="primary" @click="go({ path: '/login', query: { tab: 'register' } })">免费注册</el-button>
        </template>
      </div>
    </div>
  </header>
</template>

<script setup>
import { useRouter } from 'vue-router'
import { useUserStore } from '../store/user'

/**
 * 全站唯一的页头。首页 / 知识资讯 / 公开资源 / 登录页共用。
 *
 * 设计约束(需求原话:「这几个页面顶部UI会不同,这个肯定是要相同的」):
 * 页头在任何水深下**必须是同一个样子**。所以它不再有 tone 开关——
 * 那会让首页用浅字、其它页用深字,一眼就看出两套。改成自带底衬的
 * 「水面光带」:半透明浅色玻璃 + 发丝线,文字始终是墨色,
 * 因此沉在海底的首页与接近海面的公开页,顶部是同一块东西。
 *
 * 导航也**不再分页**:曾经用 showAnchors 让"平台模块/学习路径"只在首页出现,
 * 结果首页四项、其它页两项——同一站点的页头出现两套导航。现在全站同一套,
 * 那两个章节锚点做成「回首页 + 定位到该章节」的真实目的地,在哪一页点都有效。
 *
 * 主题上这一条也说得通:视口顶部本来就是水体里"更靠近海面"的位置,
 * 这条光带读作水面,而不是外挂的浏览器工具条。
 */
defineProps({
  // 当前路由路径,用于高亮
  active: { type: String, default: '' }
})

const router = useRouter()
const userStore = useUserStore()
const go = (target) => router.push(target)
</script>

<style scoped>
/* 全宽光带 + 内部限宽行:页头因此可以自带底衬,而不只是飘在页面背景上 */
.pub-header {
  position: relative;
  z-index: 2;
  width: 100%;
  background: linear-gradient(180deg,
    rgba(255, 255, 255, .88) 0%,
    rgba(255, 255, 255, .66) 100%);
  backdrop-filter: blur(12px) saturate(125%);
  border-bottom: 1px solid rgba(255, 255, 255, .55);
  box-shadow: 0 1px 0 rgba(16, 45, 58, .06), inset 0 1px 0 rgba(255, 255, 255, .9);
}

.pub-header-inner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  height: 64px;
  max-width: 1200px;
  margin: 0 auto;
  padding: 0 28px;
}

.pub-brand {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  text-decoration: none;
  flex-shrink: 0;
}
.brand-mark {
  width: 32px;
  height: 32px;
  display: grid;
  place-items: center;
  border-radius: 7px;
  background: var(--seal);
  color: #fff;
  font-weight: 700;
  font-size: 18px;
  box-shadow: inset 0 0 0 1.5px rgba(255, 255, 255, 0.28);
}
.brand-name { font-weight: 700; font-size: 17px; color: var(--paper); }

.pub-nav { display: flex; align-items: center; gap: 30px; }
.pub-nav a {
  font-size: 14px;
  color: var(--ink-2);
  text-decoration: none;
  transition: color var(--dur) var(--ease-out-quart);
}
.pub-nav a:hover { color: var(--accent-strong); }
.pub-nav a.active { color: var(--accent-strong); font-weight: 600; }

.pub-actions { display: flex; align-items: center; gap: 10px; flex-shrink: 0; }
.pub-login { color: var(--ink-2); }
.pub-login:hover { color: var(--accent-strong); background: var(--accent-wash); }

@media (max-width: 900px) {
  .pub-header-inner { padding: 0 18px; }
  .brand-name { display: none; }
}
@media (max-width: 640px) {
  .pub-nav { display: none; }
  .pub-login { display: none; }
}
</style>