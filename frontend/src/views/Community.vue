<template>
  <div class="user-page" data-page-surface>
    <header class="page-heading">
      <div><h2>学习社区</h2><p>分享学习记录，和其他学习者一起讨论问题。</p></div>
      <el-button type="primary" :icon="Plus" @click="openCreate">发帖 / 提问</el-button>
    </header>
    <div class="community-filter">
      <el-tabs v-model="tab" @tab-change="load">
        <el-tab-pane label="全部" name="all" />
        <el-tab-pane label="帖子" name="post" />
        <el-tab-pane label="问答" name="q" />
      </el-tabs>
    </div>

    <section class="community-feed" v-loading="loading">
      <article v-for="row in feed" :key="row.post_id" class="feed-card water-deck ui-fx" role="button" tabindex="0"
               :aria-label="'阅读：' + row.title" @click="openDetail(row)"
               @keydown.enter.self="openDetail(row)" @keydown.space.self.prevent="openDetail(row)">
        <div class="feed-kind">
          <el-tag :type="row.type === 1 ? 'warning' : 'primary'" size="small">{{ row.type === 1 ? '问题' : '帖子' }}</el-tag>
          <el-tag v-if="row.audit_status === 0" size="small" type="warning">待审核</el-tag>
          <el-tag v-else-if="row.audit_status === 2" size="small" type="danger">未通过</el-tag>
        </div>
        <h3>{{ row.title }}</h3>
        <div class="feed-meta">
          <span>{{ row.author_name }}</span><span>{{ formatTime(row.create_time) }}</span>
          <span class="feed-counts">{{ row.like_count || 0 }} 赞 · {{ row.comment_count || 0 }} 评论 · {{ row.view_count || 0 }} 阅读</span>
        </div>
      </article>
    </section>
    <el-empty v-if="!loading && feed.length === 0" description="暂无内容,去发一帖吧" />

    <!-- 发帖 -->
    <el-dialog v-model="createVisible" title="发帖 / 提问" width="min(560px, 92vw)">
      <el-form label-width="70px">
        <el-form-item label="类型">
          <el-radio-group v-model="createForm.type">
            <el-radio :label="0">帖子/文章</el-radio>
            <el-radio :label="1">问题</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="标题"><el-input v-model="createForm.title" placeholder="一句话标题" /></el-form-item>
        <el-form-item label="内容">
          <el-input v-model="createForm.content" type="textarea" :rows="5" placeholder="写下你的内容/问题" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="creating" @click="doCreate">发布</el-button>
      </template>
    </el-dialog>

    <!-- 详情 -->
    <el-drawer v-model="detailVisible" size="min(760px, 92vw)" :title="detail?.post?.title || ''">
      <div v-if="detail" class="detail">
        <div class="post-content pre-wrap">{{ detail.post.content }}</div>
        <div class="post-meta">👍{{ detail.post.like_count }} 💬{{ detail.post.comment_count }} ·
          <el-button size="small" text type="primary" :disabled="detailBusy" @click="like">{{ liked ? '取消点赞' : '点赞' }}</el-button>
        </div>

        <div class="sec-title">回答({{ detail.answers.length }})</div>
        <div v-for="a in detail.answers" :key="a.answer_id" class="answer-item">
          <div class="answer-head">
            <span class="author">{{ a.author_name }}:</span>
            <el-tag v-if="a.is_accepted === 1" size="small" type="success">已采纳</el-tag>
            <el-button v-if="isPostOwner && detail.post.type === 1 && a.is_accepted !== 1" size="small" text type="primary"
                       :disabled="detailBusy" @click="accept(a)">采纳</el-button>
          </div>
          <div class="pre-wrap">{{ a.content }}</div>
        </div>
        <div v-if="detail.post.type === 1" class="composer">
          <el-input v-model="answerContent" :disabled="detailBusy" type="textarea" :rows="3" placeholder="写下你的回答" />
          <el-button type="primary" :disabled="detailBusy" @click="answer">提交回答</el-button>
        </div>

        <div class="sec-title">评论({{ detail.comments.length }})</div>
        <div v-for="c in detail.comments" :key="c.comment_id" class="comment-item">
          <span class="author">{{ c.author_name }}:</span>{{ c.content }}
        </div>
        <div class="composer">
          <el-input v-model="commentContent" :disabled="detailBusy" placeholder="评论…" />
          <el-button type="primary" plain :disabled="detailBusy" @click="comment">评论</el-button>
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { api } from '../api'
import { useUserStore } from '../store/user'

const userStore = useUserStore()
const tab = ref('all')
const feed = ref([])
const loading = ref(false)

const createVisible = ref(false)
const creating = ref(false)
const createForm = ref({ title: '', content: '', type: 0 })

