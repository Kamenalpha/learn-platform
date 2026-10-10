<template>
  <div class="explore-page" data-page-surface>
    <PublicHeader class="sink" active="/explore" />
    <main class="sink">
      <section class="explore-hero">
        <div class="hero-copy">
        <h1>先探索感兴趣的知识</h1>
        <span>任何人不登录都可以在这里阅读公开教材、浏览公开课程——涵盖计算机、数学、语言等各个领域，并从这里开始你的学习。</span>
        </div>
        <el-input v-model="keyword" size="large" placeholder="搜索公开课程或教材" clearable><template #prefix><el-icon><Search /></el-icon></template></el-input>
      </section>
      <section class="library">
        <div class="library-head"><div><h2>公开教材库</h2><p>已收录 {{ visibleCourses.length }} 门公开课程,均由学习者上传并自主公开</p></div><el-button text type="primary" @click="login">上传自己的资料需登录 <el-icon><Right /></el-icon></el-button></div>
        <div class="filter-row"><el-button v-for="item in filters" :key="item" :class="{ 'on-water': filter !== item }" :type="filter === item ? 'primary' : ''" round @click="filter = item">{{ item }}</el-button></div>
        <div class="course-grid">
          <article v-for="course in visibleCourses" :key="course.name" class="public-course water-deck ui-fx" role="button" tabindex="0"
                   :aria-label="'浏览课程：' + course.name" @click="openCourse(course)"
                   @keydown.enter.self="openCourse(course)" @keydown.space.self.prevent="openCourse(course)">
            <div class="course-top"><span class="course-icon" :class="course.color"><el-icon><component :is="course.icon" /></el-icon></span><el-tag effect="plain" round>{{ course.subject }}</el-tag></div>
            <h3>{{ course.name }}</h3>
            <p>{{ course.description }}</p>
            <div class="doc-count"><el-icon><Document /></el-icon>{{ course.docCount }} 份公开教材<span v-if="course.ownerName" class="owner">· 由 {{ course.ownerName }} 公开</span></div>
            <el-button type="primary" plain @click.stop="openCourse(course)">浏览教材 <el-icon><Right /></el-icon></el-button>
          </article>
        </div>
        <el-empty v-if="!visibleCourses.length" description="还没有公开课程,登录上传资料并设为公开,让更多人看到" />
      </section>

      <!-- 版权声明:公开内容注明来源与公开人,如若侵权可联系删除 -->
      <section class="copyright-note">
        <p class="note-box">
          <el-icon><InfoFilled /></el-icon>
          <span>
            本页公开课程与教材均由平台用户上传并公开、经管理员审核后展示,平台已标注公开人信息;相关内容版权归原作者所有。
            <strong>如若侵权,可联系平台管理员删除。</strong>
          </span>
        </p>
      </section>

      <section class="guest-notice"><div><el-icon><Lock /></el-icon><h2>登录后，建立你的专属学习空间</h2><p>上传资料、使用 AI 问答、制定计划、参加模拟考试，以及记录你的学习成长。浏览公开内容无需登录。</p></div><el-button type="primary" size="large" @click="login">登录 / 注册</el-button></section>
    </main>
    <el-drawer v-model="drawer" :title="selected?.name || '公开教材'" size="min(600px, 92vw)"><p class="drawer-intro">以下资料可供游客阅读。资料由用户上传并公开,版权归原作者所有,如若侵权可联系删除。登录后可收藏资料、进行智能问答与制定学习计划。</p><div v-if="docsLoading" class="drawer-loading"><el-icon class="is-loading"><Loading /></el-icon></div><div v-for="doc in selected?.docs || []" :key="doc.title" class="doc-item"><div><el-icon><Document /></el-icon><strong>{{ doc.title }}</strong><p>{{ doc.summary }}</p></div><el-button type="primary" plain @click="read(doc)">阅读</el-button></div></el-drawer>
    <el-dialog v-model="reader" :title="currentDoc?.title" width="min(700px, 92vw)">
      <p class="reading-source" v-if="currentDoc?.ownerName">上传公开：{{ currentDoc.ownerName }} · 内容版权归原作者所有</p>
      <p class="reading-content">{{ currentDoc?.content }}</p>
      <template #footer><el-button @click="reader = false">关闭</el-button><el-button type="primary" @click="login">登录后继续学习</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { Collection, Document, InfoFilled, Loading, Lock, Monitor, Right, Search } from '@element-plus/icons-vue'
