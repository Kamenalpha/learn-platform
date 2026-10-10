<template>
  <div class="shell">
    <a class="skip-link" href="#workspace-content">跳到学习内容</a>
    <header class="header">
      <div class="header-left">
        <router-link class="logo ui-fx" to="/" aria-label="学习平台首页">
          <span class="brand-mark">知</span>
          <span class="brand-name">学习平台</span>
        </router-link>
        <span class="header-divider" aria-hidden="true"></span>
        <span class="current-page">{{ router.currentRoute.value.meta.title || '学习空间' }}</span>
      </div>
      <div class="header-right">
      <MotionControl />
      <el-dropdown trigger="click" @command="onCommand">
        <button type="button" class="user-info" aria-label="用户菜单">
          <el-avatar :size="30" class="user-avatar">{{ userStore.userInfo?.nickname?.[0] || 'U' }}</el-avatar>
          <span class="user-name">{{ userStore.userInfo?.nickname || userStore.userInfo?.username }}</span>
          <span v-if="userStore.isAdmin" class="user-role">管理员</span>
          <el-icon><ArrowDown /></el-icon>
        </button>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item command="logout">退出登录</el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
      </div>
    </header>
    <aside class="sidebar">
      <nav class="module-nav" aria-label="学习模块">
        <section v-for="group in navGroups" :key="group.label" class="nav-group">
          <h2 class="sidebar-title">{{ group.label }}</h2>
          <router-link v-for="item in group.items" :key="item.path" :to="item.path"
            class="nav-link ui-fx" :class="{ active: router.currentRoute.value.path === item.path }"
            :aria-current="router.currentRoute.value.path === item.path ? 'page' : undefined">
            <el-icon><component :is="item.icon" /></el-icon>
            <span>{{ item.label }}</span>
          </router-link>
        </section>
      </nav>
    </aside>
    <el-main id="workspace-content" class="main" tabindex="-1">
      <div class="workspace-view"><router-view /></div>
    </el-main>
    <FloatingChat />
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import {
  Collection, Share, ChatDotRound, Calendar, EditPen, Timer, Briefcase,
  Reading, ChatLineRound, DataLine, Clock, DataAnalysis, Stamp, Cpu, Search, User,
  ArrowDown, ChatLineSquare, Files
} from '@element-plus/icons-vue'
import { useUserStore } from '../store/user'
import FloatingChat from '../components/FloatingChat.vue'
import MotionControl from '../components/MotionControl.vue'

const userStore = useUserStore()
const router = useRouter()

// 桌面与窄屏使用同一组真实入口，管理员菜单继续按权限展示。
const navGroups = computed(() => {
  const groups = [
    { label: '知识中心', items: [
      { path: '/kb', label: '我的知识库', icon: Collection },
      { path: '/graph', label: '知识图谱', icon: Share },
      { path: '/assistant', label: 'AI 助手', icon: ChatDotRound },
      { path: '/chat', label: '智能问答', icon: ChatLineSquare }
    ] },
    { label: '学习工具', items: [
      { path: '/plan', label: '学习计划', icon: Calendar },
      { path: '/exam', label: '出题模拟', icon: EditPen },
      { path: '/review', label: '复习中心', icon: Timer },
      { path: '/project', label: '项目辅导', icon: Briefcase }
    ] },
    { label: '发现与交流', items: [
      { path: '/news', label: '知识资讯', icon: Reading },
      { path: '/explore', label: '公开资源', icon: Files },
      { path: '/community', label: '社区', icon: ChatLineRound }
    ] },
    { label: '个人成长', items: [
      { path: '/analytics', label: '学习画像', icon: DataLine },
      { path: '/history', label: '学习历史', icon: Clock }
    ] }
  ]
  if (userStore.isAdmin) {
    groups.push({ label: '系统管理', items: [
      { path: '/admin/stats', label: '数据看板', icon: DataAnalysis },
      { path: '/admin/review', label: '内容审核', icon: Stamp },
      { path: '/admin/kb', label: '知识库管理', icon: Cpu },
      { path: '/admin/kb-debug', label: '检索测试', icon: Search },
      { path: '/admin/users', label: '用户管理', icon: User }
    ] })
  }
  return groups
})

const onCommand = (command) => {
  if (command === 'logout') {
    userStore.logout()
    router.push('/login')
  }
}
</script>

