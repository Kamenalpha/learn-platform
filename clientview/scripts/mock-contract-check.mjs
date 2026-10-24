// Run: node --experimental-vm-modules scripts/mock-contract-check.mjs
// Execute the actual dev adapter; only replace its request dependency and network delay.
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import vm from 'node:vm'

const request = { defaults: {} }
const api = {}
const context = vm.createContext({ console: { info() {} }, Blob, structuredClone, setTimeout: (fn) => fn() })
const module = new vm.SourceTextModule(await readFile(new URL('../src/mock-dev.js', import.meta.url), 'utf8'), { context })
await module.link((name) => {
  if (name === './api') return new vm.SyntheticModule(['api'], function () { this.setExport('api', api) }, { context })
  assert.equal(name, './utils/request')
  return new vm.SyntheticModule(['default'], function () { this.setExport('default', request) }, { context })
})
await module.evaluate()
assert.equal((await api.askStream()).fallbackAllowed, true)
const raw = (url, method = 'get', data, params = {}) => request.defaults.adapter({ url, method, params,
  data: data === undefined ? undefined : JSON.stringify(data), headers: {} })
async function call(url, method, data, params) {
  const response = await raw(url, method, data, params)
  assert.equal(response.data.code, 0, response.data.message)
  return response.data.data
}

const subjects = await call('/subjects')
const courses = await call('/courses')
assert(courses.some((c) => c.subject_id === subjects[0].subjectId), 'first subject must show course cards')
for (const c of courses) {
  const docs = await call('/docs', 'get', undefined, { courseId: c.course_id })
  assert.equal(docs.length, c.doc_count)
  for (const doc of docs) {
    assert(doc.resourceId && doc.title && !('docId' in doc) && !('docTitle' in doc))
    const detail = await call('/docs/' + doc.resourceId)
    assert.equal(detail.resource.resourceId, doc.resourceId)
    assert.equal(detail.chunks.length, doc.chunkCount)
    assert(detail.chunks.every((chunk) => chunk.resourceId === doc.resourceId))
  }
}
const file = await request.defaults.adapter({ url: '/docs/2/file', method: 'get', responseType: 'blob' })
assert(file.data instanceof Blob)
assert((await file.data.text()).includes('演示资料文本摘录'))
console.log('PASS courses and resource preview contracts')

const publicCourses = await call('/public/courses')
assert(publicCourses.some(c => c.courseId === 1))
const publicDocs = await call('/public/courses/1/docs')
assert(publicDocs.every(d => d.courseId === 1))
assert((await call('/public/docs/2/preview')).content.includes('直方图'))
const scopedReply = await call('/chat/ask', 'post', { question: '课程知识点', courseId: 2 })
assert(scopedReply.references.length > 0)
assert(scopedReply.references.every(r => r.docId === 4))
assert(scopedReply.references.every(r => r.snippet && r.chunkId))
const demoStudent = await call('/auth/login', 'post', { username: 'student', password: 'demo' })
assert(courses.some(c => c.owner_id === demoStudent.userId))
assert(courses.some(c => c.owner_id !== demoStudent.userId && c.visibility === 1))
await call('/auth/login', 'post', { username: 'admin', password: 'demo' })
console.log('PASS public reading, course-scoped answers and student course ownership')

const plan = (await call('/plans'))[0]
let detail = await call('/plans/' + plan.planId)
assert.equal(detail.plan.planId, plan.planId)
assert(Array.isArray(detail.tasks))
const task = detail.tasks[0]
const updated = await call('/plans/tasks/' + task.taskId + '/toggle', 'post')
assert.equal(updated.done, task.done === 1 ? 0 : 1)
assert.equal((await call('/plans/' + plan.planId)).tasks[0].done, updated.done)
const added = await call('/plans/' + plan.planId + '/tasks', 'post', { title: '演示新增任务' })
assert.equal(added.done, 0)
await call('/plans/tasks/' + added.taskId, 'delete')
assert(!(await call('/plans/' + plan.planId)).tasks.some((t) => t.taskId === added.taskId))
const project = (await call('/projects'))[0]
const projectDetail = await call('/projects/' + project.projectId)
assert(projectDetail.techSolution && projectDetail.docContent)
assert(Array.isArray(JSON.parse(projectDetail.taskList)))
assert(Array.isArray(JSON.parse(projectDetail.stagePlan)))
console.log('PASS Plan and Project Drawer contracts')

