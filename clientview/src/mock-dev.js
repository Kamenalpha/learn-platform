// 演示数据层:仅当以 `npm run dev:mock` 启动(vite --mode mock)时加载,
// 用于无后端环境预览/截图页面样式,正常开发与生产构建完全不受影响。
import request from './utils/request'
import { api } from './api'

console.info('[mock] 已启用演示数据模式,所有接口返回内置示例数据')
// 演示没有 SSE 服务，明确走同一请求参数的本地同步适配器，避免请求真实后端。
api.askStream = async () => ({ completed: false, fallbackAllowed: true, error: null })

const courses = [
  { course_id: 1, subject_id: 1, subject_name: '数字媒体技术', owner_id: 2, visibility: 1, audit_status: 1, course_name: '数字图像处理', description: '数字媒体技术专业核心课程:图像变换、图像增强、图像分割、特征提取等', doc_count: 3 },
  { course_id: 2, subject_id: 1, subject_name: '数字媒体技术', owner_id: 1, visibility: 1, audit_status: 1, course_name: '计算机图形学', description: '图形绘制管线、几何造型、真实感渲染、交互技术等', doc_count: 1 },
  { course_id: 3, subject_id: 1, subject_name: '数字媒体技术', owner_id: 1, visibility: 1, audit_status: 1, course_name: '数字视频处理', description: '视频编码、运动估计、目标跟踪、视频结构化分析等', doc_count: 1 }
]

const docs = [
  { resourceId: 1, userId: 2, courseId: 1, chapterId: 11, title: '第2章 数字图像处理基础.pptx', fileType: 'ppt', parseStatus: 1, chunkCount: 1, fileSize: 5242880, visibility: 1, auditStatus: 1, failReason: null, createTime: '2026-08-28 10:20:00' },
  { resourceId: 2, userId: 2, courseId: 1, chapterId: 12, title: '第3章 图像增强与直方图均衡化.pdf', fileType: 'pdf', parseStatus: 1, chunkCount: 3, fileSize: 3145728, visibility: 1, auditStatus: 1, failReason: null, createTime: '2026-08-28 14:05:00' },
  { resourceId: 3, userId: 2, courseId: 1, title: '第4章 图像复原(扫描版).pdf', fileType: 'pdf', parseStatus: 2, chunkCount: 0, fileSize: 8912896, visibility: 1, auditStatus: 1, failReason: '演示扫描件未解析', createTime: '2026-08-29 09:12:00' },
  { resourceId: 4, userId: 1, courseId: 2, chapterId: 21, title: '第5章 渲染管线与着色.docx', fileType: 'word', parseStatus: 1, chunkCount: 1, fileSize: 2097152, visibility: 1, auditStatus: 1, failReason: null, createTime: '2026-08-29 16:40:00' },
  { resourceId: 5, userId: 1, courseId: 3, chapterId: 31, title: '第6章 视频编码基础讲义.txt', fileType: 'txt', parseStatus: 0, chunkCount: 0, fileSize: 52480, visibility: 1, auditStatus: 1, failReason: null, createTime: '2026-08-30 10:02:00' }
]

const chunks = [
  { chunkId: 1, resourceId: 2, chunkIndex: 0, pageNum: 1, content: '第3章 图像增强。图像增强的目的是改善图像的视觉效果,或使图像更适合于人或机器进行分析处理。增强技术可分为空间域方法与频率域方法两大类:空间域方法直接对像素灰度值操作,频率域方法则先经傅里叶变换到频域再处理。' },
  { chunkId: 2, resourceId: 2, chunkIndex: 1, pageNum: 41, content: '直方图均衡化(Histogram Equalization)是以累积分布函数为基础的灰度变换方法。设原图像灰度 r 的概率密度为 p_r(r),变换公式为 s = T(r) = (L-1)∫p_r(w)dw。均衡化后灰度级近似均匀分布,动态范围被拉开,图像整体对比度显著增强。' },
  { chunkId: 3, resourceId: 2, chunkIndex: 2, pageNum: 42, content: '直方图均衡化的局限性:它对整幅图像使用同一变换,属于全局增强,当图像中存在明显明暗差异的区域时,可能造成局部区域过增强或噪声放大。改进方法是自适应直方图均衡化(CLAHE),将图像分块并对每块限制对比度后分别均衡化。' },
  { chunkId: 12, resourceId: 1, chunkIndex: 0, pageNum: 17, content: '灰度变换:线性变换、对数变换、幂律(伽马)变换与直方图修正。直方图修正是增强图像对比度的重要手段。' },
  { chunkId: 21, resourceId: 4, chunkIndex: 0, pageNum: null, content: '渲染管线分为应用程序阶段、几何阶段和光栅化阶段。几何阶段完成顶点变换、投影与裁剪。' }
]

const source1 = { docId: 2, docTitle: '第3章 图像增强与直方图均衡化.pdf', page: 42, chunkId: 3, score: 0.892, snippet: '直方图均衡化的局限性:它对整幅图像使用同一变换,属于全局增强……改进方法是自适应直方图均衡化(CLAHE),将图像分块并对每块限制对比度后分别均衡化。' }
const source2 = { docId: 1, docTitle: '第2章 数字图像处理基础.pptx', page: 17, chunkId: 12, score: 0.835, snippet: '灰度变换:线性变换、对数变换、幂律(伽马)变换与直方图修正。直方图修正是增强图像对比度的重要手段。' }

