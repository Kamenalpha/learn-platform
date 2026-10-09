<template>
  <div class="home-page" :class="{ 'intro-play': intro }">
    <!-- 常驻海底场景:与公开页共用同一套水体层次语言(见 components/SeaScene.vue) -->
    <SeaScene tone="deep" />
    <!-- 入场帘幕:对应参考站"门禁淡出揭开粒子场"的那一下,本页改为水幕上提 -->
    <div v-if="intro" class="sea-veil" aria-hidden="true"></div>
    <!-- 入场:一次性的下潜水幕(仅"通过网址直达首页"时出现) -->
    <div v-if="intro" class="sea-wash" aria-hidden="true"></div>

    <PublicHeader class="sink" tone="deep" show-anchors active="/" />

    <main class="sink">
      <!-- 首屏:左文案 + 右真实回答预览(引用溯源签名) -->
      <section class="hero">
        <div class="hero-copy">
          <h1>把每一次学习，<br>沉淀成自己的知识。</h1>
          <p class="hero-description">面向所有学习者的全学科知识平台：未登录也能浏览公开课程、阅读每日知识资讯；登录后上传教材构建个人知识库，AI 回答附带原文引用。</p>
          <div class="hero-badges">
            <span class="badge"><el-icon><User /></el-icon>游客可学 · 无需登录</span>
            <span class="badge"><el-icon><Bell /></el-icon>每日 9:00 更新知识资讯</span>
            <span class="badge"><el-icon><Reading /></el-icon>全学科 · 不止计算机</span>
          </div>
          <div class="hero-actions">
            <el-button type="primary" size="large" @click="goExplore">开始探索<el-icon><Right /></el-icon></el-button>
            <el-button size="large" class="ghost-btn" @click="goLogin">已有账号，去登录</el-button>
          </div>
        </div>

        <div class="hero-visual" aria-hidden="true">
          <div class="answer-card">
            <div class="answer-q">直方图均衡化的作用是什么？</div>
            <div class="answer-body">
              直方图均衡化通过灰度累积分布函数拉伸图像的动态范围，从而提升整体对比度。
            </div>
            <div class="answer-cites">
              <span class="cite-chip"><el-icon :size="12"><Document /></el-icon>《图像增强与直方图均衡化》· PDF</span>
              <span class="cite-chip"><el-icon :size="12"><Document /></el-icon>《数字图像处理基础》· 课件</span>
            </div>
            <div class="answer-source">
              <span class="source-dot"></span>
              <span>回答依据 2 份已入库教材，可点击引用查看原文</span>
            </div>
          </div>
        </div>
      </section>

      <!-- 平台特点:自动轮换展示 -->
      <section class="showcase">
        <div class="section-head">
          <h2>把学、练、测、交流、做项目串成一条链路</h2>
          <p>以 RAG 为核心能力，平台围绕学习者真实需求，提供以下关键特性。</p>
        </div>

        <el-carousel
          class="feature-carousel"
          :interval="4500"
          height="320px"
          arrow="always"
          indicator-position="outside"
          trigger="click"
          aria-label="平台特点介绍"
        >
          <el-carousel-item v-for="item in highlights" :key="item.title">
            <article class="slide">
              <div class="slide-main">
                <div class="slide-icon"><el-icon :size="30"><component :is="item.icon" /></el-icon></div>
                <h3 class="slide-title">{{ item.title }}</h3>
                <p class="slide-desc">{{ item.desc }}</p>
                <ul class="slide-points">
                  <li v-for="p in item.points" :key="p"><span class="dot"></span>{{ p }}</li>
                </ul>
              </div>
              <div class="slide-visual" aria-hidden="true">
                <div class="orb orb-a"></div>
                <div class="orb orb-b"></div>
                <div class="visual-card">
                  <el-icon :size="48"><component :is="item.icon" /></el-icon>
                </div>
              </div>
            </article>
          </el-carousel-item>
        </el-carousel>
      </section>

      <!-- 平台模块:非均质 bento -->
      <section id="features" class="features">
        <div class="section-head">
          <h2>围绕学习全过程设计的核心模块</h2>
          <p>面向所有学习者、覆盖各学科领域：将资料、练习、计划与成长记录连接起来的一站式学习空间。</p>
        </div>
        <div class="bento">
          <article class="cell cell-wide">
            <h3>AI 智能问答</h3>
            <p>基于你的资料进行多轮对话，答案附带可追溯引用。</p>
            <div class="mini-cites">
              <span class="cite-chip"><el-icon :size="12"><Document /></el-icon>引用 · 教材原文</span>
              <span class="cite-chip"><el-icon :size="12"><Document /></el-icon>引用 · 课程笔记</span>
            </div>
          </article>
          <article class="cell cell-tint">
            <h3>我的知识库</h3>
            <p>按课程与知识点整理教材，支持文档上传、解析与检索。</p>
          </article>
          <article class="cell">
            <h3>学习计划</h3>
            <p>拆解目标与任务，完成打卡并养成稳定的学习节奏。</p>
          </article>
          <article class="cell">
            <h3>出题模拟</h3>
            <p>依据教材自动出题、限时作答，并获取智能评分反馈。</p>
          </article>
          <article class="cell cell-deep">
            <h3>学习画像</h3>
            <p>汇总学习时长、进度与薄弱点，明确下一步方向。</p>
          </article>
          <article class="cell cell-band">
            <div class="band-copy">
              <h3>学习社区</h3>
              <p>围绕课程和知识点交流讨论，在分享中共同成长。</p>
            </div>
            <span class="band-note">课程问答 · 笔记分享 · 同伴互助</span>
          </article>
        </div>
      </section>

      <!-- 学习路径:横向三步,序号承载顺序信息 -->
      <section id="path" class="path">
        <div class="section-head">
          <h2>从资料到能力，让学习过程看得见</h2>
          <p>平台通过 RAG 技术理解你的课程资料，让 AI 的每一次回答都有可追溯的依据。</p>
        </div>
        <ol class="path-steps">
          <li v-for="(step, index) in steps" :key="step.title">
            <span class="step-num">{{ index + 1 }}</span>
            <div class="step-body">
              <h3>{{ step.title }}</h3>
              <p>{{ step.description }}</p>
            </div>
          </li>
        </ol>
      </section>
    </main>

    <footer class="sink">
      <p>学习平台 · 让每一份努力都有积累</p>
      <p class="footer-note">公开内容由用户上传公开与每日资讯抓取生成，均标明来源，版权归原作者所有；如若侵权，可联系删除。</p>
    </footer>
  </div>