import { api } from '../api'
import PublicHeader from '../components/PublicHeader.vue'

const router = useRouter(); const keyword = ref(''); const filter = ref('全部')
const drawer = ref(false); const reader = ref(false); const selected = ref(null); const currentDoc = ref(null)
const docsLoading = ref(false)

const iconFor = (subject) => ({ '计算机': Monitor, '计算机类': Monitor, '数学': Collection, '数学类': Collection, '语言': Document, '语言类': Document }[subject] || Collection)
const colorFor = (i) => ['blue', 'steel', 'orange', 'green'][i % 4]

// 内置示例:无后端/演示模式时的兜底,展示公开资源栏目形态
const doc = (title, summary, content) => ({ title, summary, content })
const fallbackCourses = [
  { name:'数字图像处理', subject:'计算机', color:'blue', icon:Monitor, ownerName:'示例用户', docCount:2, description:'从图像变换到增强、分割与特征提取的基础课程。', docs:[doc('图像增强与直方图均衡化','PDF · 已解析','图像增强用于改善图像视觉效果，常见方法包括空间域增强与频率域增强。直方图均衡化通过灰度累积分布函数拉伸图像的动态范围，从而提升整体对比度。'), doc('数字图像处理基础','课件 · 已解析','本教材介绍数字图像的基本表示、采样与量化，以及常用的灰度变换方法。')] },
  { name:'计算机图形学', subject:'计算机', color:'steel', icon:Collection, ownerName:'示例用户', docCount:1, description:'了解几何造型、图形绘制管线和真实感渲染。', docs:[doc('渲染管线与着色','Word · 已解析','图形渲染管线通常包括应用程序、几何处理与光栅化三个阶段。') ] },
  { name:'高等数学', subject:'数学', color:'orange', icon:Collection, ownerName:'示例用户', docCount:2, description:'函数、极限、微积分与常微分方程的系统学习。', docs:[doc('函数与极限导读','PDF · 已解析','极限用于描述变量无限接近某个值时函数的变化趋势，是微积分的基础概念。'), doc('导数与微分','课件 · 已解析','导数表示函数在某一点的瞬时变化率，可用于研究函数的单调性与极值。')] },
  { name:'大学英语', subject:'语言', color:'green', icon:Document, ownerName:'示例用户', docCount:1, description:'词汇、阅读与写作技巧的公开学习资料。', docs:[doc('学术阅读策略','PDF · 已解析','学术阅读应先快速识别文章主题和结构，再围绕关键论点进行精读与笔记。')] }
]

const courses = ref(fallbackCourses)

// 公开课程来自用户上传并公开(visibility=1);接口失败或空时回退到内置示例
onMounted(async () => {
  try {
    const list = await api.publicCourses()
    if (Array.isArray(list) && list.length) {
      courses.value = list.map((c, i) => ({
        id: c.courseId,
        name: c.courseName,
        description: c.description || '暂无简介',
        subject: c.subjectName || '综合',
        ownerName: c.ownerName || '平台用户',
        docCount: c.docCount ?? 0,
        icon: iconFor(c.subjectName),
        color: colorFor(i),
        docs: null
      }))
    }
  } catch (e) { /* 保持内置示例 */ }
})

const filters = computed(() => ['全部', ...new Set(courses.value.map((c) => c.subject))])
const visibleCourses = computed(() =>
  courses.value.filter((c) =>
    (filter.value === '全部' || c.subject === filter.value) &&
    `${c.name}${c.description}`.toLowerCase().includes(keyword.value.toLowerCase())))

async function openCourse(course) {
  selected.value = course
  drawer.value = true
  if (course.id && !course.docs) {
    docsLoading.value = true
    try {
      const docs = await api.publicCourseDocs(course.id)
      course.docs = (docs || []).map((d) => ({
        title: d.title,
        summary: `${(d.fileType || '文件').toUpperCase()} · ${d.chunkCount ?? 0} 个知识块 · 由 ${d.ownerName} 公开`,
        resourceId: d.resourceId
      }))
    } catch (e) {
      course.docs = []
    } finally {
      docsLoading.value = false
    }
  }
}

