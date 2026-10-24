<template>
  <div class="home-page">
    <PublicHeader active="/" />
    <main class="home-content" data-page-surface>
      <section class="home-hero" aria-labelledby="home-title">
        <div class="hero-copy">
          <p class="hero-intro">留一点好奇，给每一天的学习。</p>
          <h1 id="home-title">把每一次学习，<br>沉淀成自己的知识。</h1>
          <p class="hero-description">让教材有条理，让问题有依据。<br>从阅读到练习，在这里走完属于你的学习路径。</p>
          <div class="hero-actions">
            <RouterLink class="hero-primary" :to="primaryAction.to">{{ primaryAction.label }} <el-icon><TopRight /></el-icon></RouterLink>
            <RouterLink class="hero-secondary" to="/#path">了解学习路线</RouterLink>
          </div>
          <p class="guest-note"><span aria-hidden="true"></span>公开课程与知识资讯，无需登录即可阅读</p>
        </div>
        <HeroShowcase />
      </section>

      <section id="path" class="learning-flow" aria-labelledby="path-title">
        <div class="flow-copy"><h2 id="path-title">学习不是停在<br>“看过了”。</h2><p>给零散的知识一条路径，<br>也给每一次进步一个落点。</p>
          <div class="flow-steps" aria-label="查看学习步骤">
            <button v-for="(step, index) in steps" :key="step.title" type="button" :aria-pressed="activeStep === index"
              :class="{ current: activeStep === index }" @click="activeStep = index"><span>{{ index + 1 }}</span><div><strong>{{ step.title }}</strong><small>{{ step.subtitle }}</small></div><el-icon><ArrowRight /></el-icon></button>
          </div>
        </div>
        <div class="flow-preview">
          <Transition name="flow-panel" mode="out-in">
            <div :key="activeStep" class="flow-panel">
              <div class="flow-panel-top"><span>{{ steps[activeStep].caption }}</span><span>流程预览</span></div>
              <div v-if="activeStep === 0" class="organize-preview">
                <div class="folder-heading"><el-icon><FolderOpened /></el-icon><div><strong>你的课程资料</strong><span>同一门课程，有序归在一起</span></div></div>
                <div v-for="(file, index) in sampleFiles" :key="file.name" class="file-row" :style="{ '--row': index }"><span class="file-type">{{ file.type }}</span><div><strong>{{ file.name }}</strong><span>{{ file.note }}</span></div><el-icon><Check /></el-icon></div>
              </div>
              <div v-else-if="activeStep === 1" class="answer-preview">
                <p class="sample-question">这个结论，能回到教材里再看一遍吗？</p>
                <div class="sample-answer"><span class="answer-symbol">知</span><p>点击回答中的引用编号，就能查看对应的资料片段与原文位置。<button type="button" class="sample-cite" :aria-expanded="citationOpen" @click="citationOpen = !citationOpen">[1]</button></p></div>
                <Transition name="source-expand"><div v-if="citationOpen" class="source-example"><strong>引用来源示意</strong><p>正式问答中，这里展示你的教材名称、原文片段和可用页码。</p></div></Transition>
                <p v-if="!citationOpen" class="preview-hint">试着点一下 [1]，展开来源说明。</p>
              </div>
              <div v-else class="review-preview">
                <div class="review-heading"><el-icon><Reading /></el-icon><h3>把“还不熟”变成下一步</h3></div>
                <div class="review-path"><span>完成练习</span><i></i><span>查看解析</span><i></i><span>复习错题</span></div>
                <p>保留每一次作答，回到薄弱的知识点，按复习安排再次巩固。</p>
              </div>
              <div class="flow-panel-bottom"><p>{{ steps[activeStep].description }}</p><RouterLink :to="steps[activeStep].to">{{ steps[activeStep].action }} <el-icon><TopRight /></el-icon></RouterLink></div>
            </div>
          </Transition>
        </div>
      </section>
      <section id="features" class="feature-section" aria-labelledby="features-title">
        <div class="section-heading">
          <div><h2 id="features-title">今天，想从哪里开始？</h2><p>选择此刻的学习目标，让下一步更清晰。</p></div>
          <div class="intent-filters" aria-label="按学习目标筛选模块">
            <button v-for="goal in goals" :key="goal.id" type="button" :aria-pressed="activeGoal === goal.id"
              :class="{ active: activeGoal === goal.id }" @click="activeGoal = goal.id">{{ goal.label }}</button>
          </div>
        </div>
        <TransitionGroup id="module-tools" name="module-list" tag="div" class="module-grid">
          <RouterLink v-for="item in visibleModules" :key="item.to" :to="item.to"
            class="module-entry" :class="item.tone" data-card-link>
            <span class="entry-icon"><el-icon><component :is="item.icon" /></el-icon></span>
            <div class="entry-copy"><h3 data-card-title>{{ item.title }}</h3><p>{{ item.description }}</p><span class="entry-detail">{{ item.detail }}</span></div>
            <span class="entry-open" aria-hidden="true"><el-icon><TopRight /></el-icon></span>
          </RouterLink>
        </TransitionGroup>
        <div class="module-summary">
          <p class="module-count" aria-live="polite">{{ moduleSummary }}</p>
          <button v-if="canExpandModules" class="module-more" type="button" aria-controls="module-tools"
            :aria-expanded="modulesExpanded" @click="modulesExpanded = !modulesExpanded">{{ modulesExpanded ? '收起工具' : `查看全部 ${filteredModules.length} 个工具` }} <el-icon :class="{ expanded: modulesExpanded }"><ArrowDown /></el-icon></button>
        </div>
      </section>
      <section class="public-entry" aria-label="公开学习内容"><div><h2>还没准备好自己的教材？</h2><p>从公开资源与每日知识资讯开始，找到下一个感兴趣的问题。</p></div><div><RouterLink to="/explore">浏览公开资源 <el-icon><TopRight /></el-icon></RouterLink><RouterLink to="/news">阅读知识资讯 <el-icon><TopRight /></el-icon></RouterLink></div></section>
    </main>
    <footer class="home-footer"><RouterLink to="/" class="footer-brand">知 <span>学习平台</span></RouterLink><p>让知识有来处，让学习有回响。</p><span>教材整理 · 有据问答 · 练习复盘</span></footer>
  </div>