</template>

<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  Bell, Connection, Collection, EditPen, ChatLineSquare, Files,
  Document, Reading, Right, User
} from '@element-plus/icons-vue'
import { claimHomeIntro } from '../utils/entryIntro'
import SeaScene from '../components/SeaScene.vue'
import PublicHeader from '../components/PublicHeader.vue'

const router = useRouter()

// 入场动画:在 setup 里同步决定,让首帧就带上 .intro-play,
// 避免"先按常态渲染一帧、再跳回动画起始帧"的闪动。
const intro = ref(claimHomeIntro())
let introTimer = null
if (intro.value) {
  // 动画最长路径 = 最大错落延迟(.52s) + 单元素时长(.78s) ≈ 1.3s。
  // 1.9s 后卸掉入场状态:释放 will-change 占用的合成层,
  // 并确保 hover 等常态交互不再被动画填充值压住。
  introTimer = window.setTimeout(() => { intro.value = false }, 1900)
}
onBeforeUnmount(() => {
  if (introTimer) {
    window.clearTimeout(introTimer)
  }
})

// 深海页面的浏览器表面(滚动条/选区/焦点环)也属于设计,不能留浏览器默认。
// 滚动条挂在根元素上,后代选择器命中不了,故挂载时给 <html> 打标记、离开时摘掉。
onMounted(() => {
  document.documentElement.classList.add('theme-deep')
  armReveals()
})
onBeforeUnmount(() => {
  document.documentElement.classList.remove('theme-deep')
  if (revealObserver) {
    revealObserver.disconnect()
  }
})

// 滚动揭示(参考站的位移揭示,同一套曲线)。
// 用 IntersectionObserver 而不是 scroll 监听——后者每帧触发、移动端会掉帧。
//
// 两处防护:
//   ① 入场动画进行中不启用(两套编排会打架,入场已负责首屏);
//   ② 隐藏态依赖页面上的 .reveal-armed 开关,而该开关只在 JS 真的挂上观察器时才加。
//      这样即使脚本失效或 IntersectionObserver 不可用,内容也不会被永久藏在 opacity:0
//      ——这是比"少动一点"更重要的安全属性,所以保留;而"减少动态效果就不揭示"
//      交给 CSS 层(styles.css 的豁免段),JS 不再重复判断一次。
let revealObserver = null

