<template>
  <div class="page-card">
    <div class="rc-header">
      <div>
        <h3 class="rc-title">复习中心</h3>
        <p class="rc-tip">
          按间隔重复排期复习错题:先自己回忆,再揭晓答案并如实自评。
          答对逐级拉长间隔,答错 10 分钟后重排;连续答错的题可去「错题本」用变式训练强化。
        </p>
      </div>
      <el-tag v-if="!loading" type="warning" effect="dark">今日到期 {{ dueCount }} 题</el-tag>
    </div>

    <el-alert v-if="dueCount > items.length" type="info" :closable="false" show-icon
              :title="`本次先复习最近到期的 ${items.length} 题,完成后可再次进入继续。`"
              style="margin-bottom:12px" />

    <el-empty v-if="!loading && items.length === 0" description="暂无到期错题,继续保持" />

    <div v-for="(card, i) in items" :key="card.mistakeId" class="rc-item">
      <div class="rc-item-head">
        <span class="rc-item-title">第 {{ i + 1 }} 题 · {{ typeName(card.qtype) }}</span>
        <el-tag size="small" :type="statusTag(card.status)">{{ statusText(card.status) }}</el-tag>
      </div>

      <div class="rc-stem">{{ card.stem }}</div>
      <div v-if="card.options?.length" class="rc-options">
        <div v-for="(op, j) in card.options" :key="j">{{ op }}</div>
      </div>
      <div class="rc-meta">累计答错 {{ card.wrongCount }} 次 · 间隔档位 {{ card.stage }}</div>

      <!-- 先回忆:揭晓前不下发答案 -->
      <template v-if="revealed[card.mistakeId]">
        <div class="rc-answer">
          <div class="rc-line">
            <span class="rc-label">参考答案:</span>
            <span>{{ revealed[card.mistakeId].answer || '—' }}</span>
          </div>
          <div v-if="revealed[card.mistakeId].analysis" class="rc-line">
            <span class="rc-label">解析:</span>
            <span>{{ revealed[card.mistakeId].analysis }}</span>
          </div>
        </div>
        <div class="rc-actions">
          <el-button type="success" :disabled="busyId !== null" @click="feedback(card, true)">想起来了</el-button>
          <el-button type="warning" :disabled="busyId !== null" @click="feedback(card, false)">没想起来</el-button>
        </div>
      </template>
      <div v-else class="rc-actions">
        <el-button type="primary" plain :loading="revealingId === card.mistakeId" @click="reveal(card)">
          揭晓答案
        </el-button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api'

const items = ref([])
const dueCount = ref(0)
const loading = ref(false)
// mistakeId -> 揭晓内容;揭晓前 answer/analysis 不在客户端
const revealed = ref({})
const revealingId = ref(null)
// 自评请求进行中:两个按钮同时禁用,防重复提交(后端另有条件原子更新兜底)
const busyId = ref(null)

const typeName = (t) => ({ 0: '单选', 1: '多选', 2: '判断', 3: '填空', 4: '简答' }[t] || '题')
const statusText = (s) => ({
  due: '待复习', retrying: '巩固中', scheduled: '已排期', graduated: '已掌握'
}[s] || '待复习')
const statusTag = (s) => ({ due: 'warning', retrying: 'danger', scheduled: 'success', graduated: 'info' }[s] || 'warning')
const formatTime = (t) => (t ? String(t).replace('T', ' ').slice(0, 16) : '')

const load = async () => {
  loading.value = true
  try {
    const data = await api.reviewDue()
    items.value = data?.items || []
    dueCount.value = data?.dueCount || 0
    revealed.value = {}
  } finally {
    loading.value = false
  }
}

const reveal = async (card) => {
  if (revealingId.value) return
  revealingId.value = card.mistakeId
  try {
    revealed.value = { ...revealed.value, [card.mistakeId]: await api.reviewReveal(card.mistakeId) }
  } finally {
    revealingId.value = null
  }
}

const feedback = async (card, correct) => {
  if (busyId.value !== null) return
  busyId.value = card.mistakeId
  try {
    const result = await api.reviewFeedback(card.mistakeId, correct)
    if (result?.mastered) {
      ElMessage.success('这道题已掌握,移出复习队列')
    } else if (result?.nextReviewTime) {
      ElMessage.success((correct ? '已记录,下次复习:' : '已重排,10 分钟后再来:') + formatTime(result.nextReviewTime))
    } else {
      ElMessage.success('已记录')
    }
    await load()
  } finally {
    busyId.value = null
  }
}

onMounted(load)
</script>

<style scoped>
.rc-header {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
}

/* 窄屏下右侧的"今日到期"标签会和说明文字抢空间,把说明挤到一百来像素、折成九行。
   flex: 1 1 260px 让文字块优先占宽,min-width: 0 才允许它正常参与收缩。 */
.rc-header > div {
  flex: 1 1 260px;
  min-width: 0;
}

.rc-title {
  margin: 0 0 6px;
  font-size: 17px;
}

.rc-tip {
  margin: 0;
  color: var(--mist);
  font-size: 13px;
  line-height: 1.7;
  max-width: 720px;
}

/* 待复习条目:面板内的次级容器(有底色) */
.rc-item {
  background: var(--well);
  border: 1px solid var(--well-line);
  border-radius: 8px;
  padding: 14px;
  margin-bottom: 12px;
}

.rc-item-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}

.rc-item-title {
  font-size: 14px;
  font-weight: 600;
}

.rc-stem {
  font-size: 14px;
  line-height: 1.7;
  margin-bottom: 6px;
}

.rc-options {
  color: var(--mist);
  font-size: 13px;
  line-height: 1.8;
  margin-bottom: 6px;
}

.rc-meta {
  color: var(--mist);
  font-size: 12px;
  margin-bottom: 10px;
}

.rc-answer {
  border-top: 1px dashed var(--line);
  padding-top: 10px;
  margin-bottom: 10px;
}

.rc-line {
  font-size: 13px;
  line-height: 1.7;
  margin-top: 4px;
}

.rc-label {
  color: var(--mist);
  margin-right: 4px;
}

.rc-actions {
  display: flex;
  gap: 8px;
}
</style>
