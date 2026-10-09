<template>
  <!-- 海底水体:工作台全部页面共用一层连续的水(路由决定水层,见 utils/water.js)。
       不放在 el-container 里,免得固定的场景层参与 flex 布局。 -->
  <WaterBackground />
  <el-container class="shell">
    <el-header class="header">
      <div class="header-left">
        <router-link class="logo" to="/">
          <span class="brand-mark">智</span>
          <span class="brand-name">学习平台</span>
        </router-link>
        <span class="header-divider" aria-hidden="true"></span>
        <nav class="top-nav">
          <el-menu
            mode="horizontal"
            :default-active="menuActive"
            router
            class="top-menu"
            :ellipsis="false"
          >
            <el-sub-menu index="knowledge">
              <template #title>知识中心</template>
              <el-menu-item index="/kb"><el-icon><Collection /></el-icon>我的知识库</el-menu-item>
              <el-menu-item index="/graph"><el-icon><Share /></el-icon>知识图谱</el-menu-item>
              <el-menu-item index="/assistant"><el-icon><ChatDotRound /></el-icon>AI 助手</el-menu-item>
            </el-sub-menu>
            <el-sub-menu index="tools">
              <template #title>学习工具</template>
              <el-menu-item index="/plan"><el-icon><Calendar /></el-icon>学习计划</el-menu-item>
              <el-menu-item index="/exam"><el-icon><EditPen /></el-icon>出题模拟</el-menu-item>
              <el-menu-item index="/review"><el-icon><Timer /></el-icon>复习中心</el-menu-item>
              <el-menu-item index="/project"><el-icon><Briefcase /></el-icon>项目辅导</el-menu-item>
            </el-sub-menu>
            <el-menu-item index="/news"><el-icon><Reading /></el-icon>知识资讯</el-menu-item>
            <el-menu-item index="/community"><el-icon><ChatLineRound /></el-icon>社区</el-menu-item>
            <el-sub-menu index="growth">
              <template #title>个人成长</template>
              <el-menu-item index="/analytics"><el-icon><DataLine /></el-icon>学习画像</el-menu-item>
              <el-menu-item index="/history"><el-icon><Clock /></el-icon>学习历史</el-menu-item>
            </el-sub-menu>
            <el-sub-menu v-if="userStore.isAdmin" index="admin">
              <template #title>系统管理</template>
              <el-menu-item index="/admin/stats"><el-icon><DataAnalysis /></el-icon>数据看板</el-menu-item>
              <el-menu-item index="/admin/review"><el-icon><Stamp /></el-icon>内容审核</el-menu-item>
              <el-menu-item index="/admin/kb"><el-icon><Cpu /></el-icon>知识库管理</el-menu-item>
              <el-menu-item index="/admin/kb-debug"><el-icon><Search /></el-icon>检索测试</el-menu-item>
              <el-menu-item index="/admin/users"><el-icon><User /></el-icon>用户管理</el-menu-item>
            </el-sub-menu>
          </el-menu>
        </nav>

        <!-- 窄屏导航:横向菜单在窄屏会被压成一条横向滚动条(320px 实测容器只剩 81px、
             内容 702px),改为单个下拉承载同样的目的地 -->
        <el-dropdown class="nav-compact" trigger="click" @command="go">
          <el-button text class="nav-compact-btn">
            <el-icon><Fold /></el-icon>
            <span>导航</span>
          </el-button>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item
                v-for="item in flatNav"
                :key="item.path"
                :command="item.path"
                :divided="item.divided"
              >
                <el-icon><component :is="item.icon" /></el-icon>{{ item.label }}
              </el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </div>
      <div class="header-right">
        <el-dropdown @command="onCommand">
          <span class="user-info">
            <el-avatar :size="30" class="user-avatar">{{ userStore.userInfo?.nickname?.[0] || 'U' }}</el-avatar>
            <span class="user-name">{{ userStore.userInfo?.nickname || userStore.userInfo?.username }}</span>
            <el-tag size="small" :type="userStore.isAdmin ? 'warning' : 'info'" effect="plain" round>
              {{ userStore.isAdmin ? '管理员' : '学习者' }}
            </el-tag>
          </span>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item command="logout">退出登录</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </div>
    </el-header>
    <el-main class="main">
      <router-view />
    </el-main>
    <FloatingChat />
  </el-container>