function armReveals() {
  const page = document.querySelector('.home-page')
  if (!page || intro.value) return
  if (typeof IntersectionObserver === 'undefined') return
  const targets = Array.from(
    page.querySelectorAll('.section-head, .cell, .slide, .path-steps li')
  )
  if (!targets.length) return

  // 错落序号先算好(此时还不隐藏,只是准备)
  const seen = new Map()
  targets.forEach((el) => {
    const key = el.parentElement
    const i = seen.get(key) || 0
    seen.set(key, i + 1)
    el.style.setProperty('--reveal-i', String(Math.min(i, 6)))
  })

  // 关键:一开始**不上隐藏态**。等观察器的第一个回调证明它确实在投递,
  // 才给"尚未进入视口"的元素加 .reveal 并挂上 .reveal-armed 开关。
  //
  // 为什么这样设计:实测本机内置浏览器根本不投递 IO 回调(一个完全在视口内的元素
  // 1.5s 内零回调),而用户恰好就是在这个环境里看页面。若先隐藏再等 IO 揭示,
  // 一旦 IO 失效,卡片会永远停在 opacity:0 —— 那是空白区,比没有动效糟糕得多。
  // 倒过来之后:IO 正常 → 正常的滚动揭示;IO 失效 → 页面就是静态的,内容始终可见。
  let proved = false
  revealObserver = new IntersectionObserver((entries) => {
    if (!proved) {
      proved = true
      entries.forEach((entry) => {
        // 已在视口的保持可见(绝不"先隐后显"),其余的等滚到时再揭示
        if (!entry.isIntersecting) entry.target.classList.add('reveal')
      })
      page.classList.add('reveal-armed')
    }
    entries.forEach((entry) => {
      if (!entry.isIntersecting) return
      entry.target.classList.add('is-revealed')
      revealObserver.unobserve(entry.target)
    })
  }, { rootMargin: '0px 0px -12% 0px', threshold: 0.15 })
  targets.forEach((t) => revealObserver.observe(t))
}

// 首页自动轮换的平台特点介绍
const highlights = [
  {
    icon: Connection,
    title: '可溯源的 AI 回答',
    desc: '基于你的资料多轮对话，每个结论都附带 [1][2] 引用，点击即可定位教材原文，从根本上抑制凭空编造。',
    points: ['引用原文', '一键溯源', '防幻觉生成']
  },
  {
    icon: Collection,
    title: '个人知识库自由构建',
    desc: '上传 PDF / Word / PPT / TXT，按学科 → 课程 → 章节 → 知识点四级整理，扫描件自动 OCR 解析分块入库。',
    points: ['四级分类', '扫描件 OCR', '可见性管理']
  },
  {
    icon: Bell,
    title: '每日知识资讯',
    desc: '系统每日 9:00 自动抓取公开资讯源（知乎日报 / 少数派 / 36氪 等），强制标注来源，游客也能免费阅读。',
    points: ['定时抓取', '来源标注', '无需登录']
  },
  {
    icon: EditPen,
    title: '学练测一体',
    desc: '依据教材自动出题、限时模拟作答，客观题自动判分 + 主观题 AI 评分并附评语，错题自动归入错题本。',
    points: ['自动出题', 'AI 评分', '错题本']
  },
  {
    icon: ChatLineSquare,
    title: '学习社区互助',
    desc: '围绕课程与知识点发起提问、分享笔记，回答可被采纳为最佳答案，在同伴互助中把知识学得更扎实。',
    points: ['问答采纳', '笔记分享', '同伴互助']
  },
  {
    icon: Files,
    title: '项目全程陪跑',
    desc: 'AI 拆解需求 → 技术方案 → 任务清单 → 阶段计划 → 报告框架，每一步产出都沉淀为可复用的项目档案。',
    points: ['需求拆解', '任务清单', '成果档案']
  }
]