const detailVisible = ref(false)
const detail = ref(null)
const liked = ref(false)
const answerContent = ref('')
const commentContent = ref('')
const detailBusy = ref(false)
let detailVersion = 0

const isPostOwner = computed(() => {
  const u = userStore.userInfo
  return detail.value && u && detail.value.post.user_id === u.userId
})

const load = async () => {
  loading.value = true
  const params = {}
  if (tab.value === 'post') params.type = 0
  if (tab.value === 'q') params.type = 1
  try {
    feed.value = await api.communityFeed(params)
  } finally {
    loading.value = false
  }
}

const openCreate = () => {
  if (creating.value) return
  createForm.value = { title: '', content: '', type: 0 }
  createVisible.value = true
}

const doCreate = async () => {
  if (creating.value) return
  if (!createForm.value.title.trim()) {
    ElMessage.warning('请填写标题')
    return
  }
  creating.value = true
  try {
    await api.createPost({ ...createForm.value })
    ElMessage.success('已提交,待管理员审核后对他人可见(你可以在列表中看到自己的帖子)')
    createVisible.value = false
    await load()
  } finally { creating.value = false }
}

const openDetail = async (row) => {
  const version = ++detailVersion
  detail.value = null
  liked.value = false
  answerContent.value = ''
  commentContent.value = ''
  detailVisible.value = true
  const post = await api.postDetail(row.post_id)
  if (version === detailVersion) detail.value = post
}

// ponytail: 详情面板一次只提交一个操作；需并行提交时改成按帖子/操作记录锁。
const writeDetail = async (action, clear) => {
  if (!detail.value || detailBusy.value) return
  const version = detailVersion
  const postId = detail.value.post.post_id
  detailBusy.value = true
  try {
    const value = await action(postId)
    const updated = await api.postDetail(postId)
    if (version === detailVersion) {
      detail.value = updated
      clear?.(value)
    }
    await load()
  } finally { detailBusy.value = false }
}

const like = async () => {
  await writeDetail(api.toggleLike, (value) => { liked.value = value })
}

const accept = async (a) => {
  await writeDetail(() => api.acceptAnswer(a.answer_id))
}

const answer = async () => {
  if (!answerContent.value.trim()) return
  const content = answerContent.value.trim()
  await writeDetail((id) => api.addAnswer(id, { content }), () => { answerContent.value = '' })
}

const comment = async () => {
  if (!commentContent.value.trim()) return
  const content = commentContent.value.trim()
  await writeDetail((id) => api.addComment(id, { content }), () => { commentContent.value = '' })
}

const formatTime = (t) => (t ? String(t).replace('T', ' ').slice(0, 16) : '')

onMounted(load)
</script>

<style scoped>
.community-filter { min-width: 0; }
.community-filter :deep(.el-tabs__header) { margin: 0; }
.community-filter :deep(.el-tabs__item) { color: var(--on-water-2); }
.community-filter :deep(.el-tabs__item.is-active) { color: var(--on-water); }
.community-filter :deep(.el-tabs__nav-wrap::after) { background: var(--water-line); }
.community-feed { display: grid; gap: 18px; min-height: 80px; }
.feed-card { cursor: pointer; padding: 26px 30px; }
.feed-card:hover { border-color: var(--accent-line); transform: translateY(-3px); }
.feed-kind { display: flex; gap: 8px; flex-wrap: wrap; }
.feed-card h3 { margin: 18px 0 20px; font-size: 20px; line-height: 1.6; overflow-wrap: anywhere; }
.feed-meta { display: flex; flex-wrap: wrap; gap: 10px 20px; color: var(--ink-3); font-size: 13px; }
.feed-counts { margin-left: auto; font-variant-numeric: tabular-nums; }
.detail { line-height: 1.85; overflow-wrap: anywhere; }

.detail .sec-title {
  font-weight: 600;
  margin: 28px 0 14px;
  font-size: 17px;
}

.post-content {
  background: var(--surface-2);
  padding: 20px;
  border-radius: 14px;
}

.post-meta {
  color: var(--mist);
  font-size: 13px;
  margin-top: 10px;
}

.answer-item,
.comment-item {
  border-bottom: 1px solid var(--line);
  padding: 10px 0;
  font-size: 14px;
}

.answer-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 4px;
}

.author {
  color: var(--accent-strong);
  font-weight: 600;
}

.composer {
  display: flex;
  gap: 8px;
  align-items: flex-start;
  margin: 10px 0;
}
.composer .el-input, .composer .el-textarea { flex: 1; min-width: 0; }
@media (max-width: 560px) {
  .feed-card { padding: 22px; }
  .feed-counts { margin-left: 0; flex-basis: 100%; }
  .composer { flex-wrap: wrap; }
  .composer .el-textarea { flex-basis: 100%; }
}
</style>
