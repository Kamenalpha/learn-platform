<template>
  <div class="home-page">
    <PublicHeader active="/" />
    <main class="home-content" data-page-surface>
      <section class="hero" aria-labelledby="home-title">
        <div>
          <h1 id="home-title" v-text-reveal>把每一次学习，沉淀成自己的知识。</h1>
          <p class="hero-description" v-reveal="3">整理教材、提问、练习，让知识逐步积累。</p>
          <RouterLink class="explore-link fx-border" to="/explore" v-reveal="4">开始探索 <el-icon><Right /></el-icon></RouterLink>
          <p class="guest-note" v-reveal="5">公开课程与知识资讯，无需登录即可阅读。</p>
        </div>
        <p class="hero-note" v-reveal="6">属于你的资料，<br>成为有依据的回答。</p>
      </section>

      <section id="features" class="module-space" aria-label="平台模块">
        <div class="primary-cards">
          <RouterLink to="/kb" class="module-card knowledge-card fx-spotlight" data-card-link v-reveal="1">
            <span class="card-arrow" aria-hidden="true"><el-icon><Right /></el-icon></span>
            <div class="card-heading">
              <span class="module-icon"><el-icon><Document /></el-icon></span>
              <div><h2 data-card-title>我的知识库</h2><p>上传教材，按课程整理资料。</p></div>
            </div>
            <div class="file-formats" aria-label="支持 PDF、Word、PPT、TXT">
              <span><b>PDF</b>教材</span><span><b>Word</b>文档</span><span><b>PPT</b>课件</span><span><b>TXT</b>笔记</span>
            </div>
            <div class="book-stack" aria-hidden="true">
              <div class="book-sheet book-back"></div>
              <div class="book-sheet book-middle"></div>
              <div class="book-sheet book-front"><span>让知识<br>更有条理</span><i></i></div>
            </div>
            <span class="card-enter">进入知识库 <el-icon><Right /></el-icon></span>
          </RouterLink>

          <RouterLink to="/chat" class="module-card ai-card fx-spotlight" data-card-link v-reveal="2">
            <span class="card-arrow" aria-hidden="true"><el-icon><Right /></el-icon></span>
            <div class="card-heading">
              <span class="module-icon"><el-icon><ChatLineSquare /></el-icon></span>
              <div><h2 data-card-title>AI 智能问答</h2><p>基于你的教材资料，提供有据可依的回答。</p></div>
            </div>
            <div class="chat-preview" aria-label="回答示意">
              <span class="preview-label">回答示意</span>
              <div class="chat-question">直方图均衡化的作用是什么？</div>
              <div class="chat-answer">
                <p>拉伸灰度分布，提升图像整体对比度。<span class="citation">[1]</span></p>
                <span class="source-label"><el-icon><Document /></el-icon>引用 · 教材原文</span>
              </div>
            </div>
          </RouterLink>
        </div>

        <div class="secondary-cards">
          <RouterLink v-for="(item, index) in modules" :key="item.to" :to="item.to"
            class="module-card small-card fx-spotlight" :class="item.type" data-card-link v-reveal="index">
            <div class="card-heading">
              <span class="module-icon"><el-icon><component :is="item.icon" /></el-icon></span>
              <div><h2 data-card-title>{{ item.title }}</h2><p>{{ item.description }}</p></div>
            </div>
            <div v-if="item.type === 'plan-card'" class="module-art plan-art" aria-hidden="true">
              <div class="task-sheet"><span v-for="i in 3" :key="i"><i>✓</i><b></b></span></div>
              <span class="art-note">按计划<br>一步步前进</span>
            </div>
            <div v-else-if="item.type === 'exam-card'" class="module-art exam-art" aria-hidden="true">
              <div class="exam-sheet exam-sheet-back"></div>
              <div class="exam-sheet exam-sheet-front">
                <i></i><span v-for="letter in ['A', 'B', 'C']" :key="letter"><b>{{ letter }}</b><i></i></span>
              </div>
              <span class="art-note">从练习中<br>巩固知识</span>
            </div>
            <div v-else-if="item.type === 'analytics-card'" class="module-art analytics-art" aria-hidden="true">
              <div class="chart-bars"><i v-for="i in 5" :key="i"></i></div><div class="chart-ring"></div>
              <span class="art-note">发现薄弱点<br>持续进步</span>
            </div>
            <div v-else class="module-art community-art" aria-hidden="true">
              <div class="message-sheet"><i></i><span><b></b><b></b></span></div>
              <div class="message-sheet message-sheet-back"><i></i><span><b></b><b></b></span></div>
              <span class="art-note">在交流中<br>看见更多思考</span>
            </div>
            <span class="card-enter">进入 <el-icon><Right /></el-icon></span>
          </RouterLink>
        </div>
      </section>

      <section id="path" class="learning-path" aria-labelledby="path-title">
        <div class="path-heading" v-reveal><h2 id="path-title">从资料到能力</h2><p>面向各学科的学习，把学、练、测与交流连起来。</p></div>
        <ol>
          <li v-for="(step, index) in steps" :key="step.title" v-reveal="index + 1">
            <span class="step-number">0{{ index + 1 }}</span>
            <div><h3>{{ step.title }}</h3><p>{{ step.description }}</p></div>
          </li>
        </ol>
      </section>
    </main>
    <footer class="home-footer">
      <p>学习平台 · 让每一份努力都有积累</p>
      <p>公开内容均标明来源，版权归原作者所有；如若侵权，可联系删除。</p>
    </footer>
  </div>