async function read(docItem) {
  currentDoc.value = { title: docItem.title, content: '', ownerName: '' }
  reader.value = true
  if (docItem.resourceId) {
    try {
      const data = await api.publicDocPreview(docItem.resourceId)
      currentDoc.value = {
        title: data.title || docItem.title,
        ownerName: data.ownerName || '',
        content: data.content || '该资料暂无可试读文本(可能尚未解析完成)。'
      }
    } catch (e) {
      currentDoc.value.content = '内容加载失败，请稍后重试。'
    }
    return
  }
  currentDoc.value = { title: docItem.title, content: docItem.content, ownerName: '' }
}

const login = () => router.push({ path:'/login', query:{ tab:'login' } })
</script>

<style scoped>
/* 水上的文字用 --on-water 一组 token(水体是深色,所以它们是浅色)。
   写 --on-water 而不是直接写 --paper,是为了让这一页将来换水层时文字自动跟着走。 */
.explore-page { min-height: 100%; background: transparent; color: var(--on-water); }

/* 内容抬到场景层之上(场景是 fixed + z-index:0,默认会盖住静态流内内容) */
.explore-page > .sink { position: relative; z-index: 1; }

.explore-hero {
  max-width: 1200px;
  margin: auto;
  padding: 72px 28px 54px;
  display: grid;
  grid-template-columns: minmax(0, 1.4fr) minmax(0, .8fr);
  align-items: end;
  gap: 40px;
  text-align: left;
}
.explore-hero h1 { margin: 0; font-size: clamp(32px, 3.6vw, 44px); color: var(--on-water); line-height: 1.3; }
.hero-copy { min-width: 0; }
.hero-copy > span { display: block; margin-top: 20px; color: var(--on-water-2); font-size: 15px; line-height: 1.85; }
.explore-hero .el-input { max-width: 560px; }

.library {
  max-width: 1200px;
  margin: auto;
  padding: 20px 28px 40px;
}
.library-head { display: flex; flex-wrap: wrap; justify-content: space-between; align-items: flex-end; gap: 12px; }
.library-head h2 { margin: 0; font-size: 24px; }
.library-head p { color: var(--on-water-3); margin: 8px 0 0; font-size: 13.5px; }

.filter-row { display: flex; flex-wrap: wrap; gap: 10px; margin: 26px 0; }
.filter-row :deep(.el-button.on-water) { color: var(--on-water-2); }

.course-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 24px; }
/* 载体走全站统一的工作面语汇(.water-deck,定义在 styles.css):
   自上而下的内光 + 1px 上边缘高光 + 落在面上的光斑 + 微透出后面的水。
   本页只补布局与悬停,不再本地重写一套背景/描边/阴影。 */