</template>

<script setup>
import { computed, ref, watch, onMounted, onBeforeUnmount } from 'vue'
import { Document, ChatLineSquare, Calendar, EditPen, Reading, Connection, FolderOpened, Check, TopRight, ArrowRight, ArrowDown, DataAnalysis, ChatDotRound } from '@element-plus/icons-vue'
import PublicHeader from '../components/PublicHeader.vue'
import HeroShowcase from '../components/HeroShowcase.vue'
import { useUserStore } from '../store/user'

const activeGoal = ref('all'), activeStep = ref(0), citationOpen = ref(false)
const user = useUserStore()
const primaryAction = computed(() => user.isLoggedIn
  ? { to: '/kb', label: '进入学习空间' }
  : { to: '/explore', label: '探索公开课程' })
const isMobile = ref(false), modulesExpanded = ref(false)
let mobileQuery
function updateMobile() { isMobile.value = mobileQuery.matches }
onMounted(() => {
  mobileQuery = window.matchMedia('(max-width: 600px)')
  updateMobile()
  mobileQuery.addEventListener('change', updateMobile)
})
onBeforeUnmount(() => mobileQuery?.removeEventListener('change', updateMobile))
watch(activeGoal, () => { modulesExpanded.value = false })
const goals = [{ id: 'all', label: '全部工具' }, { id: 'learn', label: '整理与理解' }, { id: 'practice', label: '练习与复盘' }, { id: 'connect', label: '规划与交流' }]
const modules = [
  { to: '/kb', icon: Document, title: '我的知识库', description: '把教材、课件与笔记，整理成自己的学习底座。', detail: '上传资料 · 课程分类 · 原文预览', goal: 'learn', tone: 'entry-paper' },
  { to: '/chat', icon: ChatLineSquare, title: '知识问答', description: '带着问题读教材，让每个回答都有据可依。', detail: '教材检索 · 对话追问 · 引用溯源', goal: 'learn', tone: 'entry-blue' },
  { to: '/exam', icon: EditPen, title: '出题模拟', description: '从理解到运用，用一次练习检验自己。', detail: '按教材出题 · 作答 · 评分解析', goal: 'practice', tone: '' },
  { to: '/review', icon: Reading, title: '复习中心', description: '回到那些还不熟悉的地方，逐步巩固。', detail: '错题归纳 · 到期复习 · 掌握情况', goal: 'practice', tone: '' },
  { to: '/plan', icon: Calendar, title: '学习计划', description: '把一个大目标，拆成今天能完成的小事。', detail: '目标拆分 · 任务管理 · 完成打卡', goal: 'connect', tone: '' },
  { to: '/community', icon: ChatDotRound, title: '学习社区', description: '分享自己的理解，也听见不同的思路。', detail: '课程讨论 · 笔记分享 · 问题交流', goal: 'connect', tone: '' },
  { to: '/graph', icon: Connection, title: '知识图谱', description: '沿着知识点之间的联系，重新理解一门课。', detail: '课程脉络 · 知识关联', goal: 'learn', tone: '' },
  { to: '/analytics', icon: DataAnalysis, title: '学习画像', description: '回看学习记录，找到值得多花一点时间的地方。', detail: '学习统计 · 弱项观察', goal: 'practice', tone: '' }
]
const filteredModules = computed(() => modules.filter((item) => activeGoal.value === 'all' || item.goal === activeGoal.value))
const canExpandModules = computed(() => isMobile.value && filteredModules.value.length > 4)
const visibleModules = computed(() => canExpandModules.value && !modulesExpanded.value
  ? filteredModules.value.slice(0, 4) : filteredModules.value)