const steps = [
  { title: '建立专属资料库', description: '上传教材与笔记，按你的课程结构归类。' },
  { title: '获取有依据的帮助', description: '向 AI 提问，快速定位资料中的关键内容。' },
  { title: '练习、复盘与成长', description: '用计划和测验巩固知识，持续观察学习成果。' }
]
const goExplore = () => router.push('/explore')
</script>

<style scoped>
/* ============================================================
   首页 = 沉浸式海底场景
   与内页(浅海白底)刻意形成对比:首页是"水面之下",内页是"水面之上"。
   色值集中在 styles.css 的 --deep-* 一组 token,此处不散落硬编码。

   纵深靠四层叠加,不是一条渐变:
     ① sea-depth  水面透光 + 水体渐变 + 四周暗角
     ② sea-caustics 焦散光斑
     ③ sea-rays   斜向光柱
     ④ sea-snow   悬浮微粒(近大远小) + sea-bubble 上浮气泡
   场景已抽到 components/SeaScene.vue,与公开页(浅海)共用同一套层次语言;
   本页只保留入场相关的帘幕与水幕。
   另有 .home-page::after 一层胶片颗粒,压住渐变的"数字感"。
   ============================================================ */
.home-page {
  position: relative;
  min-height: 100%;
  color: var(--deep-text);
  background: var(--deep-bottom);
}

/* 内容抬到场景层之上(场景是 z-index:0 的定位元素,默认会盖住静态流内内容) */
/* 内容抬到场景层之上(场景是 z-index:0 的定位元素,默认会盖住静态流内内容)。
   用显式 .sink 类而不是列标签名:顶栏现在是 components/PublicHeader.vue 组件,
   列 `.home-page > .topbar` 会静默失效。 */
.home-page > .sink {
  position: relative;
  z-index: 1;
}

/* 胶片颗粒:固定在视口、不吃事件;只作用于本页,不进入内页 */
.home-page::after {
  content: '';
  position: fixed;
  inset: 0;
  z-index: 2;
  pointer-events: none;
  opacity: .035;
  background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='160' height='160'%3E%3Cfilter id='n'%3E%3CfeTurbulence type='fractalNoise' baseFrequency='.85' numOctaves='3'/%3E%3C/filter%3E%3Crect width='160' height='160' filter='url(%23n)'/%3E%3C/svg%3E");
}

/* 入场帘幕:参考站的"门禁淡出揭开场景"那一下,这里改为水幕上提(不挡交互、不锁滚动)。
   z-index 在颗粒层之上,揭开后即随 intro 一起移除。 */
.sea-veil {
  --motion-dur: .62s;
  position: fixed;
  inset: 0;
  z-index: 3;
  pointer-events: none;
  background: linear-gradient(180deg, var(--deep-bottom), var(--deep-top));
  animation: veilLift var(--motion-dur) var(--ease-out-quart) forwards;
}
@keyframes veilLift {
  from { opacity: 1; transform: none; }
  to   { opacity: 0; transform: translateY(-2.5%); }
}

/* 滚动揭示:隐藏态只在 .reveal-armed(由 JS 挂上)之内生效,
   所以脚本失效或减少动态效果时内容不会被藏住。 */
.reveal-armed .reveal {
  opacity: 0;
  transform: translateY(18px);
}
.reveal-armed .reveal.is-revealed {
  opacity: 1;
  transform: none;
  transition:
    opacity var(--dur-reveal) var(--ease-out-quart),
    transform var(--dur-reveal) var(--ease-out-cubic);
  transition-delay: calc(var(--reveal-i, 0) * 70ms);
}

/* 入场水幕:一次性,随内容下潜而淡出 */
.sea-wash {
  --motion-dur: 1.6s;
  position: fixed;
  inset: 0;
  z-index: 0;
  pointer-events: none;
  overflow: hidden;
  background: linear-gradient(180deg,
    rgba(150, 236, 240, .17) 0%,
    rgba(150, 236, 240, .06) 40%,
    rgba(150, 236, 240, 0) 72%);
  animation: seaSink var(--motion-dur) cubic-bezier(.32, .72, 0, 1) backwards;
}
@keyframes seaSink {
  from { transform: translateY(-7%) scale(1.06); opacity: 1; }
  to   { transform: none; opacity: 0; }
}