const answer = `图像直方图均衡化(Histogram Equalization)是一种经典的全局图像增强方法。

1. 基本原理:通过灰度变换函数(累积分布函数)把原图像的灰度直方图调整为近似均匀分布,拉开灰度动态范围,从而增强整体对比度 [1];
2. 计算步骤:统计灰度直方图 → 计算累积分布函数 CDF → 按 s = (L-1)·CDF(r) 完成灰度映射 [2];
3. 局限与改进:全局均衡化对明暗差异大的图像易造成局部过增强,可改用自适应直方图均衡化(CLAHE)分块并限制对比度 [1]。`

const records = [
  { recordId: 101, userId: 1, sessionId: 's-001', question: '什么是图像直方图均衡化?', answer, reference: JSON.stringify([source1, source2]), isFavorite: 1, elapsedMs: 3820, createTime: '2026-08-30 10:24:11' },
  { recordId: 100, userId: 1, sessionId: 's-001', question: 'CLAHE和普通直方图均衡化有什么区别?', answer: 'CLAHE(自适应直方图均衡化)将图像划分为若干子块,对每个子块独立做均衡化,并限制累积直方图的幅度以抑制噪声放大,最后通过双线性插值消除块间边界,因而在局部对比度增强上优于全局均衡化 [1]。', reference: JSON.stringify([source1]), isFavorite: 0, elapsedMs: 4110, createTime: '2026-08-30 10:26:47' },
  { recordId: 99, userId: 1, sessionId: 's-002', question: '简述渲染管线的三个阶段', answer: '渲染管线分为应用程序阶段、几何阶段和光栅化阶段三个主要阶段 [1]。应用程序阶段负责场景管理与剔除;几何阶段完成顶点变换、投影与裁剪;光栅化阶段将图元转换为片元并着色输出到帧缓冲 [1][2]。', reference: JSON.stringify([{ docId: 4, docTitle: '第5章 渲染管线与着色.docx', page: null, chunkId: 21, score: 0.91, snippet: '渲染管线(Graphic Pipeline)的三个阶段……' }]), isFavorite: 1, elapsedMs: 3567, createTime: '2026-08-29 20:11:03' },
  { recordId: 98, userId: 1, sessionId: 's-002', question: '帧间预测编码的原理是什么?', answer: '帧间预测编码利用视频序列相邻帧之间的时域相关性,通过运动估计寻找最佳匹配块,只对预测残差进行编码传输,从而大幅压缩码率 [1]。', reference: JSON.stringify([{ docId: 5, docTitle: '第6章 视频编码基础讲义.txt', page: null, chunkId: 30, score: 0.88, snippet: '帧间预测……' }]), isFavorite: 0, elapsedMs: 3345, createTime: '2026-08-29 15:33:20' }
]

const sessions = [
  { sessionId: 's-001', lastQuestion: 'CLAHE和普通直方图均衡化有什么区别?', lastTime: '2026-08-30 10:26:47', msgCount: 2 },
  { sessionId: 's-002', lastQuestion: '帧间预测编码的原理是什么?', lastTime: '2026-08-29 15:33:20', msgCount: 2 },
  { sessionId: 's-003', lastQuestion: '什么是渲染管线?', lastTime: '2026-08-29 11:02:35', msgCount: 1 }
]

const graph = {
  nodes: [
    { id: '图像增强', name: '图像增强', value: 9 }, { id: '直方图均衡化', name: '直方图均衡化', value: 7 },
    { id: 'CLAHE', name: 'CLAHE', value: 5 }, { id: '图像分割', name: '图像分割', value: 6 },
    { id: '边缘检测', name: '边缘检测', value: 5 }, { id: 'Canny算子', name: 'Canny算子', value: 3 },
    { id: '卷积', name: '卷积', value: 4 }, { id: '傅里叶变换', name: '傅里叶变换', value: 4 },
    { id: '中值滤波', name: '中值滤波', value: 3 }, { id: '图像锐化', name: '图像锐化', value: 3 },
    { id: '图像复原', name: '图像复原', value: 2 }, { id: '退化模型', name: '退化模型', value: 2 }
  ],
  edges: [
    { source: '图像增强', target: '直方图均衡化', weight: 6 }, { source: '图像增强', target: '图像锐化', weight: 3 },
    { source: '图像增强', target: 'CLAHE', weight: 5 }, { source: '直方图均衡化', target: 'CLAHE', weight: 4 },
    { source: '图像分割', target: '边缘检测', weight: 4 }, { source: '边缘检测', target: 'Canny算子', weight: 3 },
    { source: '图像分割', target: '阈值分割', weight: 2 }, { source: '卷积', target: '中值滤波', weight: 2 },
    { source: '卷积', target: '傅里叶变换', weight: 3 }, { source: '图像锐化', target: '边缘检测', weight: 2 },
    { source: '图像复原', target: '退化模型', weight: 2 }, { source: '傅里叶变换', target: '图像复原', weight: 1 },
    { source: '中值滤波', target: '图像增强', weight: 2 }, { source: '卷积', target: '图像增强', weight: 3 }
  ]
}

