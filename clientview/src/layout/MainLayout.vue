<template>
  <div class="shell">
    <a class="skip-link" href="#workspace-content">跳到学习内容</a>
    <header class="header">
      <div class="header-left">
        <router-link class="logo ui-fx" to="/" aria-label="学习平台首页">
          <span class="brand-mark" aria-hidden="true">知</span>
          <span class="brand-name">学习平台</span>
        </router-link>
        <span class="header-divider" aria-hidden="true"></span>
        <div class="page-location">
          <span class="current-group">{{ currentGroup }}</span>
          <span class="current-page">{{ router.currentRoute.value.meta.title || '学习空间' }}</span>
        </div>
      </div>
      <div class="header-right">
        <router-link to="/explore" class="header-discover">发现公开资源</router-link>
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
      <div class="sidebar-intro">
        <span class="space-symbol" aria-hidden="true"><el-icon><Collection /></el-icon></span>
        <div><strong>我的学习空间</strong><span>从一份资料开始</span></div>
      </div>
      <nav ref="navRef" class="module-nav" aria-label="学习模块">
        <span class="nav-indicator" :class="{ ready: indicator.ready }" :style="indicatorStyle" aria-hidden="true"></span>
        <section class="nav-group">
          <h2 class="sidebar-title">常用学习</h2>
          <router-link v-for="item in primaryLinks" :key="item.path" :to="item.path"
            class="nav-link ui-fx" :class="{ active: router.currentRoute.value.path === item.path }"
            :aria-current="router.currentRoute.value.path === item.path ? 'page' : undefined">
            <el-icon><component :is="item.icon" /></el-icon>
            <span>{{ item.label }}</span>
            <span class="nav-active-dot" aria-hidden="true"></span>
          </router-link>
        </section>
      </nav>
      <button type="button" class="all-tools" :class="{ active: moreActive }" :aria-expanded="toolsOpen" aria-haspopup="dialog" @click="toolsOpen = true">
        <el-icon><Grid /></el-icon><span>全部工具</span><el-icon><ArrowRight /></el-icon>
      </button>
      <div v-if="moreActive" class="sidebar-current">当前：{{ router.currentRoute.value.meta.title }}</div>
      <router-link to="/" class="sidebar-home"><span>回到首页</span><el-icon><TopRight /></el-icon></router-link>
    </aside>
    <el-main id="workspace-content" class="main" tabindex="-1">
      <div class="workspace-view">
        <router-view v-slot="{ Component, route }">
          <component :is="Component" :key="route.path" />
        </router-view>
      </div>
    </el-main>
    <nav class="mobile-nav" aria-label="常用学习导航">
      <router-link v-for="item in mobileLinks" :key="item.path" :to="item.path"
        :class="{ active: router.currentRoute.value.path === item.path }"
        :aria-current="router.currentRoute.value.path === item.path ? 'page' : undefined">
        <el-icon><component :is="item.icon" /></el-icon><span>{{ item.shortLabel }}</span>
      </router-link>
      <button type="button" :class="{ active: mobileMoreActive }" :aria-expanded="toolsOpen" aria-haspopup="dialog" @click="toolsOpen = true">
        <el-icon><Grid /></el-icon><span>更多</span>
      </button>
    </nav>
    <el-drawer v-model="toolsOpen" title="全部学习工具" size="min(420px, 100vw)" class="workspace-tools-drawer" append-to-body>
      <nav aria-label="全部学习工具" class="tools-list">
        <section v-for="group in navGroups" :key="group.label" class="tools-group">
          <h2>{{ group.label }}</h2>
          <router-link v-for="item in group.items" :key="item.path" :to="item.path"
            :class="{ active: router.currentRoute.value.path === item.path }"
            :aria-current="router.currentRoute.value.path === item.path ? 'page' : undefined"
            @click="toolsOpen = false">
            <el-icon><component :is="item.icon" /></el-icon><span>{{ item.label }}</span><el-icon><ArrowRight /></el-icon>
          </router-link>
        </section>
      </nav>
    </el-drawer>
    <FloatingChat />
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import {
  Collection, Share, ChatDotRound, Calendar, EditPen, Timer, Briefcase,
  Reading, ChatLineRound, DataLine, Clock, DataAnalysis, Stamp, Cpu, Search, User,
  ArrowDown, ArrowRight, Grid, ChatLineSquare, Files, TopRight
} from '@element-plus/icons-vue'
import { useUserStore } from '../store/user'
import FloatingChat from '../components/FloatingChat.vue'
import MotionControl from '../components/MotionControl.vue'