</template>

<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import {
  Collection, Share, ChatDotRound, Calendar, EditPen, Timer, Briefcase,
  Reading, ChatLineRound, DataLine, Clock, DataAnalysis, Stamp, Cpu, Search, User
} from '@element-plus/icons-vue'
import { useUserStore } from '../store/user'
import FloatingChat from '../components/FloatingChat.vue'
import WaterBackground from '../components/WaterBackground.vue'

const userStore = useUserStore()
const router = useRouter()

// 窄屏下拉导航的数据源:与上方横向菜单保持一致的目的地。
// 写成数据而不是再抄一遍菜单模板,避免两处日后不同步。
const flatNav = computed(() => {
  const groups = [
    [
      { path: '/kb', label: '我的知识库', icon: Collection },
      { path: '/graph', label: '知识图谱', icon: Share },
      { path: '/assistant', label: 'AI 助手', icon: ChatDotRound }
    ],
    [
      { path: '/plan', label: '学习计划', icon: Calendar },
      { path: '/exam', label: '出题模拟', icon: EditPen },
      { path: '/review', label: '复习中心', icon: Timer },
      { path: '/project', label: '项目辅导', icon: Briefcase }
    ],
    [
      { path: '/news', label: '知识资讯', icon: Reading },
      { path: '/community', label: '社区', icon: ChatLineRound }
    ],
    [
      { path: '/analytics', label: '学习画像', icon: DataLine },
      { path: '/history', label: '学习历史', icon: Clock }
    ]
  ]
  if (userStore.isAdmin) {
    groups.push([
      { path: '/admin/stats', label: '数据看板', icon: DataAnalysis },
      { path: '/admin/review', label: '内容审核', icon: Stamp },
      { path: '/admin/kb', label: '知识库管理', icon: Cpu },
      { path: '/admin/kb-debug', label: '检索测试', icon: Search },
      { path: '/admin/users', label: '用户管理', icon: User }
    ])
  }
  const out = []
  groups.forEach((group, gi) => {
    group.forEach((item, ii) => {
      out.push({ ...item, divided: gi > 0 && ii === 0 })
    })
  })
  return out
})

const go = (path) => router.push(path)

// 问答归属社区,进入 /chat 时高亮「社区」
const menuActive = computed(() =>
  String(router.currentRoute.value.path).startsWith('/chat') ? '/community' : router.currentRoute.value.path
)

const onCommand = (command) => {
  if (command === 'logout') {
    userStore.logout()
    router.push('/login')
  }
}
</script>

<style scoped>
.shell {
  height: 100%;
}

/* 页头 = 本层水的高光面。
   与公开页(components/PublicHeader.vue)是**同一套材质配方**:取本层的
   --water-glass* / --water-line / --on-water* 一组 token。
   工作台在海底(深水),所以这条带在这里是**深色玻璃**,而不是上一版的浅色光带
   ——上一版为了"页头全站一致"把材质也统一成浅色,结果在深色水体上扣了一条
   特显眼的亮带(用户反馈原话:「首页底下是深色,顶部是个特显眼的浅色」)。
   一致的是结构与导航;材质跟着水走,页头才与下面连成一体。 */
.header {
  position: relative;
  z-index: 2;
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: linear-gradient(180deg,
    var(--water-glass-2) 0%,
    var(--water-glass) 100%);
  backdrop-filter: blur(14px) saturate(125%);
  -webkit-backdrop-filter: blur(14px) saturate(125%);
  border-bottom: 1px solid var(--water-line);
  box-shadow: inset 0 1px 0 var(--water-hi);
  height: var(--header-height);
  padding: 0 20px;
  flex-shrink: 0;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 4px;
  min-width: 0;
}