const examText = `# 第三章 图像增强 · 知识点梳理与练习题

一、知识点梳理
1. 图像增强分类:空间域方法(直接处理像素)与频率域方法(经傅里叶变换后处理)[1];
2. 灰度变换:线性/对数/伽马变换,直方图均衡化与直方图规定化 [1][2];
3. 空间滤波:平滑滤波(均值、中值)与锐化滤波(Laplacian、Sobel)[2];
4. 自适应增强:CLAHE 分块均衡化与对比度限制 [1]。

二、重点考点
1. 直方图均衡化的推导与应用(简答/计算,常考);
2. 中值滤波与均值滤波对椒盐噪声的处理效果对比(简答);
3. Laplacian 算子锐化的原理(名词解释)。

三、练习题
1.(名词解释)直方图均衡化:
   答:通过累积分布函数变换使图像灰度级近似均匀分布、扩展动态范围的增强方法。
2.(简答)比较均值滤波与中值滤波:
   答:均值滤波线性平滑、对椒盐噪声效果差且模糊边缘;中值滤波非线性、能有效去除椒盐噪声并较好保护边缘。
3.(计算)给出一幅 3bit 灰度图像的直方图,求均衡化后的灰度映射表。
   答:统计各灰度级频数 → 归一化 → 累积分布 → 乘以(L-1)=7 取整映射。
4.(简答)为什么 CLAHE 能抑制噪声放大?
   答:对每个子块的累积直方图设置幅度上限,超出部分均匀重分配,避免局部对比度被过度拉伸。
5.(应用)设计一张暗背景通知照片的增强流程。
   答:伽马校正提亮 → CLAHE 局部增强 → 轻度中值滤波去噪。`

const kbConfig = { topK: 5, similarityThreshold: 0.5, chunkSize: 500, chunkOverlap: 50, promptSuffix: '' }

const kbStatus = { chromaUrl: 'localhost:8000', collection: 'rag_edu_knowledge', embedBatchSize: 16, chunkSize: 500, chunkOverlap: 50, docTotal: 7, docParsed: 6 }

const overview = { userCount: 5, docCount: 7, parsedCount: 6, chunkCount: 386, qaCount: 128 }

const trend = (() => {
  const out = []
  for (let i = 6; i >= 0; i--) {
    const d = new Date(Date.now() - i * 86400000)
    out.push({ date: `${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`, count: [8, 12, 9, 15, 22, 18, 26][6 - i] })
  }
  return out
})()

const docsByCourse = [
  { name: '数字图像处理', value: 4 },
  { name: '计算机图形学', value: 2 },
  { name: '数字视频处理', value: 1 }
]

const qaLogs = {
  total: 128,
  records: records.map((r, i) => ({ ...r, recordId: 128 - i, answer: r.answer.slice(0, 60) + '...', reference: r.reference.slice(0, 110) + '...' }))
}

const users = [
  { userId: 1, username: 'admin', password: null, nickname: '管理员', role: 1, createTime: '2026-08-20 09:00:00' },
  { userId: 2, username: 'student', password: null, nickname: '测试学生', role: 0, createTime: '2026-08-20 09:00:00' },
  { userId: 3, username: '2023221101', password: null, nickname: '王同学', role: 0, createTime: '2026-08-25 14:22:10' },
  { userId: 4, username: '2023221102', password: null, nickname: '李同学', role: 0, createTime: '2026-08-26 10:11:45' },
  { userId: 5, username: '2023221103', password: null, nickname: '张同学', role: 0, createTime: '2026-08-27 19:30:02' }
]

const delay = (ms) => new Promise((resolve) => setTimeout(resolve, ms))

// —— 分类(学科 → 课程 → 章节 → 知识点):知识库页的四级结构 ——
const subjects = [
  { subjectId: 1, subjectName: '数字媒体技术' },
  { subjectId: 2, subjectName: '计算机基础' },
  { subjectId: 3, subjectName: '高等数学' }
]

const chapters = [
  { chapterId: 11, courseId: 1, parentId: null, chapterName: '第2章 数字图像处理基础' },
  { chapterId: 12, courseId: 1, parentId: null, chapterName: '第3章 图像增强' },
  { chapterId: 13, courseId: 1, parentId: 12, chapterName: '3.2 直方图均衡化' },
  { chapterId: 21, courseId: 2, parentId: null, chapterName: '第5章 渲染管线与着色' },
  { chapterId: 31, courseId: 3, parentId: null, chapterName: '第6章 视频编码基础' }
]

const knowledgePoints = [
  { kpId: 111, chapterId: 11, kpName: '采样与量化' },
  { kpId: 121, chapterId: 12, kpName: '空间域增强' },
  { kpId: 122, chapterId: 12, kpName: '频率域增强' },
  { kpId: 131, chapterId: 13, kpName: '累积分布函数' }
]

// —— 学习计划(状态:0 进行中 / 1 已完成 / 2 已取消,与 StudyPlan 的映射一致) ——
const plans = [
  { planId: 1, title: '数字图像处理期末冲刺', goal: '两周内过完第 2–5 章,并完成两套样卷', startDate: '2026-10-01', endDate: '2026-10-15', status: 0 },
  { planId: 2, title: '图形学补基础', goal: '补齐渲染管线与几何变换', startDate: '2026-10-05', endDate: '2026-10-30', status: 0 },
  { planId: 3, title: '英语学术阅读', goal: '每天精读一篇摘要并记 10 个词', startDate: '2026-09-20', endDate: '2026-10-20', status: 1 }
]