<style scoped>
.shell {
  position: relative;
  z-index: 1;
  display: grid;
  grid-template-columns: var(--sidebar-width) minmax(0, 1fr);
  grid-template-rows: 64px minmax(0, 1fr);
  height: 100dvh;
  min-width: 0;
}
.header {
  grid-column: 1 / -1;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  min-width: 0;
  padding: 0 28px;
  color: var(--on-water);
  border-bottom: 1px solid var(--water-line);
  background: var(--water-glass);
}
.header-left { display: flex; align-items: center; gap: 24px; min-width: 0; }
.logo { display: inline-flex; align-items: center; gap: 12px; flex-shrink: 0; color: var(--on-water); text-decoration: none; }
.brand-mark { width: 32px; height: 32px; display: grid; place-items: center; border: 1px solid var(--water-line); border-radius: 10px; font-size: 18px; color: var(--on-water-accent); }
.header-right { display: flex; align-items: center; gap: 16px; flex-shrink: 0; }
.brand-name { font-size: 19px; font-weight: 650; white-space: nowrap; letter-spacing: .03em; }
.header-divider { width: 1px; height: 22px; background: var(--water-line); flex-shrink: 0; }
.current-page { min-width: 0; overflow: hidden; white-space: nowrap; text-overflow: ellipsis; color: var(--on-water-2); font-size: 14px; }
.user-info {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 5px 8px;
  border: 0;
  border-radius: 12px;
  background: transparent;
  color: var(--on-water);
  font: inherit;
  cursor: pointer;
}
.user-info:hover { background: var(--water-glass-2); }
.user-avatar { color: var(--on-water); background: var(--water-glass-2); }
.user-name { max-width: 10em; overflow: hidden; white-space: nowrap; text-overflow: ellipsis; font-size: 14px; }
.user-role { color: var(--on-water-3); font-size: 12px; }
.sidebar { min-height: 0; padding: 18px 12px 24px; overflow-y: auto; scrollbar-width: thin; }
.module-nav { display: grid; gap: 16px; }
.sidebar-title { margin: 0 12px 7px; color: var(--on-water-3); font-size: 11px; font-weight: 500; letter-spacing: .08em; }
.nav-link {
  display: flex;
  align-items: center;
  gap: 12px;
  min-height: 39px;
  padding: 9px 12px;
  border: 1px solid transparent;
  border-radius: 10px;
  color: var(--on-water-2);
  text-decoration: none;
  white-space: nowrap;
  font-size: 14px;
  transition: background var(--dur) var(--ease-out-quart), color var(--dur) var(--ease-out-quart), border-color var(--dur) var(--ease-out-quart);
}
.nav-link .el-icon { font-size: 18px; flex-shrink: 0; }
.nav-link:hover { background: var(--water-glass); color: var(--on-water); }
.nav-link.active { background: var(--water-glass-2); border-color: var(--water-line); color: var(--on-water); font-weight: 600; }
.main { min-width: 0; min-height: 0; padding: 24px 28px 40px 12px; overflow: auto; background: transparent; }
.workspace-view { width: 100%; max-width: 1480px; min-height: 100%; margin: 0 auto; }
.skip-link { position: absolute; top: 8px; left: 20px; z-index: 4; padding: 10px 16px; background: var(--surface); color: var(--ink); border-radius: 8px; transform: translateY(-160%); }
.skip-link:focus { transform: none; }

@media (max-width: 900px) {
  .shell { grid-template-columns: minmax(0, 1fr); grid-template-rows: 64px auto minmax(0, 1fr); }
  .header { padding: 0 20px; }
  .header-left { gap: 16px; }
  .sidebar { padding: 0; overflow: hidden; border-bottom: 1px solid var(--water-line); }
  .module-nav { display: flex; gap: 6px; padding: 10px 16px; overflow-x: auto; scrollbar-width: thin; }
  .nav-group { display: contents; }
  .sidebar-title { display: none; }
  .nav-link { flex-shrink: 0; gap: 7px; min-height: 36px; padding: 8px 12px; font-size: 13px; }
  .nav-link .el-icon { font-size: 16px; }
  .main { padding: 20px 16px 36px; }
}
@media (max-width: 560px) {
  .header { gap: 8px; padding: 0 16px; }
  .header-left { gap: 12px; }
  .brand-name { display: none; }
  .user-name, .user-role { display: none; }
  .user-info { gap: 6px; padding: 4px; }
  .main { padding: 14px 12px 32px; }
}
</style>