/* ========== 首屏 ========== */
.hero {
  max-width: 1200px;
  margin: auto;
  padding: 48px 28px 72px;
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 0.95fr);
  align-items: center;
  gap: 64px;
}
.hero-copy h1 {
  font-size: clamp(34px, 3.8vw, 50px);
  line-height: 1.28;
  margin: 0;
  color: var(--deep-text);
  text-wrap: balance;
  text-shadow: 0 2px 26px rgba(0, 0, 0, .35);
  animation: rise .6s cubic-bezier(.16, 1, .3, 1) both;
}
.hero-description {
  color: var(--deep-text-2);
  line-height: 1.85;
  font-size: 16px;
  margin: 22px 0 30px;
  max-width: 460px;
  animation: rise .6s cubic-bezier(.16, 1, .3, 1) .08s both;
}
.hero-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  animation: rise .6s cubic-bezier(.16, 1, .3, 1) .16s both;
}
.hero-actions .el-icon { margin-left: 6px; }
.hero-badges {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin: -4px 0 28px;
  animation: rise .6s cubic-bezier(.16, 1, .3, 1) .12s both;
}
.hero-badges .badge {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
  color: var(--deep-text-2);
  background: var(--deep-surface);
  border: 1px solid var(--deep-line);
  border-radius: 999px;
  padding: 6px 13px;
}
.hero-badges .el-icon { color: var(--deep-glow); }
.ghost-btn {
  color: var(--deep-text);
  background: var(--deep-surface);
  border-color: var(--deep-line);
}
.ghost-btn:hover {
  color: var(--deep-glow);
  border-color: rgba(95, 208, 216, .55);
  background: var(--deep-surface-strong);
}

/* —— 签名:真实回答卡片(水下玻璃) ——
   全页唯一"决定性动作"就在这里:玻璃不止 backdrop-blur,还要有自上而下的内光渐变
   和 1px 上边缘高光,才有边缘折射的实体感。其余卡片刻意做安静,让这一块立住。 */
.hero-visual { animation: rise .7s cubic-bezier(.16, 1, .3, 1) .12s both; }
.answer-card {
  position: relative;
  background:
    linear-gradient(180deg, rgba(255, 255, 255, .16), rgba(255, 255, 255, .05) 48%, rgba(255, 255, 255, .025)),
    rgba(9, 38, 50, .52);
  border: 1px solid rgba(255, 255, 255, .18);
  border-radius: var(--radius-card);
  box-shadow: 0 26px 60px rgba(0, 0, 0, .42), inset 0 1px 0 rgba(255, 255, 255, .26);
  backdrop-filter: blur(16px) saturate(135%);
  padding: 26px 26px 22px;
}
.answer-q {
  display: inline-block;
  font-size: 13.5px;
  font-weight: 600;
  color: var(--deep-glow);
  background: rgba(95, 208, 216, .14);
  border-radius: 999px;
  padding: 6px 14px;
}
.answer-body {
  margin-top: 16px;
  font-size: 15px;
  line-height: 1.85;
  color: var(--deep-text);
}
.answer-cites { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 16px; }
.cite-chip {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  color: var(--deep-text-2);
  background: rgba(255, 255, 255, .06);
  border: 1px solid var(--deep-line);
  border-radius: 6px;
  padding: 4px 9px;
}
.answer-source {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px dashed var(--deep-line);
  color: var(--deep-text-3);
  font-size: 12.5px;
}
/* 语义状态点(表示回答有依据),不是装饰点;不加外发光 */
.source-dot {
  flex: none;
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--deep-glow);
}

@keyframes rise {
  from { opacity: 0; transform: translateY(14px); }
  to { opacity: 1; transform: none; }
}