const planTasks = {
  1: [
    { taskId: 101, title: '读完第2章并整理笔记', done: 1, planDate: '2026-10-03' },
    { taskId: 102, title: '手推一遍 CDF 灰度映射', done: 1, planDate: '2026-10-06' },
    { taskId: 103, title: '做 2024 年样卷(限时)', done: 0, planDate: '2026-10-12' }
  ],
  2: [
    { taskId: 201, title: '复习顶点变换与投影矩阵', done: 0, planDate: '2026-10-10' }
  ],
  3: [
    { taskId: 301, title: '《RAG 综述》摘要精读', done: 1, planDate: '2026-10-04' }
  ]
}

// —— 社区(帖子/问答) ——
const communityPosts = [
  { post_id: 1, type: 1, title: '直方图均衡化为什么会让噪声变明显?', content: '做图像增强作业时发现,均衡化之后平坦区域的颗粒感变重了。是因为灰度级被拉开吗?有没有既能增强对比度又不太放大噪声的做法?', audit_status: 1, like_count: 12, comment_count: 2, view_count: 86, author_name: '王同学', create_time: '2026-10-08 20:14:00' },
  { post_id: 2, type: 0, title: '我把「空间域 vs 频率域」整理成了一页对照表', content: '空间域直接对像素灰度操作,频率域先做傅里叶变换再处理。前者直观、后者适合周期性噪声。附上我的对照表,欢迎补充。', audit_status: 1, like_count: 21, comment_count: 1, view_count: 143, author_name: '李同学', create_time: '2026-10-07 15:02:00' },
  { post_id: 3, type: 1, title: '渲染管线的三个阶段,几何阶段到底做了什么?', content: '课本写"顶点变换、投影、裁剪",但我不太清楚裁剪发生在投影之前还是之后,求指点。', audit_status: 0, like_count: 3, comment_count: 0, view_count: 27, author_name: '张同学', create_time: '2026-10-09 09:41:00' }
]

communityPosts.forEach((post, i) => { post.user_id = i + 3 })

const communityDetail = {
  1: {
    post: communityPosts[0],
    answers: [
      { answer_id: 11, author_name: '李同学', content: '是的。均衡化把原本挤在一起的灰度级拉开,近似均匀分布,原本不明显的小幅灰度波动也被同比放大了,平坦区的噪声因此更显眼。改进方向是自适应直方图均衡化(CLAHE):分块处理并对每块的对比度增幅设上限,再双线性插值消除块间边界。', is_accepted: 1 },
      { answer_id: 12, author_name: '测试学生', content: '补充一点:均衡化是全局变换,对整幅图用同一个 CDF,所以局部明暗差异大的图容易被过增强。', is_accepted: 0 }
    ],
    comments: [
      { comment_id: 11, author_name: '张同学', content: '原来如此,我一直以为是自己预处理没做好。' }
    ]
  },
  2: {
    post: communityPosts[1],
    answers: [],
    comments: [
      { comment_id: 21, author_name: '王同学', content: '对照表很清晰,收藏了。' }
    ]
  },
  3: {
    post: communityPosts[2],
    answers: [],
    comments: []
  }
}

const assistants = [
  { assistantId: 1, name: '数字图像处理助教', courseIds: [1], systemPrompt: '你只依据绑定的课程资料回答,答不出就说资料里没有。' },
  { assistantId: 2, name: '图形学答疑', courseIds: [2], systemPrompt: '讲解渲染管线时多画流程步骤,少下结论。' }
]

// —— 复习中心(到期错题;答案要走 reveal 才下发,与真实接口一致) ——
// qtype 用后端的数字编码(0 单选 / 1 多选 / 2 判断 / 3 填空 / 4 简答),
// status 用调度器派生出的字符串状态(见 ReviewCenter 的 statusText/statusTag)。
const reviewItems = [
  { mistakeId: 1, qtype: 0, status: 'due', stem: '直方图均衡化所依据的灰度变换函数是?', options: ['A. 灰度直方图', 'B. 累积分布函数 CDF', 'C. 概率密度函数 PDF', 'D. 傅里叶变换'], wrongCount: 3, stage: 2 },
  { mistakeId: 2, qtype: 2, status: 'retrying', stem: '渲染管线的裁剪发生在投影变换之前。', options: null, wrongCount: 1, stage: 1 },
  { mistakeId: 3, qtype: 3, status: 'due', stem: '帧间预测编码只对 ______ 进行编码传输。', options: null, wrongCount: 2, stage: 1 }
]

const reviewAnswers = {
  1: { answer: 'B', analysis: '均衡化的变换是 s = (L-1)·CDF(r),灰度级按累积分布函数被重新映射,因此答案依 CDF 而非直方图本身。' },
  2: { answer: '错误', analysis: '裁剪在投影之后(部分管线在透视除法之前做视锥体裁剪),此时才知道哪些图元落在视口内。' },
  3: { answer: '预测残差', analysis: '利用相邻帧的时域相关性做运动估计,传输的是残差,从而大幅压低码率。' }
}

