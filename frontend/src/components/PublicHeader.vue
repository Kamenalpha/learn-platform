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
             否则首页四项、其它页两项,一眼就看出是两套页头。
             这里保持一致的是**结构与导航项**;页头的材质随所处水层变(见 style 里的说明)。 -->
        <router-link to="/" :class="{ active: active === '/' }">首页</router-link>
        <router-link :to="{ path: '/', hash: '#features' }">平台模块</router-link>
        <router-link :to="{ path: '/', hash: '#path' }">学习路径</router-link>
        <router-link to="/news" :class="{ active: active === '/news' }">知识资讯</router-link>
        <router-link to="/explore" :class="{ active: active === '/explore' }">公开资源</router-link>
      </nav>

      <!-- 窄屏承载同样的目的地:五个导航项在 ~1000px 以下会被挤成两行(实测每项断成
           两字一行),比折叠更难看得多。与 MainLayout 的窄屏导航同一种做法。 -->
      <el-dropdown class="pub-nav-compact" trigger="click" @command="go">
        <el-button text class="pub-nav-compact-btn">
          <el-icon><Fold /></el-icon>
          <span>导航</span>
        </el-button>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item command="/">首页</el-dropdown-item>
            <el-dropdown-item :command="{ path: '/', hash: '#features' }">平台模块</el-dropdown-item>
            <el-dropdown-item :command="{ path: '/', hash: '#path' }">学习路径</el-dropdown-item>
            <el-dropdown-item command="/news">知识资讯</el-dropdown-item>
            <el-dropdown-item command="/explore">公开资源</el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>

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
import { Fold } from '@element-plus/icons-vue'
import { useUserStore } from '../store/user'

/**
 * 全站唯一的公开页页头。首页 / 知识资讯 / 公开资源 / 登录页共用。
 *
 * 设计约束的修正(2026-10-09,用户反馈后):
 *   需求原话是「这几个页面顶部UI会不同,这个肯定是要相同的」——那说的是**结构**:
 *   导航项与顺序、动作文案必须一致(此前首页四项、其它页两项,是两套页头)。
 *   但我当时把**材质**也做成了全站同一个浅色光带,结果是深海首页的深色水体上
 *   扣了一条特显眼的亮带(用户原话:「首页底下是深色,顶部是个特显眼的浅色,你会设计吗」)。
 *
 *   现在的做法:**结构与导航不变,材质跟着所处的水层走**。
 *   页头读作"你所在那层水的顶部",因此它天然与下面连成一体:
 *     海面(公开页)  → 白泡沫玻璃带(--water-glass 在该层是白色半透明)
 *     海底(工作台)  → 深色玻璃带
 *     深海(首页)    → 更暗的玻璃带
 *   实现上不写任何一层的硬编码色值,全部取自 styles.css 里按 data-water 切换的
 *   --water-glass* / --water-line / --on-water* 一组 token,所以新增水层不必改这里。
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
/* 全宽光带 + 内部限宽行:页头因此可以自带底衬,而不只是飘在页面背景上。
   底衬 = 本层水的高光面:水位越深,这条带越暗(白 α 越低),于是它与下面的水体
   是"同一种材料的上下两段",而不是两种撞色的东西拼在一起。 */
.pub-header {
  position: relative;
  z-index: 2;
  width: 100%;
  background: linear-gradient(180deg,
    var(--water-glass-2) 0%,
    var(--water-glass) 100%);
  backdrop-filter: blur(14px) saturate(125%);
  -webkit-backdrop-filter: blur(14px) saturate(125%);
  border-bottom: 1px solid var(--water-line);
  box-shadow: inset 0 1px 0 var(--water-hi);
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
.brand-name { font-weight: 700; font-size: 17px; color: var(--on-water); }

.pub-nav { display: flex; align-items: center; gap: 30px; }
.pub-nav a {
  font-size: 14px;
  color: var(--on-water-2);
  text-decoration: none;
  /* 不加 nowrap 时,导航项会被 flex 压窄后逐字断行——实测约 980px 宽度下
     每项断成"首/页""平台模/块"两行(比折叠成下拉难看得多) */
  white-space: nowrap;
  transition: color var(--dur) var(--ease-out-quart);
}
.pub-nav a:hover { color: var(--on-water-accent); }
.pub-nav a.active { color: var(--on-water-accent); font-weight: 600; }

.pub-actions { display: flex; align-items: center; gap: 10px; flex-shrink: 0; }
.pub-login { color: var(--on-water-2); }
.pub-login:hover { color: var(--on-water-accent); background: var(--water-glass-2); }

.pub-nav-compact { display: none; }
.pub-nav-compact-btn { color: var(--on-water-2); font-size: 14px; }
.pub-nav-compact-btn .el-icon { margin-right: 4px; }

/* 横向导航约需 1000px(品牌 + 五项 + 动作),不足时折叠为下拉而不是压窄换行 */
@media (max-width: 1040px) {
  .pub-nav { display: none; }
  .pub-nav-compact { display: block; }
}

@media (max-width: 900px) {
  .pub-header-inner { padding: 0 18px; }
  .brand-name { display: none; }
}
@media (max-width: 640px) {
  .pub-login { display: none; }
}
</style>