const moduleSummary = computed(() => {
  if (canExpandModules.value && !modulesExpanded.value) return `先从 ${visibleModules.value.length} 个常用工具开始，其余工具可展开查看。`
  return activeGoal.value === 'all' ? '完整的学习工具，随时接上你的下一步。'
    : `为你找到 ${filteredModules.value.length} 个适合当前目标的入口。`
})
const steps = [
  { title: '先让资料有序', subtitle: '整理是理解的起点', caption: '整理资料', description: '支持 PDF、Word、PPT 与 TXT，按课程建立自己的知识库。', action: '整理我的教材', to: '/kb' },
  { title: '再让问题有据', subtitle: '沿着引用，回到原文', caption: '提问与溯源', description: '问答依据已上传的资料，引用可展开查看来源。', action: '开始提问', to: '/chat' },
  { title: '最后把理解留下', subtitle: '练习之后，再复盘一次', caption: '练习与复盘', description: '通过测验发现薄弱点，让复习有明确的方向。', action: '进入复习中心', to: '/review' }
]
const sampleFiles = [{ type: 'PDF', name: '课程教材', note: '建立知识的主线' }, { type: 'PPT', name: '课堂课件', note: '补充重点与结构' }, { type: 'TXT', name: '学习笔记', note: '留下自己的理解' }]
</script>