const projectExample = {
  projectId: 1, userId: 1, projectTitle: '图像增强实验', requirement: '比较直方图均衡化与 CLAHE 的增强效果。',
  techSolution: '演示方案：以相同输入比较全局均衡化和 CLAHE，观察对比度、噪声与边缘细节。',
  taskList: JSON.stringify(['准备明暗差异明显的样例图像', '实现灰度映射并比较增强结果', '记录参数与实验结论']),
  stagePlan: JSON.stringify(['第一阶段：整理资料与实验输入', '第二阶段：完成算法对比', '第三阶段：整理实验报告']),
  docContent: '演示报告大纲\n1. 实验目标\n2. 图像增强原理\n3. 参数与结果对比\n4. 局限与改进',
  createTime: '2026-10-08 10:00:00'
}
const projects = [projectExample]

// ponytail: 演示只复用固定题库，重复取题满足题量；真实生成与主观题评分仍由后端模型完成。
const questionBank = {
  1: [
    { ...reviewItems[0], ...reviewAnswers[1] },
    { qtype: 1, stem: '以下哪些属于图像增强方法？', options: ['A. 灰度变换', 'B. 空间滤波', 'C. 直方图均衡化', 'D. 文件重命名'], answer: 'A,B,C', analysis: '灰度变换、空间滤波和直方图均衡化都能改变图像视觉效果。' },
    { qtype: 2, stem: '全局直方图均衡化对每个图像子块使用不同的 CDF。', options: null, answer: '错', analysis: '全局均衡化对整幅图使用同一个 CDF；CLAHE 才分块处理。' },
    { qtype: 3, stem: '直方图均衡化的灰度映射依据 ______。', options: null, answer: '累积分布函数', analysis: reviewAnswers[1].analysis },
    { qtype: 4, stem: '说明直方图均衡化的原理及局限。', options: null, answer, analysis: '说明 CDF 灰度映射、对比度增强和噪声放大，并联系 CLAHE。' }
  ],
  2: [{ ...reviewItems[1], ...reviewAnswers[2], answer: '错' },
    { qtype: 4, stem: records[2].question, options: null, answer: records[2].answer, analysis: '按应用程序、几何、光栅化三个阶段说明职责。' }],
  3: [{ ...reviewItems[2], ...reviewAnswers[3] },
    { qtype: 4, stem: records[3].question, options: null, answer: records[3].answer, analysis: '说明时域相关性、运动估计与残差编码。' }]
}
const papers = new Map()
const exams = []
const examResults = new Map()
const mistakes = reviewItems.map((item, i) => ({ ...item, ...reviewAnswers[item.mistakeId], courseId: i + 1, questionId: i + 1, nextReviewTime: null }))
const likedPosts = new Set()
let nextId = 1000

const safeQuestions = (questions) => questions.map(({ questionId, qtype, stem, options, difficulty, sourceType }) =>
  ({ questionId, qtype, stem, options, difficulty, sourceType }))

function makePaper(courseId, count, sourceType = 0, difficulty = 3) {
  const course = courses.find((c) => c.course_id === Number(courseId))
  if (!course || !Number.isInteger(count) || count < 1 || count > 20) throw new Error('请选择课程并设置 1–20 道题')
  const bank = questionBank[course.course_id]
  const questions = Array.from({ length: count }, (_, i) => ({
    ...bank[i % bank.length], questionId: ++nextId, difficulty, sourceType
  }))
  const paper = { paperId: ++nextId, userId: currentUser.userId, title: '演示练习 · ' + course.course_name,
    sourceType, difficulty, totalScore: count * 10, durationMin: sourceType === 3 ? 0 : 30 }
  papers.set(paper.paperId, { paper, questions, courseId: course.course_id })
  return { paperId: paper.paperId, title: paper.title, questions: safeQuestions(questions) }
}

// 登录/注册:演示模式也要能进工作台。
// 少了这一段,路由守卫会因为拿不到 token 把所有人挡在公开页外——而演示环境的价值
// 恰恰在于能走完「登录 → 下潜 → 工作台」这条链路(工作台的水色与公开页完全不同)。
// 口令不校验(演示),但按用户名分角色:student* → 学习者,其余 → 管理员,
// 因为管理端页面(数据看板/用户管理/知识库管理)在 mock 里都有数据,值得看得到。
function demoUser(username) {
  const isStudent = String(username || '').toLowerCase().startsWith('student')
  return isStudent
    ? { userId: 2, username: 'student', nickname: '测试学生', role: 0 }
    : { userId: 1, username: username || 'admin', nickname: '管理员', role: 1 }
}
let currentUser = demoUser('admin')