/* ========== 平台特点轮播 ========== */
.showcase {
  max-width: 1100px;
  margin: 0 auto;
  padding: 12px 28px 72px;
}
.feature-carousel { margin-top: 34px; }
.feature-carousel :deep(.el-carousel__container) { height: 320px; }
.feature-carousel :deep(.el-carousel__item) {
  border-radius: var(--radius-card);
}
.slide {
  height: 100%;
  display: grid;
  grid-template-columns: minmax(0, 1.15fr) minmax(0, 0.85fr);
  gap: 36px;
  align-items: center;
  background:
    linear-gradient(180deg, rgba(255, 255, 255, .11), rgba(255, 255, 255, .035) 48%, rgba(255, 255, 255, .02)),
    rgba(9, 38, 50, .42);
  border: 1px solid var(--deep-line);
  border-radius: var(--radius-card);
  box-shadow: var(--deep-shadow), inset 0 1px 0 rgba(255, 255, 255, .18);
  padding: 36px 40px;
  overflow: hidden;
}
.slide-icon {
  width: 58px;
  height: 58px;
  display: grid;
  place-items: center;
  border-radius: var(--radius-card);
  background: rgba(95, 208, 216, .14);
  color: var(--deep-glow);
  margin: 0 0 18px;
}
.slide-title { margin: 0 0 10px; font-size: 22px; color: var(--deep-text); }
.slide-desc { margin: 0; color: var(--deep-text-2); line-height: 1.85; font-size: 14.5px; text-wrap: pretty; }
.slide-points { list-style: none; display: flex; flex-wrap: wrap; gap: 10px; padding: 0; margin: 20px 0 0; }
.slide-points li {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  font-size: 12.5px;
  color: var(--deep-text-2);
  background: rgba(255, 255, 255, .06);
  border: 1px solid var(--deep-line);
  border-radius: 999px;
  padding: 5px 13px;
}
.slide-points .dot { width: 5px; height: 5px; border-radius: 50%; background: var(--deep-glow); }
.slide-visual {
  position: relative;
  height: 100%;
  display: grid;
  place-items: center;
  background: linear-gradient(135deg, rgba(95, 208, 216, .15), rgba(255, 255, 255, .02));
  border-radius: var(--radius-card);
  overflow: hidden;
}
.visual-card {
  position: relative;
  z-index: 2;
  width: 118px;
  height: 118px;
  border-radius: 26px;
  display: grid;
  place-items: center;
  background: rgba(255, 255, 255, .08);
  color: var(--deep-glow);
  box-shadow: var(--deep-shadow), inset 0 1px 0 rgba(255, 255, 255, .16);
  border: 1px solid var(--deep-line);
}
.orb { position: absolute; border-radius: 50%; }
/* 光斑缓慢漂浮:静态的装饰圆会显得"贴"在卡上,漂起来才像在水里(参考站的 float-drift) */
.orb-a { width: 160px; height: 160px; right: -40px; top: -40px; background: rgba(95, 208, 216, .17); animation: ma-float-drift 9s var(--ease-in-out-circ) infinite; }
.orb-b { width: 120px; height: 120px; left: -30px; bottom: -30px; background: rgba(150, 236, 240, .11); animation: ma-float-drift 11s var(--ease-in-out-circ) infinite reverse; }

/* 轮播指示器 / 箭头 融入深海主题 */
.feature-carousel :deep(.el-carousel__indicators) { padding-bottom: 4px; }
.feature-carousel :deep(.el-carousel__button) { background: var(--deep-line); opacity: .9; border-radius: 999px; }
.feature-carousel :deep(.el-carousel__indicator.is-active .el-carousel__button) { background: var(--deep-glow); opacity: 1; }
.feature-carousel :deep(.el-carousel__arrow) {
  background: rgba(255, 255, 255, .10);
  color: var(--deep-text);
  box-shadow: none;
  border: 1px solid var(--deep-line);
}
.feature-carousel :deep(.el-carousel__arrow:hover) { background: rgba(255, 255, 255, .18); color: var(--deep-glow); }

/* ========== 平台模块 bento ========== */
/* 刻意不再给这一段单独铺一层更暗的水色底 + 顶边线:
   那等于在连续水体里横切一刀,让页面读起来像"三个各自成景的海"。
   现在全页共用同一个固定水体(sea-scene),分段只靠间距与标题。 */
.features {
  padding: 84px 28px;
}
/* 区块标题左对齐而非居中:VARIANCE 8 下居中会让整页节奏过于对称。
   注意中文排版不能用 ch 做宽度上限:ch 是数字 "0" 的宽度,一个汉字约 2ch,
   22ch 只有约 11 个汉字宽,会把标题挤成"核心模 / 块"这种单字成行。用 em。 */