.logo {
  display: flex;
  align-items: center;
  gap: 9px;
  height: 40px;
  padding: 0 8px;
  text-decoration: none;
  border-radius: var(--radius-ctl);
  transition: opacity .2s;
  flex-shrink: 0;
}
.logo:hover { opacity: .8; }

/* 品牌记号:朱砂印章 */
.brand-mark {
  width: 28px;
  height: 28px;
  display: grid;
  place-items: center;
  border-radius: 6px;
  background: var(--seal);
  color: #fff;
  font-weight: 700;
  font-size: 16px;
  box-shadow: inset 0 0 0 1.5px rgba(255, 255, 255, 0.28);
}
.brand-name {
  color: var(--on-water);
  font-weight: 700;
  font-size: 15px;
  white-space: nowrap;
}

.header-divider {
  width: 1px;
  height: 20px;
  background: var(--water-line);
  margin: 0 10px;
  flex-shrink: 0;
}

.top-nav {
  display: flex;
  align-items: center;
  /* 兜底:仅在 ≥1161px 才显示横向菜单,该宽度下内容(约 1150px)能放下。
     万一仍差几像素,允许横向滚动一点点,而不是把菜单压扁。 */
  overflow-x: auto;
  overflow-y: hidden;
}
.top-nav::-webkit-scrollbar { height: 4px; }
.top-nav::-webkit-scrollbar-thumb { background: var(--water-line); }

.top-menu {
  background: transparent;
  border-bottom: none !important;
  --el-menu-item-height: var(--header-height);
  /* 深色水层上,当前项的强调色必须换成亮青:--accent-strong 压在深青玻璃上几乎看不见 */
  --el-menu-active-color: var(--on-water-accent);
}
.top-menu :deep(.el-menu-item),
.top-menu :deep(.el-sub-menu__title) {
  color: var(--on-water-2);
  font-size: 14px;
  font-weight: 500;
  border-bottom: 2px solid transparent;
  transition: color .15s;
}
.top-menu :deep(.el-menu-item:hover),
.top-menu :deep(.el-sub-menu__title:hover) {
  color: var(--on-water-accent);
  background: transparent;
}
.top-menu :deep(.el-menu-item.is-active),
.top-menu :deep(.el-sub-menu.is-active > .el-sub-menu__title) {
  color: var(--on-water-accent);
  font-weight: 600;
  border-bottom-color: var(--on-water-accent);
}
.top-menu :deep(.el-sub-menu__icon-arrow) { color: var(--on-water-3); }

.header-right {
  display: flex;
  align-items: center;
  gap: 16px;
  flex-shrink: 0;
}
.user-info {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  outline: none;
  border-radius: 999px;
  padding: 3px 6px;
  transition: background .15s;
}
.user-info:hover { background: var(--water-glass-2); }
.user-avatar {
  background: var(--water-glass-2);
  color: var(--on-water);
  font-weight: 600;
}
.user-name {
  color: var(--on-water);
  font-size: 14px;
}
.user-info :deep(.el-tag) { border: none; }

/* 内容区浮在水体之上:水由 WaterBackground 画,这里只管把内容抬到它上面。
   padding 比原来大一些——留白让水体真的看得见,否则工作面铺满视口,
   "海底"就只剩四周一圈描边了。
   color 交给 --on-water:工作台里的文字几乎都在工作面上(工作面自己声明墨色),
   只有极少数直接压在水上的元素靠它兜底,免得深色水体上出现深色文字。 */
.main {
  position: relative;
  z-index: 1;
  padding: 30px 30px 46px;
  background: transparent;
  color: var(--on-water);
}

/* 窄屏导航切换:横向菜单约需 1150px(品牌 + 分隔 + 用户区 + 菜单本身),
   不足该宽度时改用下拉,避免被压成一条横向滚动条。 */
.nav-compact { display: none; }
.nav-compact-btn { color: var(--ink-2); font-size: 14px; }
.nav-compact-btn .el-icon { margin-right: 4px; }

@media (max-width: 1160px) {
  .top-nav { display: none; }
  .nav-compact { display: block; }
}

@media (max-width: 900px) {
  .brand-name { display: none; }
  .user-name { display: none; }
}
</style>