</template>

<script setup>
import { Calendar, ChatLineSquare, DataAnalysis, Document, EditPen, Right, User } from '@element-plus/icons-vue'
import PublicHeader from '../components/PublicHeader.vue'

const modules = [
  { to: '/plan', type: 'plan-card', icon: Calendar, title: '学习计划', description: '拆解目标，安排学习任务。' },
  { to: '/exam', type: 'exam-card', icon: EditPen, title: '出题模拟', description: '依据教材出题，检验掌握程度。' },
  { to: '/analytics', type: 'analytics-card', icon: DataAnalysis, title: '学习画像', description: '查看学习记录与薄弱知识点。' },
  { to: '/community', type: 'community-card', icon: User, title: '学习社区', description: '分享笔记，讨论课程问题。' }
]
const steps = [
  { title: '整理资料', description: '上传教材与笔记，建立自己的课程知识库。' },
  { title: '提问与练习', description: '获取附带原文引用的回答，用测验巩固知识。' },
  { title: '复盘与积累', description: '跟进学习计划，观察薄弱点，继续下一步。' }
]
</script>

<style scoped>
.home-page { position: relative; color: var(--on-water); }
.home-content { width: min(1440px, 100%); margin: 0 auto; padding: 0 5%; }
.hero { display: flex; align-items: center; justify-content: space-between; gap: 32px; padding: 44px 0 26px; }
.hero h1 { margin: 0; font-size: clamp(28px, 3.1vw, 43px); line-height: 1.3; letter-spacing: -.04em; font-weight: 650; text-wrap: balance; }
.hero-description { margin: 12px 0 20px; color: var(--on-water-2); font-size: clamp(16px, 1.4vw, 20px); line-height: 1.6; }
.explore-link { display: inline-flex; align-items: center; gap: 20px; padding: 11px 23px; border-radius: 999px; background: var(--deep-surface-light); color: var(--deep-ink); font-size: 15px; font-weight: 600; text-decoration: none; box-shadow: 0 6px 24px rgba(var(--water-beam), .14); transition: transform var(--dur-fast) var(--ease-out-quart), box-shadow var(--dur-fast); }
.explore-link:hover { transform: translateY(-2px); box-shadow: 0 8px 30px rgba(var(--water-beam), .25); }
.guest-note { margin: 12px 0 0; color: var(--on-water-3); font-size: 12px; line-height: 1.6; }
.hero-note { flex: none; padding-left: 30px; margin: 0 2% 0 0; border-left: 1px solid var(--water-line); color: var(--on-water-3); font-size: 13px; letter-spacing: .16em; line-height: 2; }
.module-space { scroll-margin-top: 90px; padding-top: 10px; }
.primary-cards { display: grid; grid-template-columns: minmax(0, 1fr) minmax(0, 1.08fr); align-items: end; padding: 0 8px 12px; }
.module-card { --card-tilt: 0deg; display: block; position: relative; min-width: 0; border: 1px solid var(--water-line); border-radius: 22px; text-decoration: none; color: var(--on-water); background: linear-gradient(145deg, var(--water-glass-2), var(--water-glass)); box-shadow: var(--water-shadow), inset 0 1px 0 var(--water-hi); backdrop-filter: blur(14px); transform: rotate(var(--card-tilt)); transition: transform var(--dur-mid) var(--ease-out-quart), border-color var(--dur-mid), box-shadow var(--dur-mid); }
.module-card:hover { transform: translateY(-5px) rotate(0deg); border-color: var(--on-water-accent); box-shadow: var(--water-shadow), 0 0 26px rgba(var(--water-beam), .12), inset 0 1px 0 var(--water-hi); }
.module-card:active { transform: translateY(-1px) scale(.985); }
.module-card:focus-visible, .explore-link:focus-visible { outline: 3px solid var(--on-water-accent); outline-offset: 6px; }
.card-heading { display: flex; align-items: center; gap: 18px; position: relative; z-index: 1; }
.card-heading > div { min-width: 0; }
.module-icon { flex: none; width: 64px; height: 64px; display: grid; place-items: center; border-radius: 20px; background: var(--water-glass); color: var(--on-water); box-shadow: inset 0 1px 0 var(--water-hi); }
.module-icon .el-icon { font-size: 34px; }
.card-heading h2 { margin: 0; font-size: 27px; line-height: 1.4; font-weight: 650; letter-spacing: -.025em; }
.card-heading p { margin: 7px 0 0; color: var(--on-water-2); line-height: 1.6; font-size: 15px; text-wrap: pretty; }
.card-arrow { position: absolute; top: 28px; right: 28px; width: 38px; height: 38px; display: grid; place-items: center; background: var(--water-glass); border-radius: 50%; color: inherit; }
.knowledge-card { --card-tilt: -1.3deg; z-index: 2; min-height: 306px; margin: 24px -46px 0 0; padding: 32px 32px 26px; color: var(--ink); border-color: var(--deck-top); background: radial-gradient(ellipse at 20% 4%, var(--deck-1), transparent 65%), linear-gradient(135deg, var(--deep-surface-light), var(--accent-wash-2)); box-shadow: var(--water-shadow), 0 0 22px rgba(var(--water-beam), .24), inset 0 0 0 1px var(--deck-top); }
.knowledge-card .card-heading { padding-right: 35px; }
.knowledge-card .card-heading h2 { font-size: 30px; }
.knowledge-card .card-heading p { color: var(--ink-2); font-size: 17px; }
.knowledge-card .module-icon { color: var(--accent-strong); background: var(--deck-sheen); box-shadow: 0 6px 12px rgba(var(--water-beam), .28), inset 0 1px 0 var(--deck-top); }
.knowledge-card .card-arrow { color: var(--accent-strong); background: var(--accent-ripple); }
.file-formats { position: relative; z-index: 1; display: flex; flex-wrap: wrap; gap: 9px; margin: 48px 27% 24px 0; }
.file-formats > span { display: flex; flex-direction: column; gap: 4px; min-width: 57px; padding: 9px 11px; border-radius: 12px; background: var(--deck-sheen); color: var(--ink-2); font-size: 11px; box-shadow: inset 0 1px 0 var(--deck-top); }
.file-formats b { font-size: 12px; color: var(--accent-strong); font-weight: 650; }
.card-enter { position: relative; z-index: 1; display: inline-flex; align-items: center; gap: 12px; margin-top: auto; font-size: 13px; line-height: 1.5; }
.book-stack { position: absolute; width: 28%; height: 175px; bottom: 24px; right: 34px; perspective: 500px; pointer-events: none; }
.book-sheet { position: absolute; width: 82%; height: 90%; bottom: 0; border: 1px solid var(--deck-top); border-radius: 5px 14px 14px 8px; background: linear-gradient(135deg, var(--deck-1), var(--accent-line)); box-shadow: 8px 10px 16px rgba(var(--water-beam), .2); transform: rotateY(-14deg) skewY(5deg); }
.book-sheet::before { content: ''; position: absolute; height: 14px; width: 55%; top: -13px; left: -1px; border: 1px solid var(--deck-top); border-bottom: 0; border-radius: 12px 14px 0 0; background: var(--deep-surface-light); }
.book-back { right: -1%; bottom: 13%; opacity: .6; }
.book-middle { right: 11%; bottom: 6%; opacity: .85; }
.book-front { right: 25%; display: flex; flex-direction: column; justify-content: center; padding: 20px 15px; color: var(--accent-strong); }
.book-front span { font-size: 13px; line-height: 1.8; }
.book-front i { width: 25px; height: 2px; background: var(--accent-line); margin-top: 14px; }
.ai-card { --card-tilt: 2deg; min-height: 328px; padding: 31px 28px 24px 78px; }
.ai-card .card-heading { gap: 15px; padding-right: 30px; }
.ai-card .module-icon { width: 56px; height: 56px; border-radius: 18px; }
.ai-card .module-icon .el-icon { font-size: 29px; }
.ai-card .card-heading h2 { font-size: 26px; }
.ai-card .card-heading p { font-size: 14px; }
.chat-preview { display: grid; gap: 9px; margin-top: 22px; max-width: 440px; }
.preview-label { color: var(--on-water-3); font-size: 10px; letter-spacing: .1em; }
.chat-question { width: fit-content; max-width: 100%; border-radius: 12px 12px 12px 3px; padding: 12px 16px; background: var(--water-glass-2); color: var(--on-water); font-size: 13px; line-height: 1.6; }
.chat-answer { margin-left: 18px; padding: 13px 16px; border: 1px solid var(--water-line); border-radius: 12px 12px 3px 12px; background: var(--water-glass); }
.chat-answer p { margin: 0 0 11px; font-size: 13px; line-height: 1.7; }
.citation { padding-left: 6px; color: var(--on-water-accent); }
.source-label { display: inline-flex; align-items: center; gap: 6px; padding: 4px 8px; color: var(--on-water-2); font-size: 11px; border-radius: 5px; background: var(--water-glass); }
.secondary-cards { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 18px; margin: 16px 0 0; }
.small-card { display: flex; flex-direction: column; min-height: 254px; padding: 24px 22px 20px; overflow: hidden; }
.small-card .card-heading { align-items: flex-start; gap: 12px; }
.small-card .module-icon { width: 48px; height: 48px; border-radius: 16px; }
.small-card .module-icon .el-icon { font-size: 27px; }
.small-card .card-heading h2 { font-size: 21px; line-height: 1.4; }
.small-card .card-heading p { margin-top: 6px; font-size: 12px; }
.plan-card { --card-tilt: -.8deg; }
.exam-card { --card-tilt: 1.2deg; margin-top: 5px; }
.analytics-card { --card-tilt: -.5deg; }
.community-card { --card-tilt: 1deg; margin-top: 4px; }
.module-art { height: 119px; position: relative; margin: 15px 0 12px; color: var(--on-water-accent); pointer-events: none; }
.art-note { position: absolute; right: -7px; top: 48px; padding: 11px 14px; border: 1px solid var(--water-line); border-radius: 10px; background: var(--water-700); color: var(--on-water-2); font-size: 11px; line-height: 1.8; box-shadow: 0 8px 18px rgba(var(--water-beam), .05); }
.task-sheet { width: 66%; height: 112px; padding: 15px 14px; border: 1px solid var(--water-line); border-radius: 12px; background: linear-gradient(140deg, var(--water-glass-2), var(--water-glass)); transform: rotate(-5deg); }
.task-sheet > span { display: flex; align-items: center; gap: 10px; margin-bottom: 9px; }
.task-sheet i { width: 16px; height: 16px; display: grid; place-items: center; font-style: normal; font-size: 10px; border-radius: 50%; background: var(--on-water-accent); color: var(--water-800); }
.task-sheet b { display: block; height: 4px; width: 60%; border-radius: 3px; background: var(--water-hi); }
.task-sheet > span:nth-child(2) b { width: 46%; }
.exam-sheet { position: absolute; left: 13px; top: 5px; width: 65%; height: 122px; border-radius: 9px; background: linear-gradient(135deg, var(--deep-surface-light), var(--accent-line)); transform: rotate(-7deg); box-shadow: var(--water-shadow); }
.exam-sheet-back { left: 3px; top: 15px; opacity: .28; transform: rotate(-15deg); }
.exam-sheet-front { padding: 15px; color: var(--accent-strong); }
.exam-sheet-front > i { display: block; width: 72%; height: 4px; margin-bottom: 14px; border-radius: 2px; background: var(--accent-line); }
.exam-sheet-front > span { display: flex; align-items: center; gap: 9px; margin-bottom: 8px; font-size: 9px; }
.exam-sheet-front > span > i { width: 48%; height: 3px; background: var(--accent-line); border-radius: 2px; }
.chart-bars { position: absolute; left: 2px; bottom: 8px; display: flex; align-items: end; gap: 7px; width: 53%; height: 85px; }
.chart-bars i { width: 15%; height: 50%; border-radius: 4px 4px 0 0; background: linear-gradient(var(--on-water-accent), var(--water-glass)); opacity: .64; }
.chart-bars i:nth-child(2) { height: 76%; }.chart-bars i:nth-child(3) { height: 62%; }.chart-bars i:nth-child(4) { height: 90%; }.chart-bars i:nth-child(5) { height: 100%; }
.chart-ring { position: absolute; right: 2px; top: 12px; width: 69px; height: 69px; border: 13px solid var(--water-glass-2); border-top-color: var(--on-water-accent); border-right-color: var(--accent-line); border-radius: 50%; transform: rotate(28deg); }
.analytics-art .art-note { top: 69px; }
.message-sheet { position: absolute; display: flex; align-items: center; gap: 9px; top: 12px; left: 0; width: 77%; padding: 12px; border: 1px solid var(--water-line); border-radius: 10px 10px 10px 2px; background: var(--water-glass-2); transform: rotate(-3deg); }
.message-sheet > i { width: 17px; height: 17px; border-radius: 4px 4px 4px 1px; background: var(--on-water-accent); opacity: .7; }
.message-sheet > span { display: grid; gap: 5px; width: 70%; }.message-sheet b { width: 100%; height: 3px; border-radius: 2px; background: var(--water-hi); }.message-sheet b:last-child { width: 68%; }
.message-sheet-back { left: 24px; top: 64px; opacity: .45; width: 68%; transform: rotate(2deg); }
.community-art .art-note { top: 49px; }
.learning-path { padding: 56px 0 35px; scroll-margin-top: 90px; }
.path-heading { display: flex; flex-wrap: wrap; align-items: baseline; gap: 12px 24px; margin-bottom: 24px; }
.path-heading h2 { margin: 0; font-size: 20px; font-weight: 550; }.path-heading p { margin: 0; color: var(--on-water-3); font-size: 12px; line-height: 1.8; }
.learning-path ol { list-style: none; display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 24px; padding: 0; margin: 0; }
.learning-path li { display: flex; gap: 15px; padding-top: 18px; border-top: 1px solid var(--water-line); }
.step-number { color: var(--on-water-accent); font-size: 13px; font-variant-numeric: tabular-nums; line-height: 1.8; }.learning-path h3 { margin: 0 0 5px; font-size: 14px; font-weight: 550; }.learning-path li p { margin: 0; color: var(--on-water-3); font-size: 12px; line-height: 1.8; text-wrap: pretty; }
.home-footer { display: flex; justify-content: space-between; flex-wrap: wrap; gap: 8px 24px; width: min(1440px, 100%); margin: auto; padding: 20px 5% 26px; color: var(--on-water-3); font-size: 11px; line-height: 1.8; }.home-footer p { margin: 0; }