.section-head { max-width: 1040px; margin: 0 auto 40px; text-align: left; }
.section-head h2 {
  font-size: clamp(23px, 2.3vw, 29px);
  margin: 0;
  max-width: 24em;
  text-wrap: balance;
  color: var(--deep-text);
}
.section-head p { color: var(--deep-text-2); margin: 14px 0 0; line-height: 1.8; max-width: 34em; }

.bento {
  max-width: 1040px;
  margin: 0 auto;
  display: grid;
  /* minmax(0, 1fr) 而不是 1fr:1fr 等于 minmax(auto, 1fr),列宽无法压到内容最小宽度以下,
     一旦某列出现长不可断内容就会把网格撑破。minmax(0, 1fr) 才能真正等分且不溢出。 */
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
}
.cell {
  position: relative;
  background:
    linear-gradient(180deg, rgba(255, 255, 255, .085), rgba(255, 255, 255, .03) 44%, rgba(255, 255, 255, .018)),
    rgba(255, 255, 255, .035);
  border: 1px solid var(--deep-line);
  border-radius: var(--radius-card);
  box-shadow: var(--deep-shadow), inset 0 1px 0 rgba(255, 255, 255, .13);
  padding: 24px;
  transition:
    transform .3s cubic-bezier(.16, 1, .3, 1),
    border-color .3s cubic-bezier(.16, 1, .3, 1),
    box-shadow .3s cubic-bezier(.16, 1, .3, 1);
}
.cell:hover {
  transform: translateY(-3px);
  border-color: rgba(95, 208, 216, .42);
  box-shadow: 0 20px 44px rgba(0, 0, 0, .38), inset 0 1px 0 rgba(255, 255, 255, .22);
}
.cell h3 { margin: 0 0 9px; font-size: 16.5px; color: var(--deep-text); }
/* 中文窄栏里 text-wrap: pretty 能避免"节/奏。"这类单字尾行 */
.cell p { color: var(--deep-text-2); line-height: 1.75; font-size: 13.5px; margin: 0; text-wrap: pretty; }
.cell-wide { grid-column: span 2; display: flex; flex-direction: column; }.mini-cites { display: flex; flex-wrap: wrap; gap: 8px; margin-top: auto; padding-top: 18px; }
.cell-tint { background: rgba(95, 208, 216, .13); border-color: rgba(95, 208, 216, .32); }
.cell-tint h3 { color: var(--deep-glow); }
/* 不用纯黑:纯黑叠色会让纵深塌掉,改用偏青的深海色。
   也不要压太暗——太暗会在水里读成一个"洞",而不是一块更深的玻璃。 */
.cell-deep {
  background:
    linear-gradient(180deg, rgba(255, 255, 255, .06), rgba(255, 255, 255, .015) 50%, rgba(255, 255, 255, .01)),
    rgba(4, 24, 32, .46);
  border-color: rgba(255, 255, 255, .11);
}
.cell-band {
  /* 1 / -1 而不是 span 3:span 3 在列数少于 3 的断点下会**隐式新建一列**,
     把原有列挤到只剩一百来像素(中文就会变成一字一行)。1 / -1 永远占满当前列数。 */
  grid-column: 1 / -1;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  padding: 20px 24px;
  background: rgba(95, 208, 216, .10);
  border-color: rgba(95, 208, 216, .26);
}
.cell-band h3 { margin: 0 0 4px; color: var(--deep-glow); }
.cell-band p { margin: 0; }
.band-note {
  flex: none;
  color: var(--deep-text-2);
  font-size: 13px;
  border-left: 1px solid var(--deep-line);
  padding-left: 24px;
}

/* ========== 学习路径 ========== */
.path {
  max-width: 1040px;
  margin: auto;
  padding: 84px 28px 96px;
}
.path-steps {
  list-style: none;
  margin: 0;
  padding: 0;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 40px;
  counter-reset: step;
}
.path-steps li {
  position: relative;
  padding-top: 26px;
  border-top: 2px solid var(--deep-line);
}
.path-steps li::before {
  content: '';
  position: absolute;
  top: -2px;
  left: 0;
  width: 56px;
  height: 2px;
  background: var(--deep-glow);
}
.step-num {
  display: block;
  font-size: 34px;
  font-weight: 800;
  color: var(--deep-glow);
  line-height: 1;
  margin-bottom: 14px;
  font-variant-numeric: tabular-nums;
}
.step-body h3 { margin: 0 0 8px; font-size: 16.5px; color: var(--deep-text); }
.step-body p { color: var(--deep-text-2); margin: 0; line-height: 1.75; font-size: 14px; }

