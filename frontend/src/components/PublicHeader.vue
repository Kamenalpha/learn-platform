<template>
  <header class="pub-header" :class="tone === 'deep' ? 'is-deep' : 'is-light'">
    <router-link to="/" class="pub-brand">
      <span class="brand-mark">智</span>
      <span class="brand-name">学习平台</span>
    </router-link>

    <nav class="pub-nav">
      <!-- 锚点项只在首页有意义(它们指向页内章节),故由 showAnchors 控制 -->
      <template v-if="showAnchors">
        <a href="#features">平台模块</a>
        <a href="#path">学习路径</a>
      </template>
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
  </header>
</template>

<script setup>
import { useRouter } from 'vue-router'
import { useUserStore } from '../store/user'

/**
 * 公开页面(首页/知识资讯/公开资源)共用的顶栏。
 *
 * 此前三个页面各写了一套:导航项不同(首页是 平台模块/学习路径/知识资讯/公开资源,
 * 资讯页是 公开资源/知识资讯,资源页是 知识资讯/公开资源)、顺序不同、
 * 动作文案也不同(登录/免费注册 vs 登录以解锁完整功能)。同一站点的对外门面
 * 出现三套导航,是最容易被一眼看出的"不是同一个产品"。
 *
 * 现在导航只有一处定义;首页额外多两个页内锚点(由 showAnchors 控制)。
 * 动作文案也统一为一种说法,不再每页换词。
 */
defineProps({
  // 'deep' 用于深海首页(浅色文字),'light' 用于浅海的资讯/资源页(墨色文字)
  tone: { type: String, default: 'light' },
  // 首页才需要"平台模块/学习路径"这两个页内锚点
  showAnchors: { type: Boolean, default: false },
  // 当前路由路径,用于高亮
  active: { type: String, default: '' }
})

const router = useRouter()
const userStore = useUserStore()
const go = (target) => router.push(target)
</script>

<style scoped>
.pub-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  height: 64px;
  /* width: 100% 不可省:知识资讯页的 .news-page 是 flex 列容器,
     在列方向的交叉轴上 margin:auto 会让该项收缩到内容宽再居中
     (而不是拉伸占满),顶栏就会缩成一坨挤在页面中间。 */
  width: 100%;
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
.brand-name { font-weight: 700; font-size: 17px; }

.pub-nav { display: flex; align-items: center; gap: 30px; }
.pub-nav a { font-size: 14px; text-decoration: none; transition: color var(--dur) var(--ease-out-quart); }

.pub-actions { display: flex; align-items: center; gap: 10px; flex-shrink: 0; }

/* —— 浅海(资讯/公开资源) —— */
.is-light .brand-name { color: var(--paper); }
.is-light .pub-nav a { color: var(--ink-2); }
.is-light .pub-nav a:hover { color: var(--accent-strong); }
.is-light .pub-nav a.active { color: var(--accent-strong); font-weight: 600; }
.is-light .pub-login { color: var(--ink-2); }
.is-light .pub-login:hover { color: var(--accent-strong); background: var(--accent-wash); }

/* —— 深海(首页) —— */
.is-deep .brand-name { color: var(--deep-text); }
.is-deep .pub-nav a { color: var(--deep-text-2); }
.is-deep .pub-nav a:hover { color: var(--deep-glow); }
.is-deep .pub-login { color: var(--deep-text-2); }
.is-deep .pub-login:hover { color: var(--deep-glow); background: var(--deep-surface); }
.is-deep :deep(.el-button--primary) {
  background: var(--deep-glow);
  border-color: transparent;
  color: var(--deep-ink);
  font-weight: 600;
}
.is-deep :deep(.el-button--primary:hover),
.is-deep :deep(.el-button--primary:focus-visible) {
  background: #86e6eb;
  border-color: transparent;
  color: var(--deep-ink);
}

@media (max-width: 900px) {
  .pub-header { padding: 0 18px; }
  .brand-name { display: none; }
}
@media (max-width: 640px) {
  .pub-nav { display: none; }
  .pub-login { display: none; }
}
</style>