.public-course {
  display: flex;
  flex-direction: column;
  min-width: 0;
  min-height: 288px;
  padding: 30px;
  cursor: pointer;
  transition: transform var(--dur) var(--ease-out-quart), border-color var(--dur) var(--ease-out-quart);
}
.public-course:hover { transform: translateY(-5px); border-color: var(--accent-line); }
.course-top { display: flex; justify-content: space-between; align-items: start; }
.course-icon { display: grid; place-items: center; width: 48px; height: 48px; border-radius: 14px; font-size: 23px; }
.blue { background: var(--accent-wash); color: var(--accent-strong); }
/* 原名 purple(紫),海洋化后改用钢青,类名一并改掉免得名实不符 */
.steel { background: #e6eff4; color: #33667a; }
.orange { background: var(--gold-wash); color: var(--gold); }
.green { background: var(--jade-wash); color: var(--jade); }
.public-course h3 { margin: 24px 0 12px; color: var(--paper); font-size: 24px; line-height: 1.4; overflow-wrap: anywhere; }
.public-course p { color: var(--ink-2); font-size: 14px; line-height: 1.8; margin: 0; overflow-wrap: anywhere; }
.doc-count { display: flex; align-items: center; flex-wrap: wrap; gap: 6px; margin-top: auto; padding: 20px 0 14px; color: var(--ink-3); font-size: 13px; }
.doc-count .owner { color: var(--ink-3); }
.public-course > .el-button { align-self: start; }

.copyright-note {
  max-width: 1200px;
  margin: 0 auto;
  padding: 0 28px 34px;
}
/* 版权提示:语义上是"警告/注意",所以保留暖金记号;但**底色不再用奶白**——
   深水页面上贴一个奶白盒子会像外来物。改为"深水玻璃 + 金边 + 亮金字",
   语义不变,且与整页同属一片水。 */
.copyright-note .note-box {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  margin: 0;
  padding: 13px 16px;
  border: 1px solid rgba(224, 189, 110, .36);
  background: var(--water-glass);
  backdrop-filter: blur(12px) saturate(120%);
  -webkit-backdrop-filter: blur(12px) saturate(120%);
  border-radius: 10px;
  color: var(--on-water-2);
  font-size: 13px;
  line-height: 1.75;
}
.copyright-note strong { color: #e0bd6e; }
.copyright-note .el-icon { margin-top: 3px; color: #e0bd6e; }

/* 收尾的行动区不再是一整条纯色带(纯色带会把连续的水体横切一刀),
   改为"水上的玻璃带":半透明 + 上边缘的高光线,水仍从下面透上来。
   用 --water-glass* 而不是写死的白:水层变深之后,写死的白会变成一条刺眼的亮带。 */
.guest-notice {
  display: flex;
  flex-wrap: wrap;              /* 窄屏允许折行,不再把文字列硬挤成一条 */
  align-items: center;
  justify-content: space-between;
  gap: 25px;
  /* 原先用 padding: 44px max(28px, calc((100vw - 1144px) / 2)) 做居中。
     100vw 在窄视口/部分嵌入环境下不可靠(实测 320px 视口下仍按 1360 计算,
     两侧内边距各 108px),只剩 78px 给内容,标题被压到 24px 一字一行。
     用 % 代替 vw:百分比按包含块解析,任何宽度都正确。 */
  padding: 44px max(28px, calc((100% - 1144px) / 2));
  background: linear-gradient(180deg, var(--water-glass-2), var(--water-glass));
  backdrop-filter: blur(14px) saturate(120%);
  -webkit-backdrop-filter: blur(14px) saturate(120%);
  border-top: 1px solid var(--water-line);
  box-shadow: inset 0 1px 0 var(--water-hi);
}
.guest-notice > div { position: relative; padding-left: 54px; flex: 1 1 320px; min-width: 0; }
.guest-notice .el-icon { position: absolute; left: 0; top: 3px; color: var(--on-water-accent); font-size: 30px; }
.guest-notice h2 { margin: 0; color: var(--on-water); font-size: 21px; }
.guest-notice p { margin: 9px 0 0; color: var(--on-water-2); line-height: 1.75; }

.drawer-intro { color: var(--ink-2); line-height: 1.7; margin-top: 0; }
.drawer-loading { display: flex; justify-content: center; padding: 30px 0; color: var(--ink-3); }
.doc-item { display: flex; align-items: center; justify-content: space-between; gap: 16px; padding: 20px 0; border-bottom: 1px solid var(--line); }
.doc-item > div { min-width: 0; overflow-wrap: anywhere; }
.doc-item > .el-button { flex-shrink: 0; }
.doc-item strong { margin-left: 8px; color: var(--paper); }
.doc-item p { margin: 8px 0 0; color: var(--ink-2); font-size: 13px; line-height: 1.65; }
.reading-source { color: var(--ink-3); font-size: 12.5px; margin: 0 0 10px; }
.reading-content { white-space: pre-wrap; line-height: 1.9; color: var(--paper); }

@media (max-width: 900px) { .explore-hero { grid-template-columns: minmax(0, 1fr); gap: 28px; } }
@media (max-width: 600px) {
  .explore-hero { padding: 44px 20px 52px; }
  .explore-hero h1 { font-size: 30px; }
  .library { padding: 8px 20px 30px; }
  .copyright-note { padding: 0 20px 28px; }
  .course-grid { grid-template-columns: minmax(0, 1fr); }
  .public-course { padding: 24px; min-height: 270px; }
  .guest-notice { display: block; padding: 36px 20px; }
  .guest-notice > div { padding-left: 44px; }
  .guest-notice .el-button { margin-top: 20px; }
  .library-head { align-items: start; gap: 15px; }
  .library-head .el-button { white-space: normal; height: auto; text-align: left; }
}
</style>