footer {
  text-align: center;
  padding: 24px;
  color: var(--deep-text-3);
  font-size: 13px;
  border-top: 1px solid var(--deep-line);
}
footer p { margin: 0; }
footer .footer-note { margin-top: 8px; font-size: 12px; opacity: .85; }

/* 系统要求减少透明度时,毛玻璃退回实色底,保证可读 */
@media (prefers-reduced-transparency: reduce) {
  .answer-card {
    backdrop-filter: none;
    -webkit-backdrop-filter: none;
    background: rgba(9, 38, 50, .94);
  }
}

/* ========== 首次直达首页的入场:沉入海底 · 模块气泡上浮 ========== */
/* .intro-play 仅由 utils/entryIntro.js 判定为"通过网址直达首页"时加上;
   站内切页回首页不带该类,因此不重播。全部只动 transform / opacity。
   时长与延迟统一由 --motion-dur / --motion-delay 承载,
   以便 styles.css 的 reduced-motion 豁免规则把它们还原。 */

/* 内容整体下沉:从略高处落定,伴随轻微的水色变暗 */
.intro-play > .sink {
  --motion-dur: 1.05s;
  animation: sinkIn var(--motion-dur) cubic-bezier(.32, .72, 0, 1) backwards;
}
@keyframes sinkIn {
  from { transform: translateY(-16px); opacity: .72; }
  to   { transform: none; opacity: 1; }
}

/* 模块如气泡上浮:越过一点点再落定,带轻微横向摆动 */
.intro-play .cell,
.intro-play .path-steps li,
.intro-play .slide {
  --motion-dur: .78s;
  --motion-delay: 0s;
  will-change: transform, opacity;
  animation: bubbleUp var(--motion-dur) cubic-bezier(.16, 1, .3, 1)
             var(--motion-delay) backwards;
}
@keyframes bubbleUp {
  0%   { opacity: 0; transform: translateY(34px) translateX(-5px) scale(.975); }
  58%  { opacity: 1; transform: translateY(-4px) translateX(3px) scale(1); }
  100% { opacity: 1; transform: none; }
}

/* 错落:按阅读顺序约 50ms 递进,不是一起弹出 */
.intro-play .slide                      { --motion-delay: .16s; }
.intro-play .cell:nth-child(1)          { --motion-delay: .22s; }
.intro-play .cell:nth-child(2)          { --motion-delay: .27s; }
.intro-play .cell:nth-child(3)          { --motion-delay: .32s; }
.intro-play .cell:nth-child(4)          { --motion-delay: .37s; }
.intro-play .cell:nth-child(5)          { --motion-delay: .42s; }
.intro-play .cell:nth-child(6)          { --motion-delay: .47s; }
.intro-play .path-steps li:nth-child(1) { --motion-delay: .40s; }
.intro-play .path-steps li:nth-child(2) { --motion-delay: .46s; }
.intro-play .path-steps li:nth-child(3) { --motion-delay: .52s; }

/* ========== 响应式 ========== */
/* 断点只有两档,但每条规则都必须保证"不产生隐式列、不被内容撑破",
   所以全用 minmax(0, 1fr),跨列一律用 1 / -1 或显式回退。 */
@media (max-width: 960px) {
  .hero { grid-template-columns: minmax(0, 1fr); gap: 44px; padding-top: 40px; }
  .bento { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .cell-wide { grid-column: 1 / -1; }
  .path-steps { grid-template-columns: minmax(0, 1fr); gap: 30px; }
  .feature-carousel :deep(.el-carousel__container) { height: 440px !important; }
  .slide { grid-template-columns: minmax(0, 1fr); padding: 28px 24px; gap: 22px; }
  .slide-visual { min-height: 130px; }
}
@media (max-width: 640px) {
  .hero { padding: 32px 20px 60px; }
  .bento { grid-template-columns: minmax(0, 1fr); }
  .cell-wide { grid-column: auto; }
  .cell-band { grid-column: auto; flex-direction: column; align-items: flex-start; gap: 12px; }
  .band-note { border-left: none; padding-left: 0; border-top: 1px solid var(--deep-line); padding-top: 12px; }
}
</style>