async function route(method, url, params, body, headers) {
  if (url === '/auth/login') {
    currentUser = demoUser(body?.username)
    return { token: 'mock-token-' + currentUser.userId, ...currentUser }
  }
  if (url === '/auth/register') return true
  if (url === '/auth/me') {
    currentUser = demoUser(String(headers?.Authorization || '').includes('mock-token-2') ? 'student' : 'admin')
    return currentUser
  }
  if (url === '/subjects') return subjects
  if (url === '/courses') return courses
  if (/^\/chapters\/course\/\d+$/.test(url)) {
    return chapters.filter((c) => c.courseId === Number(url.split('/').pop()))
  }
  if (/^\/knowledge-points\/chapter\/\d+$/.test(url)) {
    return knowledgePoints.filter((k) => k.chapterId === Number(url.split('/').pop()))
  }
  if (url === '/plans') {
    if (method === 'post') {
      const plan = { ...body, planId: ++nextId, userId: currentUser.userId, status: 0 }
      plans.unshift(plan)
      planTasks[plan.planId] = []
      return plan
    }
    if (method === 'put') {
      const plan = plans.find((p) => p.planId === Number(body.planId))
      if (!plan) throw new Error('计划不存在')
      return Object.assign(plan, body)
    }
    return plans
  }
  if (/^\/plans\/\d+$/.test(url)) {
    const planId = Number(url.split('/').pop())
    const index = plans.findIndex((p) => p.planId === planId)
    if (index < 0) throw new Error('计划不存在')
    if (method === 'delete') {
      plans.splice(index, 1)
      delete planTasks[planId]
      return null
    }
    return { plan: plans[index], tasks: planTasks[planId] || [] }
  }
  if (/^\/plans\/\d+\/tasks$/.test(url) && method === 'post') {
    const planId = Number(url.split('/')[2])
    if (!planTasks[planId]) throw new Error('计划不存在')
    const task = { ...body, taskId: ++nextId, planId, done: 0 }
    planTasks[planId].push(task)
    return task
  }
  if (/^\/plans\/tasks\/\d+(\/toggle)?$/.test(url)) {
    const taskId = Number(url.split('/')[3])
    const tasks = Object.values(planTasks).find((list) => list.some((t) => t.taskId === taskId))
    if (!tasks) throw new Error('任务不存在')
    const index = tasks.findIndex((t) => t.taskId === taskId)
    if (method === 'delete') { tasks.splice(index, 1); return null }
    if (method === 'post' && url.endsWith('/toggle')) {
      tasks[index].done = tasks[index].done === 1 ? 0 : 1
      return tasks[index]
    }
  }
  if (url === '/projects') {
    if (method === 'post') {
      const project = { ...projectExample, ...body, projectId: ++nextId, userId: currentUser.userId,
        techSolution: '演示模板：请依据项目需求调整以下图像增强实验方案。', createTime: new Date().toISOString() }
      projects.unshift(project)
      return project
    }
    return projects
  }
  if (/^\/projects\/\d+$/.test(url)) {
    const index = projects.findIndex((p) => p.projectId === Number(url.split('/').pop()))
    if (index < 0) throw new Error('项目不存在')
    if (method === 'delete') { projects.splice(index, 1); return null }
    return projects[index]
  }
  if (url === '/community/posts') {
    if (method === 'post') {
      const post = { post_id: ++nextId, user_id: currentUser.userId, type: body.type ?? 0,
        title: body.title, content: body.content, course_id: body.courseId, audit_status: 0,
        like_count: 0, comment_count: 0, view_count: 0, author_name: currentUser.nickname, create_time: new Date().toISOString() }
      communityPosts.unshift(post)
      communityDetail[post.post_id] = { post, answers: [], comments: [] }
      return { ...body, postId: post.post_id, userId: currentUser.userId, auditStatus: 0 }
    }
    return communityPosts.filter((p) => (params.type == null || p.type === Number(params.type)) &&
      (params.courseId == null || p.course_id === Number(params.courseId)))
  }
  if (/^\/community\/posts\/\d+$/.test(url)) {
    const detail = communityDetail[Number(url.split('/').pop())]
    if (!detail) throw new Error('帖子不存在')
    return detail
  }
  if (/^\/community\/posts\/\d+\/(answers|comments|like)$/.test(url) && method === 'post') {
    const detail = communityDetail[Number(url.split('/')[3])]
    if (!detail) throw new Error('帖子不存在')
    if (url.endsWith('/like')) {
      const key = currentUser.userId + ':' + detail.post.post_id
      const liked = !likedPosts.has(key)
      if (liked) likedPosts.add(key); else likedPosts.delete(key)
      detail.post.like_count += liked ? 1 : -1
      return liked
    }
    const isAnswer = url.endsWith('/answers')
    const replyId = ++nextId
    detail[isAnswer ? 'answers' : 'comments'].push({ [isAnswer ? 'answer_id' : 'comment_id']: replyId,
      user_id: currentUser.userId, author_name: currentUser.nickname, content: body.content, is_accepted: 0 })
    if (!isAnswer) detail.post.comment_count++
    return { [isAnswer ? 'answerId' : 'commentId']: replyId, postId: detail.post.post_id,
      userId: currentUser.userId, content: body.content, isAccepted: 0 }
  }
  if (/^\/community\/answers\/\d+\/accept$/.test(url) && method === 'post') {
    const answerId = Number(url.split('/')[3])
    const detail = Object.values(communityDetail).find((d) => d.answers.some((a) => a.answer_id === answerId))
    if (!detail || detail.post.user_id !== currentUser.userId) throw new Error('仅帖主可采纳回答')
    detail.answers.forEach((a) => { a.is_accepted = a.answer_id === answerId ? 1 : 0 })
    return null
  }
  if (url === '/assistants') return assistants
  if (url === '/review/due') return { items: reviewItems, dueCount: reviewItems.length }
  if (/^\/review\/\d+\/reveal$/.test(url)) {
    return reviewAnswers[Number(url.split('/')[2])] || { answer: '—', analysis: '' }
  }
  if (/^\/review\/\d+\/feedback$/.test(url)) {
    return params.correct
      ? { mastered: false, nextReviewTime: '2026-10-12 09:00:00' }
      : { mastered: false, nextReviewTime: '2026-10-09 21:00:00' }
  }
  if (url === '/public/courses') return courses.filter(c => c.visibility === 1 && c.audit_status === 1).map(c => ({
    courseId: c.course_id, courseName: c.course_name, subjectName: c.subject_name, description: c.description,
    ownerName: '演示学习者', docCount: docs.filter(d => d.courseId === c.course_id && d.visibility === 1 && d.auditStatus === 1).length
  }))
  if (/^\/public\/courses\/\d+\/docs$/.test(url)) {
    const id = Number(url.split('/')[3])
    if (!courses.some(c => c.course_id === id && c.visibility === 1 && c.audit_status === 1)) throw new Error('课程未公开')
    return docs.filter(d => d.courseId === id && d.visibility === 1 && d.auditStatus === 1).map(d => ({ ...d, ownerName: '演示学习者' }))
  }
  if (/^\/public\/docs\/\d+\/preview$/.test(url)) {
    const resource = docs.find(d => d.resourceId === Number(url.split('/')[3]) && d.visibility === 1 && d.auditStatus === 1)
    if (!resource || !courses.some(c => c.course_id === resource.courseId && c.visibility === 1 && c.audit_status === 1)) throw new Error('资料未公开')
    return { resourceId: resource.resourceId, title: resource.title, ownerName: '演示学习者',
      content: chunks.filter(c => c.resourceId === resource.resourceId).map(c => c.content).join('\n\n') }
  }
  if (url === '/docs') return params.courseId ? docs.filter((d) => d.courseId === Number(params.courseId)) : docs
  if (/^\/docs\/\d+\/reparse$/.test(url)) {
    const resource = docs.find(d => d.resourceId === Number(url.split('/')[2]))
    if (!resource) throw new Error('资料不存在')
    if (resource.parseStatus !== 1) resource.failReason = '演示模式不执行文件解析，请在连接后端后重试。'
    return resource
  }
  if (/^\/docs\/\d+(\/file)?$/.test(url)) {
    const resource = docs.find((d) => d.resourceId === Number(url.split('/')[2]))
    if (!resource) throw new Error('资料不存在')
    const content = chunks.filter((c) => c.resourceId === resource.resourceId)
    if (url.endsWith('/file')) return new Blob(['演示资料文本摘录（非原文件）\n' + resource.title + '\n\n' + content.map((c) => c.content).join('\n\n')], { type: 'text/plain;charset=utf-8' })
    return { resource, chunks: content }
  }
  if (url === '/chat/sessions') return sessions
  if (url === '/chat/records') return records
  if (url === '/chat/favorites') return records.filter((r) => r.isFavorite === 1)
  if (url === '/chat/history') return records.filter((r) => !params.sessionId || r.sessionId === params.sessionId)
  if (url === '/chat/ask') {
    if (body.courseId != null) {
      const course = courses.find(c => c.course_id === body.courseId)
      if (!course) throw new Error('课程不存在或无权限')
      const scopedDocs = docs.filter(d => d.courseId === body.courseId && d.parseStatus === 1 && d.chunkCount > 0)
      const scopedChunks = chunks.filter(c => scopedDocs.some(d => d.resourceId === c.resourceId)).slice(0, 2)
      return { recordId: 129, answer: scopedChunks.length
        ? '演示摘录：' + scopedChunks.map((c, i) => c.content + ` [${i + 1}]`).join('\n\n') : '知识库中暂无相关内容',
      references: scopedChunks.map(c => ({ docId: c.resourceId, docTitle: scopedDocs.find(d => d.resourceId === c.resourceId).title,
        snippet: c.content, chunkId: c.chunkId, page: c.pageNum })), elapsedMs: 0 }
    }
    return { recordId: 129, answer, references: [source1, source2], elapsedMs: 3820 }
  }
  if (/^\/chat\/\d+\/favorite$/.test(url)) {
    const record = records.find((r) => r.recordId === Number(url.split('/')[2]))
    if (!record) throw new Error('问答记录不存在')
    record.isFavorite = record.isFavorite === 1 ? 0 : 1
    return record.isFavorite === 1
  }
  if (url === '/exam/generate' && method === 'post') {
    if (body.resourceId && !docs.some((d) => d.resourceId === Number(body.resourceId) && d.courseId === Number(body.courseId))) throw new Error('资料不属于所选课程')
    return makePaper(body.courseId, Number(body.count ?? 5), body.sourceType ?? 0, body.difficulty ?? 3)
  }
  if (/^\/exam\/paper\/\d+(\/start)?$/.test(url)) {
    const entry = papers.get(Number(url.split('/')[3]))
    if (!entry) throw new Error('试卷不存在')
    const { paper, questions } = entry
    if (method === 'post' && url.endsWith('/start')) {
      const startTime = new Date().toISOString()
      const deadline = paper.durationMin ? new Date(Date.now() + paper.durationMin * 60000).toISOString() : null
      const exam = { examId: ++nextId, ...paper, startTime, deadline, score: 0, status: 0, endTime: null }
      exams.unshift(exam)
      return { examId: exam.examId, paperId: paper.paperId, title: paper.title, startTime, deadline,
        durationMin: paper.durationMin, questions: safeQuestions(questions) }
    }
    return { paper, questions: safeQuestions(questions) }
  }
  if (url === '/exam/submit' && method === 'post') {
    const exam = exams.find((e) => e.examId === Number(body.examId))
    if (!exam || exam.status !== 0) throw new Error('考试不存在或已经交卷')
    const { questions, courseId } = papers.get(exam.paperId)
    const submitted = new Map()
    for (const a of body.answers || []) {
      if (!questions.some((q) => q.questionId === a.questionId) || submitted.has(a.questionId)) throw new Error('作答题目不属于试卷或重复提交')
      submitted.set(a.questionId, String(a.userAnswer ?? ''))
    }
    exam.endTime = new Date().toISOString()
    if (exam.deadline && Date.now() > new Date(exam.deadline).getTime()) {
      exam.status = 2
      return { examId: exam.examId, status: 'expired', message: '考试已截止', startTime: exam.startTime, endTime: exam.deadline }
    }
    const items = questions.map((q, i) => {
      const userAnswer = submitted.get(q.questionId) || ''
      const correct = q.qtype <= 2 && userAnswer.replace(/\s+/g, '').toLowerCase() === q.answer.replace(/\s+/g, '').toLowerCase()
      if (q.qtype <= 2 && !correct) mistakes.unshift({ mistakeId: ++nextId, questionId: q.questionId,
        courseId, stem: q.stem, answer: q.answer,
        analysis: q.analysis, wrongCount: 1, status: 'due', stage: 0, nextReviewTime: null })
      return { order: i + 1, questionId: q.questionId, qtype: q.qtype, stem: q.stem, options: q.options,
        userAnswer, correctAnswer: q.answer, analysis: q.analysis, correct, score: correct ? 10 : 0,
        ...(q.qtype > 2 ? { correct: null, aiFailed: true, aiScore: null, aiComment: '演示模式未调用模型，请对照参考答案自评。' } : {}) }
    })
    exam.status = 1
    exam.score = items.reduce((sum, item) => sum + item.score, 0)
    const result = { examId: exam.examId, status: 'submitted', canRetry: items.some((item) => item.aiFailed), score: exam.score, total: questions.length * 10,
      startTime: exam.startTime, endTime: exam.endTime, items }
    examResults.set(exam.examId, result)
    return result
  }
  if (url === '/exam/exams') return exams
  if (/^\/exam\/exams\/\d+(\/retry)?$/.test(url)) {
    const exam = exams.find((e) => e.examId === Number(url.split('/')[3]))
    if (!exam) throw new Error('考试不存在')
    const result = examResults.get(exam.examId)
    if (url.endsWith('/retry') && method === 'post') {
      if (!result?.canRetry) throw new Error('当前没有可重试评分')
      // 演示仅重用已保存的结果；未接入模型时不会伪造评分成功。
      return result
    }
    return result || { examId: exam.examId, status: exam.status === 2 ? 'expired' : 'in_progress',
      startTime: exam.startTime, endTime: exam.endTime, canRetry: false }
  }
  if (url === '/exam/mistakes') return mistakes
  if (/^\/exam\/mistakes\/\d+\/master$/.test(url) && method === 'post') {
    const index = mistakes.findIndex((m) => m.mistakeId === Number(url.split('/')[3]))
    if (index < 0) throw new Error('错题不存在')
    mistakes.splice(index, 1)
    return null
  }
  if (/^\/exam\/mistakes\/\d+\/variants$/.test(url) && method === 'post') {
    const mistake = mistakes.find((m) => m.mistakeId === Number(url.split('/')[3]))
    if (!mistake) throw new Error('错题不存在')
    return makePaper(mistake.courseId, 3, 3)
  }
  if (url === '/assist/graph') return graph
  if (url === '/assist/exam') return examText
  if (url === '/admin/kb/config') return kbConfig
  if (url === '/admin/kb/status') return kbStatus
  if (/^\/admin\/kb\/rebuild\/\d+$/.test(url)) return { total: 7, success: 6, failed: 1 }
  if (url === '/admin/stats/overview') return overview
  if (url === '/admin/stats/qa-trend') return trend
  if (url === '/admin/stats/docs-by-course') return docsByCourse
  if (url === '/admin/stats/qa-logs') return qaLogs
  if (url === '/admin/stats/ai-usage') {
    const today = new Date()
    // 演示未调用模型、未记真实额度；空用量仍遵循 StatsService 的完整返回契约。
    return { month: String(today.getFullYear()) + String(today.getMonth() + 1).padStart(2, '0'),
      byAction: [], topUsers: [], recent: [] }
  }
  if (url === '/admin/users') return users
  return null
}

request.defaults.adapter = async (config) => {
  let data, message = 'success', code = 0
  try {
    data = await route(
      (config.method || 'get').toLowerCase(),
      (config.url || '').replace(/\?.*$/, ''),
      config.params || {},
      (typeof config.data === 'string' ? JSON.parse(config.data || '{}') : config.data) || {},
      config.headers
    )
  } catch (error) { code = 400; message = error.message; data = null }
  await delay(250 + Math.random() * 350) // 模拟网络延迟
  // 响应独立于内存数据，避免组件更新收藏/点赞时直接改动“服务端”记录。
  return { data: config.responseType === 'blob' && data instanceof Blob ? data : { code, message, data: structuredClone(data) },
    status: 200, statusText: 'OK', headers: {}, config, request: {} }
}