@media (max-width: 1180px) {
  .hero-note { display: none; }
  .home-content { padding-inline: 4%; }
  .knowledge-card { padding-inline: 25px; }
  .knowledge-card .card-heading h2 { font-size: 25px; }
  .knowledge-card .card-heading p { font-size: 14px; }
  .knowledge-card .module-icon { width: 54px; height: 54px; }
  .ai-card { padding-left: 67px; }
  .ai-card .card-heading { gap: 10px; }
  .ai-card .card-heading h2 { font-size: 23px; }
  .ai-card .module-icon { width: 48px; height: 48px; }
  .card-arrow { top: 24px; right: 22px; width: 32px; height: 32px; }
  .file-formats { gap: 7px; margin-right: 25%; }
  .file-formats > span { min-width: 48px; padding-inline: 8px; }
  .book-stack { right: 24px; width: 25%; height: 158px; }
  .small-card { padding-inline: 16px; }
  .small-card .card-heading { gap: 8px; }
  .small-card .card-heading h2 { font-size: 18px; }
  .small-card .module-icon { width: 40px; height: 40px; border-radius: 13px; }
  .small-card .module-icon .el-icon { font-size: 23px; }
  .secondary-cards { gap: 14px; }
  .art-note { right: -9px; padding-inline: 10px; }
}
@media (max-width: 900px) {
  .hero { padding-top: 34px; }
  .primary-cards { grid-template-columns: minmax(0, 1fr); gap: 20px; padding: 0; }
  .knowledge-card { --card-tilt: 0deg; min-height: 272px; margin: 0; padding: 28px; }
  .knowledge-card .card-heading h2 { font-size: 28px; }
  .knowledge-card .card-heading p { font-size: 16px; }
  .knowledge-card .module-icon { width: 60px; height: 60px; }
  .book-stack { width: 25%; height: 166px; right: 36px; bottom: 21px; }
  .file-formats { margin-top: 34px; margin-bottom: 22px; }
  .file-formats > span { min-width: 60px; }
  .ai-card { --card-tilt: 0deg; min-height: 0; padding: 28px; }
  .ai-card .card-heading h2 { font-size: 25px; }
  .ai-card .module-icon { width: 54px; height: 54px; }
  .chat-preview { max-width: 100%; }
  .chat-answer { margin-left: 30px; }
  .secondary-cards { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 20px; margin-top: 22px; }
  .small-card { --card-tilt: 0deg; margin-top: 0; padding: 24px; min-height: 250px; }
  .small-card .card-heading { gap: 14px; }
  .small-card .card-heading h2 { font-size: 22px; }
  .small-card .module-icon { width: 50px; height: 50px; }
  .art-note { right: 0; }
  .module-art { max-width: 270px; width: 100%; margin-inline: auto; }
  .learning-path { padding-top: 44px; }
  .learning-path ol { gap: 18px; }
}
@media (max-width: 540px) {
  .home-content { padding-inline: 20px; }
  .hero { padding: 30px 0 24px; }
  .hero h1 { max-width: 12em; font-size: 28px; line-height: 1.45; }
  .hero-description { max-width: 19em; font-size: 15px; }
  .guest-note { max-width: 23em; }
  .knowledge-card { padding: 24px 20px; min-height: 308px; border-radius: 18px; }
  .knowledge-card .card-heading { align-items: flex-start; gap: 12px; padding-right: 25px; }
  .knowledge-card .card-heading h2 { font-size: 23px; }
  .knowledge-card .card-heading p { font-size: 13px; max-width: 11em; }
  .knowledge-card .module-icon { width: 44px; height: 44px; border-radius: 14px; }
  .knowledge-card .module-icon .el-icon { font-size: 25px; }
  .card-arrow { top: 24px; right: 17px; width: 29px; height: 29px; }
  .file-formats { margin: 26px 0 22px; gap: 7px; }
  .file-formats > span { min-width: 48px; padding: 8px; }
  .book-stack { width: 80px; height: 105px; right: 24px; bottom: 22px; }
  .book-front { padding: 10px; }
  .book-front span { font-size: 10px; }
  .knowledge-card .card-enter { margin-top: 20px; }
  .ai-card { padding: 24px 20px; border-radius: 18px; }
  .ai-card .card-heading { gap: 12px; padding-right: 22px; align-items: flex-start; }
  .ai-card .card-heading h2 { font-size: 23px; }
  .ai-card .card-heading p { font-size: 12px; max-width: 14em; }
  .ai-card .module-icon { width: 44px; height: 44px; border-radius: 14px; }
  .ai-card .module-icon .el-icon { font-size: 25px; }
  .chat-preview { margin-top: 18px; }
  .chat-answer { margin-left: 13px; }
  .secondary-cards { grid-template-columns: minmax(0, 1fr); gap: 16px; margin-top: 18px; }
  .small-card { padding: 22px; min-height: 232px; border-radius: 18px; }
  .small-card .card-heading h2 { font-size: 22px; }
  .small-card .card-heading p { font-size: 13px; }
  .module-art { max-width: 290px; height: 105px; }
  .task-sheet { height: 102px; }
  .exam-sheet { height: 112px; }
  .learning-path { padding: 36px 0 20px; }
  .learning-path ol { grid-template-columns: minmax(0, 1fr); gap: 16px; }
  .path-heading { margin-bottom: 18px; gap: 7px; }
  .home-footer { padding-inline: 20px; }
  .module-card:hover { transform: none; }
}
/* 动效：悬停时卡片插画轻微展开（只在动效开启时）。 */
html.fx-on .module-card .card-arrow { transition: transform var(--dur-mid) var(--ease-out-quart), background var(--dur-mid); }
html.fx-on .module-card:hover .card-arrow { transform: translateX(3px) rotate(-45deg); }
html.fx-on .book-sheet, html.fx-on .exam-sheet, html.fx-on .task-sheet, html.fx-on .message-sheet, html.fx-on .chart-bars i { transition: transform .5s var(--ease-out-quart), height .5s var(--ease-out-quart); }
html.fx-on .knowledge-card:hover .book-back { transform: rotateY(-14deg) skewY(5deg) translate(6px, -4px); }
html.fx-on .knowledge-card:hover .book-front { transform: rotateY(-8deg) skewY(5deg) translateY(-6px); }
html.fx-on .exam-card:hover .exam-sheet-front { transform: rotate(-3deg) translateY(-4px); }
html.fx-on .plan-card:hover .task-sheet { transform: rotate(-2deg) translateY(-3px); }
html.fx-on .community-card:hover .message-sheet-back { transform: rotate(4deg) translate(6px, 2px); }
html.fx-on .analytics-card .chart-bars i { transform-origin: bottom; }
html.fx-on .analytics-card:hover .chart-bars i { transform: scaleY(1.12); }
html.fx-on .chat-answer { animation: fx-fade-up .6s var(--ease-out-quart) 1s backwards; }
</style>