const userStore = useUserStore()
const router = useRouter()

const toolsOpen = ref(false)
// 全部入口只有这一份定义，常用导航和手机导航从中选取；管理入口按权限展示。
const navGroups = computed(() => {
  const groups = [
    { label: '知识中心', items: [
      { path: '/kb', label: '我的知识库', icon: Collection },
      { path: '/graph', label: '知识图谱', icon: Share },
      { path: '/assistant', label: '定制助手', icon: ChatDotRound },
      { path: '/chat', label: '知识问答', icon: ChatLineSquare }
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
const primaryLinks = computed(() => ['/kb', '/chat', '/exam', '/review', '/plan']
  .map(path => navGroups.value.flatMap(group => group.items).find(item => item.path === path)))
const mobileLinks = computed(() => ['/kb', '/chat', '/review'].map((path, index) => ({
  ...primaryLinks.value.find(item => item.path === path),
  shortLabel: ['知识库', '问答', '复习'][index]
})))
const moreActive = computed(() => !primaryLinks.value.some(item => item.path === router.currentRoute.value.path))
const mobileMoreActive = computed(() => !mobileLinks.value.some(item => item.path === router.currentRoute.value.path))
const currentGroup = computed(() => navGroups.value.find(group =>
  group.items.some(item => item.path === router.currentRoute.value.path)
)?.label || '学习空间')

// 桌面指示条随常用入口移动；手机固定四项，不横向隐藏功能。
const navRef = ref(null)
const indicator = reactive({ x: 0, y: 0, w: 0, h: 0, ready: false, visible: false })
const indicatorStyle = computed(() => ({
  width: indicator.w + 'px', height: indicator.h + 'px',
  transform: `translate(${indicator.x}px, ${indicator.y}px)`,
  opacity: indicator.visible ? 1 : 0
}))
function placeIndicator() {
  const nav = navRef.value
  const active = nav?.querySelector('.nav-link.active')
  if (!active) { indicator.visible = false; return }
  indicator.x = active.offsetLeft
  indicator.y = active.offsetTop
  indicator.w = active.offsetWidth
  indicator.h = active.offsetHeight
  indicator.visible = true
  if (!indicator.ready) requestAnimationFrame(() => { indicator.ready = true })
}
let resizeObserver = null
onMounted(() => {
  placeIndicator()
  if (typeof ResizeObserver !== 'undefined' && navRef.value) {
    resizeObserver = new ResizeObserver(placeIndicator)
    resizeObserver.observe(navRef.value)
  }
})
onBeforeUnmount(() => resizeObserver?.disconnect())
watch(() => [router.currentRoute.value.path, navGroups.value.length], () => nextTick(() => {
  placeIndicator()
}))

// 成功切换模块后复位内部工作区；query/hash 更新保留当前位置。
watch(() => router.currentRoute.value.path, () => {
  toolsOpen.value = false
  const main = document.getElementById('workspace-content')
  if (main) main.scrollTop = 0
}, { flush: 'post' })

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
  grid-template-columns: 224px minmax(0, 1fr);
  grid-template-rows: 76px minmax(0, 1fr);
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
  padding: 0 28px 0 22px;
  color: var(--on-water);
  border-bottom: 1px solid var(--water-line);
  background: rgba(8, 25, 40, .36);
}
.header-left { display: flex; align-items: center; gap: 28px; min-width: 0; }
.logo { display: inline-flex; align-items: center; gap: 11px; min-height: 44px; flex-shrink: 0; color: var(--on-water); text-decoration: none; }
.brand-mark { width: 38px; height: 38px; display: grid; place-items: center; border: 1px solid var(--water-line); border-radius: 12px 12px 12px 4px; background: var(--water-glass); box-shadow: inset 0 1px 0 var(--water-hi); font-size: 23px; color: var(--on-water-accent); }
.header-right { display: flex; align-items: center; gap: 14px; flex-shrink: 0; }
.header-right :deep(.motion-control) { min-width: 44px; min-height: 44px; justify-content: center; }
.brand-name { font-size: 17px; font-weight: 650; white-space: nowrap; letter-spacing: .04em; }
.header-divider { width: 1px; height: 28px; background: var(--water-line); flex-shrink: 0; }
.page-location { display: flex; align-items: center; gap: 12px; min-width: 0; }
.current-group { color: var(--on-water-3); font-size: 12px; white-space: nowrap; }
.current-group::after { content: '/'; margin-left: 12px; color: var(--water-line); }
.current-page { min-width: 0; overflow: hidden; white-space: nowrap; text-overflow: ellipsis; color: var(--on-water); font-size: 14px; }
.header-discover { display: inline-flex; align-items: center; min-height: 44px; padding: 8px; border-radius: 8px; color: var(--on-water-2); font-size: 13px; text-decoration: none; white-space: nowrap; }
.header-discover:hover { color: var(--on-water); background: var(--water-glass); }
.user-info {
  display: flex;
  align-items: center;
  gap: 10px;
  min-height: 44px;
  padding: 6px 10px 6px 6px;
  border: 1px solid var(--water-line);
  border-radius: 12px;
  background: transparent;
  color: var(--on-water);
  font: inherit;
  cursor: pointer;
}
.user-info:hover { background: var(--water-glass); border-color: var(--on-water-3); }
.user-avatar { color: var(--deep-ink); background: var(--deep-surface-light); font-size: 13px; font-weight: 600; }
.user-name { max-width: 10em; overflow: hidden; white-space: nowrap; text-overflow: ellipsis; font-size: 14px; }
.user-role { color: var(--on-water-3); font-size: 12px; }
.sidebar { min-height: 0; padding: 22px 14px 20px; overflow-y: auto; scrollbar-width: thin; background: rgba(8, 25, 40, .17); }
.sidebar-intro { display: flex; align-items: center; gap: 10px; margin: 0 4px 26px; padding: 12px 8px; }
.space-symbol { display: grid; place-items: center; width: 34px; height: 38px; flex-shrink: 0; color: var(--on-water-accent); border: 1px solid var(--water-line); border-radius: 8px; font-size: 19px; }
.sidebar-intro > div { display: grid; gap: 6px; }
.sidebar-intro strong { font-size: 14px; font-weight: 600; color: var(--on-water); }
.sidebar-intro div > span { font-size: 12px; color: var(--on-water-3); }
.module-nav { position: relative; display: grid; gap: 24px; }
.nav-indicator {
  position: absolute; top: 0; left: 0; z-index: 0; pointer-events: none;
  border: 1px solid var(--water-line); border-radius: 10px;
  background: var(--water-glass-2); box-shadow: inset 0 1px 0 var(--water-hi);
}
html.fx-on .nav-indicator.ready { transition: transform .36s var(--ease-out-quart), width .36s var(--ease-out-quart), height .36s var(--ease-out-quart), opacity .2s; }
.sidebar-title { margin: 0 12px 8px; color: var(--on-water-3); font-size: 12px; font-weight: 500; letter-spacing: .04em; }
.nav-link {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  gap: 12px;
  min-height: 44px;
  padding: 11px 12px;
  border: 1px solid transparent;
  border-radius: 10px;
  color: var(--on-water-2);
  text-decoration: none;
  white-space: nowrap;
  font-size: 14px;
}
.nav-link .el-icon { font-size: 18px; flex-shrink: 0; }
.nav-active-dot { width: 5px; height: 5px; margin-left: auto; border-radius: 50%; background: var(--on-water-accent); opacity: 0; transform: scale(.4); }
.nav-link.active .nav-active-dot { opacity: 1; transform: scale(1); }
.nav-link:hover { background: var(--water-glass); color: var(--on-water); }
.nav-link.active { color: var(--on-water); font-weight: 600; }
.nav-link.active:hover { background: transparent; }
.sidebar-home { display: flex; align-items: center; justify-content: space-between; min-height: 44px; margin-top: 28px; padding: 12px; border-top: 1px solid var(--water-line); color: var(--on-water-3); font-size: 13px; text-decoration: none; }
.sidebar-home:hover { color: var(--on-water); }
.main {
  min-width: 0; min-height: 0; padding: 32px 36px 48px; overflow: auto;
  background: #edf3f6; color: var(--ink); border-radius: 24px 0 0 0;
  --on-water: #183447; --on-water-2: #425f72; --on-water-3: #526b80;
  --on-water-accent: #2b6182; --water-line: #cedee7;
  --water-glass: #e1ecf2; --water-glass-2: #d5e6ef;
  --empty-text: var(--ink-3);
}
.workspace-view { position: relative; width: 100%; max-width: 1480px; min-height: 100%; margin: 0 auto; }
.all-tools { display: flex; align-items: center; gap: 12px; width: 100%; min-height: 46px; margin-top: 24px; padding: 11px 12px; border: 1px solid var(--water-line); border-radius: 10px; background: transparent; color: var(--on-water-2); font: inherit; font-size: 14px; text-align: left; cursor: pointer; }
.all-tools > span { flex: 1; }.all-tools > .el-icon { font-size: 18px; }
.all-tools:hover,.all-tools.active { color: var(--on-water); background: var(--water-glass); }
.sidebar-current { padding: 12px; color: var(--on-water-3); font-size: 12px; line-height: 1.6; }
.mobile-nav { display: none; }
.tools-list { display: grid; gap: 24px; }.tools-group h2 { margin: 0 0 10px; color: var(--ink-3); font-size: 13px; font-weight: 500; }
.tools-group a { display: flex; align-items: center; gap: 12px; padding: 13px 12px; min-height: 48px; border-radius: 10px; color: var(--ink); text-decoration: none; font-size: 15px; }
.tools-group a > span { flex: 1; }.tools-group a > .el-icon { font-size: 18px; color: var(--ink-3); }
.tools-group a:hover { background: var(--surface-2); }.tools-group a.active { background: #dcebf3; color: var(--accent-strong); font-weight: 600; }
.skip-link { position: absolute; top: 8px; left: 20px; z-index: 4; padding: 10px 16px; background: var(--surface); color: var(--ink); border-radius: 8px; transform: translateY(-160%); }
.skip-link:focus { transform: none; }
.nav-link:focus-visible, .logo:focus-visible, .user-info:focus-visible, .header-discover:focus-visible, .sidebar-home:focus-visible, .all-tools:focus-visible { outline: 2px solid var(--on-water-accent); outline-offset: 2px; }
html.fx-on .nav-link, html.fx-on .nav-link .el-icon, html.fx-on .nav-active-dot, html.fx-on .user-info, html.fx-on .header-discover, html.fx-on .brand-mark, html.fx-on .sidebar-home { transition: transform .25s var(--ease-out-quart), opacity .2s, background .2s, color .2s, border-color .2s; }
html.fx-on .nav-link:hover .el-icon { transform: translateX(2px); }
html.fx-on .nav-link:active { transform: scale(.98); }
html.fx-on .logo:hover .brand-mark { transform: rotate(-5deg); }
html.fx-on .user-info:active { transform: scale(.98); }

@media (max-width: 900px) {
  .shell { grid-template-columns: minmax(0, 1fr); grid-template-rows: 70px minmax(0, 1fr) auto; }
  .header { padding: 0 20px; }
  .header-left { gap: 16px; }
  .header-right { gap: 8px; }
  .header-discover, .current-group { display: none; }
  .sidebar { display: none; }
  .main { padding: 24px 20px 32px; border-radius: 20px 20px 0 0; }
  .mobile-nav { display: grid; grid-template-columns: repeat(4,minmax(0,1fr)); padding: 5px 8px max(5px,env(safe-area-inset-bottom)); border-top: 1px solid #d2e1ea; background: #f6fafc; }
  .mobile-nav a,.mobile-nav button { display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 5px; min-height: 56px; padding: 6px 4px; border: 0; border-radius: 10px; color: #526b80; background: transparent; text-decoration: none; font: inherit; font-size: 12px; cursor: pointer; }
  .mobile-nav .el-icon { font-size: 21px; }
  .mobile-nav .active { background: #e0edf4; color: #235a78; font-weight: 600; }
  .mobile-nav :focus-visible { outline: 2px solid #2b6182; outline-offset: -2px; }
}
@media (max-width: 560px) {
  .header { gap: 8px; padding: 0 16px; }
  .header-left { gap: 12px; }
  .brand-name { display: none; }
  .header-divider { display: none; }
  .user-name, .user-role { display: none; }
  .user-info { gap: 6px; padding: 5px; }
  .main { padding: 22px 16px 28px; }
}
</style>
