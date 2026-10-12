<template>
  <div class="user-page" data-page-surface>
    <header class="page-heading"><div><h2>学习历史</h2><p>回看问答和收藏，让每一次探索都能接着继续。</p></div></header>
    <div class="history-filter">
    <el-tabs v-model="tab" @tab-change="load">
      <el-tab-pane label="学习历史" name="history" />
      <el-tab-pane label="我的收藏" name="favorites" />
    </el-tabs>
    </div>

    <section class="record-list" v-loading="loading">
      <article v-for="row in records" :key="row.recordId" class="record-card water-deck ui-fx" role="button" tabindex="0"
               :aria-label="'查看问答：' + row.question" @click="view(row)"
               @keydown.enter.self="view(row)" @keydown.space.self.prevent="view(row)">
        <div class="record-time">{{ formatTime(row.createTime) }}</div>
        <h3>{{ row.question }}</h3>
        <p>{{ (row.answer || '').slice(0, 160) }}{{ (row.answer || '').length > 160 ? '…' : '' }}</p>
        <div class="record-actions">
          <el-button size="small" @click.stop="view(row)">查看问答</el-button>
          <el-button size="small" :type="row.isFavorite ? 'warning' : 'default'" @click.stop="toggleFav(row)">
            {{ row.isFavorite ? '已收藏' : '收藏' }}
          </el-button>
        </div>
      </article>
      <el-empty v-if="!loading && !records.length" :description="tab === 'favorites' ? '还没有收藏的问答' : '还没有学习记录，开始一次问答吧'" />
    </section>

    <el-dialog v-model="viewVisible" :title="current?.question" width="min(720px, 92vw)" top="6vh">
      <template v-if="current">
        <div class="history-answer pre-wrap">{{ current.answer }}</div>
        <el-divider content-position="left">引用来源</el-divider>
        <div v-for="(r, i) in parseRef(current.reference)" :key="i" class="source-card">
          [{{ i + 1 }}] {{ r.docTitle }}{{ r.page ? ' · 第' + r.page + '页' : '' }}
          <div class="pre-wrap" style="color: var(--mist); margin-top: 4px">{{ r.snippet }}</div>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api'

const tab = ref('history')
const records = ref([])
const loading = ref(false)
const viewVisible = ref(false)
const current = ref(null)

const load = async () => {
  loading.value = true
  try {
    records.value = tab.value === 'history' ? await api.records() : await api.favorites()
  } catch (e) {
    records.value = []
  } finally {
    loading.value = false
  }
}

const view = (row) => {
  current.value = row
  viewVisible.value = true
}

const toggleFav = async (row) => {
  const favorited = await api.toggleFavorite(row.recordId)
  row.isFavorite = favorited ? 1 : 0
  ElMessage.success(favorited ? '已收藏' : '已取消收藏')
  if (tab.value === 'favorites') load()
}

const parseRef = (json) => {
  try {
    return JSON.parse(json || '[]')
  } catch (e) {
    return []
  }
}

const formatTime = (t) => (t ? String(t).replace('T', ' ').slice(0, 19) : '')

onMounted(load)
</script>

<style scoped>
.history-filter :deep(.el-tabs__header) { margin: 0; }
.history-filter :deep(.el-tabs__item) { color: var(--on-water-2); }
.history-filter :deep(.el-tabs__item.is-active) { color: var(--on-water); }
.history-filter :deep(.el-tabs__nav-wrap::after) { background: var(--water-line); }
.record-list { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 20px; min-height: 80px; }
.record-card { padding: 26px; cursor: pointer; display: flex; flex-direction: column; }
.record-card:hover { border-color: var(--accent-line); transform: translateY(-3px); }
.record-time { color: var(--ink-3); font-size: 12px; font-variant-numeric: tabular-nums; }
.record-card h3 { margin: 16px 0 12px; font-size: 18px; line-height: 1.6; overflow-wrap: anywhere; }
.record-card p { margin: 0 0 24px; color: var(--ink-2); font-size: 14px; line-height: 1.85; overflow-wrap: anywhere; }
.record-actions { margin-top: auto; display: flex; flex-wrap: wrap; gap: 8px; }
.record-actions .el-button + .el-button { margin-left: 0; }
.record-list > .el-empty { grid-column: 1 / -1; }
.history-answer { margin-bottom: 24px; line-height: 1.9; overflow-wrap: anywhere; }
@media (max-width: 800px) { .record-list { grid-template-columns: minmax(0, 1fr); } }
@media (max-width: 560px) { .record-card { padding: 22px; } }
</style>
