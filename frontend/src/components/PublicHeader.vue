<template>
  <header class="pub-header">
    <div class="pub-header-inner">
      <router-link to="/" class="pub-brand">
        <span class="brand-mark">智</span>
        <span class="brand-name">学习平台</span>
      </router-link>

      <!-- 五个导航项必须**始终看得见**。中途曾为绕开"窄屏断行"把它们折叠成「导航」下拉,
           被明确否掉:「谁让你把顶部的菜单融合成导航的」——把菜单藏进下拉比断行更糟,
           因为导航是页面的门面,认得出比排得整齐重要。所以这里的做法是**压缩而不是隐藏**:
           收紧间距与字号、逐步让开路(先品牌名、再"登录"文本钮),让五项在任何常见宽度下都立得住。 -->
      <nav class="pub-nav">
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

.pub-nav {
  display: flex;
  align-items: center;
  gap: 30px;
  /* 允许收缩到内容宽,但**不许换行**(见下);收缩的优先级排在品牌名与文本按钮之后 */
  min-width: 0;
}
.pub-nav a {
  font-size: 14px;
  color: var(--on-water-2);
  text-decoration: none;
  /* 不加 nowrap 时,导航项会被 flex 压窄后逐字断行——实测约 660px 宽度下
     每项断成"首/页""平台模/块"两行。压缩间距/字号是对的,断行是错的。 */
  white-space: nowrap;
  transition: color var(--dur) var(--ease-out-quart);
}
.pub-nav a:hover { color: var(--on-water-accent); }
.pub-nav a.active { color: var(--on-water-accent); font-weight: 600; }

.pub-actions { display: flex; align-items: center; gap: 10px; flex-shrink: 0; }
.pub-login { color: var(--on-water-2); }
.pub-login:hover { color: var(--on-water-accent); background: var(--water-glass-2); }

/* —— 逐步让路,而不是藏起导航 ——
   宽度不够时按这个顺序放弃:品牌名 → "登录"文本钮(注册入口仍留着,登录页有页签互切)
   → 头部内边距。导航五项到 560px 仍在,再窄(真手机)才不得不让步。 */
@media (max-width: 1100px) {
  .pub-header-inner { gap: 14px; }
  .pub-nav { gap: 20px; }
  .pub-nav a { font-size: 13.5px; }
}
@media (max-width: 980px) {
  .brand-name { display: none; }
  .pub-nav { gap: 16px; }
}
@media (max-width: 760px) {
  .pub-login { display: none; }
  .pub-nav { gap: 13px; }
  .pub-nav a { font-size: 13px; }
}
@media (max-width: 560px) {
  .pub-header-inner { padding: 0 14px; }
  .pub-nav { gap: 10px; }
  .pub-nav a { font-size: 12.5px; }
}
@media (max-width: 420px) {
  /* 400px 上下:五项 + 注册钮已到极限,把"平台模块/学习路径"两个锚点收进首页,
     但**首页/知识资讯/公开资源三项仍留在页头**——导航还是导航,不是下拉。 */
  .pub-nav a:nth-child(2),
  .pub-nav a:nth-child(3) { display: none; }
  .pub-nav { gap: 12px; }
}
</style>