const generated = await call('/exam/generate', 'post', { courseId: 1, resourceId: 2, count: 5, difficulty: 3, sourceType: 0 })
assert(generated.paperId && generated.title)
assert.equal(generated.questions.length, 5)
assert.equal(new Set(generated.questions.map((q) => q.questionId)).size, 5)
assert(generated.questions.every((q) => !('answer' in q) && !('analysis' in q)))
const paper = await call('/exam/paper/' + generated.paperId)
assert.equal(paper.paper.paperId, generated.paperId)
assert(paper.questions.every((q) => !('answer' in q)))
const started = await call('/exam/paper/' + generated.paperId + '/start', 'post')
assert(started.examId && started.startTime && new Date(started.deadline).getTime() > Date.now())
assert.equal(started.durationMin, 30)
assert(started.questions.every((q) => !('answer' in q)))
const active = await call('/exam/exams/' + started.examId)
assert.equal(active.status, 'in_progress')
assert(!('items' in active), 'ongoing exam must not expose answers')
const answers = started.questions.map((q, i) => ({ questionId: q.questionId, userAnswer: ['B', 'A,B,C', '错', '累积分布函数', 'CDF 映射'][i] }))
const submitted = await call('/exam/submit', 'post', { examId: started.examId, answers })
assert.equal(submitted.status, 'submitted')
assert.equal(submitted.total, 50)
assert.equal(submitted.score, 30)
assert.equal(submitted.items.length, 5)
assert(submitted.items.every((i) => 'userAnswer' in i && 'correctAnswer' in i && 'analysis' in i))
assert(submitted.items.filter((i) => i.qtype > 2).every((i) => i.aiFailed && i.aiComment.includes('演示模式')))
assert(submitted.items.filter((i) => i.aiFailed).every((i) => i.aiScore === null && i.correct === null))
const saved = await call('/exam/exams/' + started.examId)
assert.deepEqual(saved, submitted)
assert.deepEqual(await call('/exam/exams/' + started.examId + '/retry', 'post'), saved)
assert.equal((await call('/exam/exams'))[0].status, 1)
assert.notEqual((await raw('/exam/submit', 'post', { examId: started.examId, answers })).data.code, 0)
assert.notEqual((await raw('/exam/generate', 'post', { courseId: 2, resourceId: 2, count: 5 })).data.code, 0)
console.log('PASS Exam generate/start/submit and state release')

const initialMistakes = await call('/exam/mistakes')
const mistake = initialMistakes[0]
const variants = await call('/exam/mistakes/' + mistake.mistakeId + '/variants', 'post')
assert.equal(variants.questions.length, 3)
const variantStart = await call('/exam/paper/' + variants.paperId + '/start', 'post')
assert.equal(variantStart.deadline, null)
await call('/exam/mistakes/' + mistake.mistakeId + '/master', 'post')
assert(!(await call('/exam/mistakes')).some((m) => m.mistakeId === mistake.mistakeId))
console.log('PASS mistake demo controls')

const questionFeed = await call('/community/posts', 'get', undefined, { type: 1 })
assert(questionFeed.length && questionFeed.every((post) => post.type === 1))
const post = questionFeed[0]
const before = (await call('/community/posts/' + post.post_id)).post.like_count
assert.equal(await call('/community/posts/' + post.post_id + '/like', 'post'), true)
post.like_count++ // Mimic the Vue component: this must not mutate mock server state.
assert.equal((await call('/community/posts/' + post.post_id)).post.like_count, before + 1)
assert.equal(await call('/community/posts/' + post.post_id + '/like', 'post'), false)
assert.equal((await call('/community/posts/' + post.post_id)).post.like_count, before)
const reply = await call('/community/posts/' + post.post_id + '/comments', 'post', { content: '演示评论' })
assert((await call('/community/posts/' + post.post_id)).comments.some((c) => c.comment_id === reply.commentId))
const created = await call('/community/posts', 'post', { type: 1, title: '演示问题', content: '问题内容' })
const addedAnswer = await call('/community/posts/' + created.postId + '/answers', 'post', { content: '演示回答' })
await call('/community/answers/' + addedAnswer.answerId + '/accept', 'post')
assert.equal((await call('/community/posts/' + created.postId)).answers[0].is_accepted, 1)
console.log('PASS Community filters and interaction state')

const favorite = (await call('/chat/favorites'))[0]
assert.equal(await call('/chat/' + favorite.recordId + '/favorite', 'post'), false)
favorite.isFavorite = 0
assert(!(await call('/chat/favorites')).some((r) => r.recordId === favorite.recordId))
assert.equal(await call('/chat/' + favorite.recordId + '/favorite', 'post'), true)
assert((await call('/chat/favorites')).some((r) => r.recordId === favorite.recordId))
assert.notEqual((await raw('/chat/999999/favorite', 'post')).data.code, 0)
const history = await call('/chat/history', 'get', undefined, { sessionId: 's-001' })
assert(history.length && history.every((r) => r.sessionId === 's-001'))
assert(JSON.parse(history[0].reference)[0].docTitle, 'citation schema must remain docTitle')
console.log('PASS History favorites persist and preserve citation schema')

const usage = await call('/admin/stats/ai-usage')
assert.match(usage.month, /^\d{6}$/)
for (const key of ['byAction', 'topUsers', 'recent']) assert(Array.isArray(usage[key]), 'AI usage requires array ' + key)
assert.equal(usage.recent.length, 0, 'demo without real model calls must not fabricate usage')
console.log('PASS Admin AI usage empty-month contract')
