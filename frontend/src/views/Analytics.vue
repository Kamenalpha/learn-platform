<template>
  <div class="user-page" data-page-surface>
    <header class="page-heading">
      <div><h2>学习画像</h2><p>回看学习投入，找到下一步值得练习的知识点。</p></div>
      <el-button :loading="loading" @click="load">刷新</el-button>
    </header>

    <el-row :gutter="16" v-loading="loading">
      <el-col :xs="12" :sm="8" :md="6" v-for="c in cards" :key="c.label">
        <div class="stat-card water-deck">
          <div class="stat-value">{{ c.value }}</div>
          <div class="stat-label">{{ c.label }}</div>
        </div>
      </el-col>
    </el-row>

    <section class="block water-deck">
      <div class="block-title">弱项知识点(按错题统计)</div>
      <el-table :data="overview?.weakPoints || []" size="small">
        <el-table-column prop="name" label="知识点" min-width="200" />
        <el-table-column label="错题次数" width="120">
          <template #default="{ row }">{{ row.cnt }}</template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!overview?.weakPoints?.length" description="暂无错题数据,先去出题模拟中练习" :image-size="60" />
    </section>

    <section class="block water-deck">
      <div class="block-title">AI 诊断</div>
      <el-alert type="info" :closable="false" show-icon style="margin-bottom: 8px"
                title="以下观察来自 AI 批改主观题时的评语,帮你定位薄弱点的具体成因。" />
      <el-table :data="diagnoses" size="small" v-loading="loadingDiagnoses">
        <el-table-column label="知识点" width="160">
          <template #default="{ row }">{{ row.kpName || '通用观察' }}</template>
        </el-table-column>
        <el-table-column label="AI 观察" min-width="320">
          <template #default="{ row }">{{ row.content }}</template>
        </el-table-column>
        <el-table-column label="时间" width="170">
          <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!loadingDiagnoses && !diagnoses.length" description="暂无 AI 诊断,完成一次含简答题的练习后生成"
                :image-size="60" />
    </section>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { api } from '../api'

const overview = ref(null)
const loading = ref(false)
const diagnoses = ref([])
const loadingDiagnoses = ref(false)

const cards = computed(() => {
  const o = overview.value || {}
  return [
    { label: '累计学习', value: fmtDur(o.totalSeconds) },
    { label: '今日学习', value: fmtDur(o.todaySeconds) },
    { label: '连续打卡', value: (o.checkinStreak || 0) + ' 天' },
    { label: '提问次数', value: o.chatCount || 0 },
    { label: '练习次数', value: o.examCount || 0 },
    { label: '错题本', value: o.mistakeCount || 0 },
    { label: '学习计划', value: o.planCount || 0 },
    { label: '资料数', value: o.resourceCount || 0 }
  ]
})

const fmtDur = (sec) => {
  if (!sec) return '0 分钟'
  const h = Math.floor(sec / 3600)
  const m = Math.floor((sec % 3600) / 60)
  return h > 0 ? `${h} 小时 ${m} 分` : `${m} 分钟`
}

const formatTime = (t) => (t ? String(t).replace('T', ' ').slice(0, 19) : '')

const load = async () => {
  loading.value = true
  try {
    overview.value = await api.analyticsOverview()
  } finally {
    loading.value = false
  }
  loadingDiagnoses.value = true
  try {
    diagnoses.value = await api.analyticsDiagnoses()
  } finally {
    loadingDiagnoses.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.stat-card {
  padding: 24px;
  margin-bottom: 16px;
  min-height: 128px;
}

.stat-value {
  font-size: clamp(21px, 2.1vw, 30px);
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  color: var(--accent-strong);
}

.stat-label {
  color: var(--ink-3);
  font-size: 13px;
  margin-top: 12px;
}

.block {
  padding: 26px;
  min-width: 0;
}

.block-title {
  font-weight: 600;
  font-size: 18px;
  margin-bottom: 20px;
}
@media (max-width: 560px) { .stat-card { padding: 18px 14px; min-height: 116px; } .block { padding: 20px; } }
</style>