<style scoped>
.home-page { color: var(--on-water); }
.home-content { max-width: 1400px; margin: auto; padding: 0 48px; }
.home-hero { display: grid; grid-template-columns: minmax(0,.94fr) minmax(0,1.06fr); align-items: center; gap: clamp(30px,5vw,76px); padding: 44px 0 68px; }
.hero-copy { padding-block: 20px; }.hero-intro { color: #b4cddc; font-size: 14px; margin: 0 0 22px; }
h1 { margin: 0; font-size: clamp(30px,3.2vw,46px); line-height: 1.38; font-weight: 580; letter-spacing: -.045em; text-wrap: balance; }
.hero-description { font-size: 16px; line-height: 1.95; color: var(--on-water-2); margin: 25px 0 30px; }.hero-actions { display: flex; align-items: center; gap: 20px; flex-wrap: wrap; }.hero-actions a { text-decoration: none; min-height: 48px; display: inline-flex; align-items: center; gap: 28px; font-size: 14px; font-weight: 550; }.hero-primary { padding: 12px 22px; background: #c7e6f0; border: 1px solid #e1f5fc; border-radius: 13px; color: #14394f; box-shadow: 0 8px 25px #09263835; }.hero-secondary { color: #d6e5ed; border-bottom: 1px solid #a6c5d65e; padding-inline: 3px; }.guest-note { display: flex; align-items: center; gap: 8px; color: #9bb9cc; font-size: 12px; line-height: 1.7; margin: 23px 0 0; }.guest-note span { width: 5px; height: 5px; background: #9ec7b9; border-radius: 50%; flex-shrink: 0; }
.feature-section { scroll-margin-top: 100px; padding: 48px 0 50px; border-top: 1px solid var(--water-line); }.section-heading { display: flex; align-items: flex-end; justify-content: space-between; flex-wrap: wrap; gap: 24px; margin-bottom: 25px; }.section-heading h2 { font-size: 26px; font-weight: 550; margin: 0 0 10px; letter-spacing: -.025em; }.section-heading p { font-size: 14px; color: var(--on-water-2); margin: 0; }.intent-filters { display: flex; gap: 5px; padding: 4px; border: 1px solid var(--water-line); border-radius: 12px; background: #071b2c40; }.intent-filters button { border: 0; cursor: pointer; color: #b5cedd; background: transparent; min-height: 44px; padding: 10px 14px; font: inherit; font-size: 13px; border-radius: 8px; white-space: nowrap; }.intent-filters button.active { background: #cfebf0; color: #193e52; box-shadow: 0 3px 9px #02132125; }
.module-grid { display: grid; grid-template-columns: repeat(2,minmax(0,1fr)); gap: 14px; position: relative; }.module-entry { display: flex; align-items: flex-start; gap: 18px; padding: 26px; color: #e5f0f6; border: 1px solid var(--water-line); border-radius: 16px; background: #16384d70; text-decoration: none; position: relative; min-width: 0; }.entry-icon { display: grid; place-items: center; width: 44px; height: 48px; border-radius: 12px; background: #adcfe614; color: #b5d8e8; flex-shrink: 0; font-size: 25px; }.entry-copy { flex: 1; min-width: 0; }.entry-copy h3 { font-weight: 550; font-size: 20px; letter-spacing: -.02em; margin: 0 0 9px; }.entry-copy p { font-size: 14px; line-height: 1.8; color: #b4cddd; margin: 0 0 14px; }.entry-detail { font-size: 12px; color: #99b9ce; }.entry-open { flex-shrink: 0; display: grid; place-items: center; width: 30px; height: 30px; border-radius: 50%; border: 1px solid #b7d3e025; color: #a8c8d9; }.entry-paper { background: linear-gradient(115deg,#e3f0f4,#c9e2eb); color: #15384f; border-color: #e9f5f9; }.entry-paper .entry-icon { color: #386e89; background: #fff5; }.entry-paper .entry-copy p { color: #31566d; }.entry-paper .entry-detail { color: #486c80; }.entry-paper .entry-open { color: #315e77; border-color: #759bae55; }.entry-blue { background: linear-gradient(120deg,#284e68,#1c3e57); border-color: #97bfd53d; }.module-count { min-height: 22px; font-size: 12px; color: #9cb8ca; margin: 16px 0 0; }
.learning-flow { display: grid; grid-template-columns: minmax(0,.83fr) minmax(0,1.17fr); gap: 65px; border-top: 1px solid var(--water-line); padding: 60px 0; scroll-margin-top: 100px; }.flow-copy h2 { font-size: 34px; letter-spacing: -.04em; line-height: 1.45; font-weight: 550; margin: 0; }.flow-copy > p { color: var(--on-water-2); font-size: 14px; line-height: 1.9; margin: 16px 0 27px; }.flow-steps { display: grid; gap: 5px; }.flow-steps button { display: flex; align-items: center; text-align: left; gap: 15px; border: 1px solid transparent; padding: 14px 16px; background: transparent; color: #b4cddd; font: inherit; cursor: pointer; border-radius: 13px; }.flow-steps button > span { font-size: 13px; font-variant-numeric: tabular-nums; width: 30px; height: 30px; display: grid; place-items: center; border: 1px solid #9cc4d540; border-radius: 50%; }.flow-steps button > div { flex: 1; }.flow-steps strong { display: block; font-size: 15px; font-weight: 550; }.flow-steps small { display: block; margin-top: 5px; font-size: 12px; color: #9cb8ca; }.flow-steps button.current { background: #bbddec13; border-color: #a2c9de30; color: #eff8fc; }.flow-steps button.current > span { background: #bcdde8; color: #1a4057; border-color: transparent; }
.module-summary { display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: wrap; margin-top: 12px; }.module-summary .module-count { margin: 0; line-height: 1.8; }.module-more { display: inline-flex; align-items: center; justify-content: center; gap: 10px; min-height: 44px; padding: 10px 15px; border: 1px solid var(--water-line); border-radius: 10px; background: #b2d8e90c; color: #d2e8f2; font: inherit; font-size: 13px; cursor: pointer; }.module-more:hover { background: #b2d8e91c; }.module-more .expanded { transform: rotate(180deg); }
.flow-preview { align-self: center; min-width: 0; border: 1px solid #e6f3f3; background: #e5f0f3; color: #183a4e; border-radius: 20px; box-shadow: 0 20px 50px #020f1c26; overflow: hidden; }.flow-panel { padding: 27px; min-height: 390px; display: flex; flex-direction: column; }.flow-panel-top { display: flex; justify-content: space-between; align-items: center; padding-bottom: 22px; color: #365e74; font-size: 13px; }.flow-panel-top > span:last-child { font-size: 12px; color: #527084; padding: 4px 8px; border: 1px solid #b7cfd9; border-radius: 5px; }.organize-preview { flex: 1; }.folder-heading { display: flex; align-items: center; gap: 12px; margin-bottom: 16px; }.folder-heading > .el-icon { font-size: 28px; color: #53829a; }.folder-heading strong { display: block; font-size: 16px; font-weight: 550; }.folder-heading span { display: block; font-size: 12px; margin-top: 5px; color: #57778a; }.file-row { display: flex; align-items: center; gap: 12px; padding: 12px 0; border-top: 1px solid #c5dbe3; }.file-type { font-size: 10px; font-weight: 600; padding: 13px 7px; width: 38px; text-align: center; border: 1px solid #b6d0dc; border-radius: 6px; background: #f7fcfd; color: #45738c; }.file-row > div { flex: 1; }.file-row strong { display: block; font-size: 13px; font-weight: 500; }.file-row > div > span { display: block; font-size: 12px; color: #557789; margin-top: 5px; }.file-row > .el-icon { color: #568d80; }
.flow-panel-bottom { display: flex; align-items: center; gap: 15px; flex-wrap: wrap; padding-top: 19px; margin-top: auto; border-top: 1px solid #bed5df; }.flow-panel-bottom p { flex: 1; min-width: 170px; margin: 0; font-size: 12px; color: #496d82; line-height: 1.8; }.flow-panel-bottom a { display: inline-flex; align-items: center; gap: 12px; padding-block: 12px; min-height: 44px; color: #235a78; font-size: 13px; font-weight: 600; text-decoration: none; }
.answer-preview { flex: 1; padding: 12px 0 22px; }.sample-question { margin: 0 0 20px 40px; padding: 15px; font-size: 14px; line-height: 1.8; background: #cee1ea; border-radius: 12px 12px 3px 12px; color: #294f65; }.sample-answer { display: flex; gap: 12px; }.answer-symbol { width: 29px; height: 29px; flex-shrink: 0; border-radius: 8px; display: grid; place-items: center; font-family: serif; background: #2b5770; color: #e5f2f7; }.sample-answer p { margin: 0; font-size: 14px; line-height: 1.9; }.sample-cite { min-width: 44px; min-height: 44px; border: 0; font: inherit; background: transparent; color: #246888; cursor: pointer; font-weight: 600; }.source-example { background: #f6fbfd; border-left: 2px solid #6a9cb3; padding: 12px 15px; margin: 14px 0 0 40px; border-radius: 0 7px 7px 0; }.source-example strong { font-size: 13px; font-weight: 550; }.source-example p { font-size: 12px; line-height: 1.8; margin: 5px 0 0; color: #4b6d81; }.preview-hint { font-size: 12px; color: #54788b; margin-left: 40px; }
.review-preview { flex: 1; padding: 28px 0; }.review-heading { display: flex; align-items: center; gap: 12px; }.review-heading .el-icon { font-size: 30px; color: #548c88; }.review-heading h3 { font-size: 19px; font-weight: 550; }.review-path { display: flex; align-items: center; gap: 10px; margin: 22px 0; }.review-path span { font-size: 12px; padding: 9px 12px; border: 1px solid #adcbd1; background: #f4faf9; border-radius: 8px; white-space: nowrap; }.review-path i { height: 1px; flex: 1; background: #9fbdc5; }.review-preview > p { font-size: 14px; color: #4b6d81; line-height: 1.9; }
.public-entry { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 24px; padding: 32px 0 45px; border-top: 1px solid var(--water-line); }.public-entry h2 { font-size: 20px; font-weight: 550; margin: 0 0 10px; }.public-entry p { color: var(--on-water-2); font-size: 14px; line-height: 1.8; margin: 0; }.public-entry > div:last-child { display: flex; gap: 12px; flex-wrap: wrap; }.public-entry a { display: inline-flex; align-items: center; gap: 15px; min-height: 44px; border: 1px solid var(--water-line); border-radius: 10px; padding: 11px 17px; color: #d2e8f2; font-size: 13px; text-decoration: none; }
.home-footer { display: flex; align-items: center; flex-wrap: wrap; gap: 20px; max-width: 1400px; margin: auto; padding: 24px 48px 34px; border-top: 1px solid #94bdd018; color: #91afc2; font-size: 12px; }.footer-brand { color: #b4d7e6; font-size: 24px; text-decoration: none; display: inline-flex; align-items: center; gap: 10px; }.footer-brand span { font-size: 13px; }.home-footer p { flex: 1; margin: 0; }
a:focus-visible,button:focus-visible { outline: 2px solid #b5e3e0; outline-offset: 4px; }.flow-preview button:focus-visible,.flow-preview a:focus-visible { outline-color: #386f8a; }
html.fx-on .hero-copy { animation: home-arrive .65s var(--ease-out-quart) both; }html.fx-on .home-hero > :last-child { animation: home-arrive .85s var(--ease-out-quart) .08s backwards; }
html.fx-on .module-entry,html.fx-on .hero-actions a,html.fx-on .public-entry a,html.fx-on .intent-filters button,html.fx-on .flow-steps button { transition: background .25s,border-color .25s,box-shadow .25s,transform .3s var(--ease-out-quart); }html.fx-on .module-entry .entry-open { transition: transform .3s var(--ease-out-quart); }
.module-entry:hover { border-color: #b5d8e9a6; background-color: #244a637a; }html.fx-on .module-entry:hover { transform: translateY(-3px); box-shadow: 0 14px 28px #03132126; }html.fx-on .module-entry:hover .entry-open { transform: rotate(45deg); }.hero-primary:hover { background: #e0f2f6; }html.fx-on .hero-primary:hover { transform: translateY(-2px); }.public-entry a:hover,.flow-steps button:hover { background-color: #b2d8e915; }html.fx-on .module-entry:active,html.fx-on .hero-primary:active { transform: scale(.985); }
html.fx-on .module-list-enter-active,html.fx-on .module-list-leave-active,html.fx-on .module-list-move { transition: opacity .22s,transform .3s var(--ease-out-quart); }.module-list-enter-from,.module-list-leave-to { opacity: 0; transform: translateY(12px); }.module-list-leave-active { position: absolute; pointer-events: none; }
.flow-panel-enter-active,.flow-panel-leave-active { transition: opacity .18s,transform .25s var(--ease-out-quart); }.flow-panel-enter-from { opacity: 0; transform: translateY(8px); }.flow-panel-leave-to { opacity: 0; transform: translateY(-5px); }.source-expand-enter-active,.source-expand-leave-active { transition: opacity .2s,transform .2s; }.source-expand-enter-from,.source-expand-leave-to { opacity: 0; transform: translateY(-6px); }html.fx-on .file-row { animation: home-arrive .4s var(--ease-out-quart) backwards; animation-delay: calc(var(--row) * .06s); }
@keyframes home-arrive { from { opacity: 0; transform: translateY(16px); } to { opacity: 1; transform: translateY(0); } }
@media (max-width: 1100px) { .home-content { padding-inline: 30px; }.home-hero { gap: 30px; }.hero-description { font-size: 14px; }.learning-flow { gap: 35px; }.module-entry { padding: 22px 19px; gap: 13px; }.entry-open { width: 25px; height: 25px; }.entry-copy h3 { font-size: 19px; }.home-footer { padding-inline: 30px; } }
@media (max-width: 850px) { .home-hero { grid-template-columns: 1fr; padding-top: 25px; gap: 28px; }.hero-copy { padding-bottom: 0; }h1 { font-size: clamp(32px,5.5vw,44px); }.hero-description { font-size: 16px; margin-block: 20px 25px; }.hero-intro { margin-bottom: 16px; }.home-hero > :last-child { width: 100%; }.learning-flow { grid-template-columns: 1fr; gap: 28px; padding-block: 42px; }.flow-copy h2 br { display: none; }.flow-copy > p br { display: none; }.flow-copy h2 { font-size: 30px; }.flow-steps { grid-template-columns: repeat(3,minmax(0,1fr)); }.flow-steps button { padding: 12px 10px; gap: 10px; }.flow-steps button .el-icon,.flow-steps small { display: none; }.flow-steps strong { font-size: 13px; }.flow-panel { min-height: 390px; } }
@media (max-width: 600px) { .home-content { padding-inline: 20px; }.home-hero { padding-bottom: 45px; }h1 { font-size: clamp(27px,6.5vw,36px); }.hero-intro { font-size: 13px; }.hero-description { font-size: 15px; }.hero-actions { gap: 20px; }.hero-actions a { font-size: 13px; }.guest-note { font-size: 12px; }.section-heading { gap: 20px; }.section-heading h2 { font-size: 23px; }.section-heading p { font-size: 14px; }.intent-filters { width: 100%; gap: 0; }.intent-filters button { flex: 1; font-size: 12px; padding: 9px 4px; }.module-grid { grid-template-columns: 1fr; gap: 11px; }.module-entry { padding: 21px 17px; }.entry-copy p { font-size: 14px; }.entry-detail { font-size: 12px; }.entry-icon { width: 38px; height: 43px; font-size: 23px; }.feature-section { padding-bottom: 30px; }.flow-copy h2 { font-size: 27px; }.flow-steps { grid-template-columns: 1fr; }.flow-steps button { padding: 12px; }.flow-steps button .el-icon,.flow-steps small { display: block; }.flow-steps strong { font-size: 15px; }.flow-panel { padding: 20px; min-height: 410px; }.review-path { gap: 5px; }.review-path span { padding: 8px 7px; font-size: 11px; }.review-heading h3 { font-size: 16px; }.public-entry { padding-block: 30px; }.public-entry > div:last-child { gap: 9px; }.public-entry a { padding: 10px 12px; gap: 9px; }.home-footer { padding: 22px 20px 30px; gap: 13px; }.home-footer > span { width: 100%; }.home-footer p { font-size: 11px; } }
</style>
