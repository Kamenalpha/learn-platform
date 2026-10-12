<template>
  <div class="user-page" data-page-surface>
    <header class="page-heading"><div><h2>知识图谱</h2><p>看见课程知识点之间的联系，梳理自己的知识结构。</p></div></header>
    <el-form :inline="true" class="graph-controls water-deck">
      <el-form-item label="课程">
        <el-select v-model="courseId" placeholder="选择课程" style="width: 220px">
          <el-option v-for="c in courses" :key="c.course_id" :label="c.course_name" :value="c.course_id" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" :loading="loading" @click="renderGraph(false)">生成知识图谱</el-button>
        <el-button :loading="refreshing" @click="renderGraph(true)">强制重建</el-button>
      </el-form-item>
    </el-form>
    <section class="graph-workspace water-deck">
    <el-alert
      style="margin-bottom: 10px"
      title="图谱由 AI 从课程知识块中抽取知识点关键词构建:节点越大表示出现频次越高,连线表示两个知识点常在同一上下文中共现"
      type="info"
      :closable="false"
    />
    <div ref="chartRef" class="graph-box" v-loading="loading" />
    <el-empty v-if="!hasData && !loading" description="选择课程后生成知识图谱" :image-size="80" />
    </section>
  </div>
</template>

<script setup>
import { onMounted, onBeforeUnmount, ref } from 'vue'
import { ElMessage } from 'element-plus'
import * as echarts from 'echarts/core'
import { GraphChart } from 'echarts/charts'
import { TooltipComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import { api } from '../api'
import { motionEnabled } from '../utils/motionFx'

echarts.use([GraphChart, TooltipComponent, CanvasRenderer])

const courses = ref([])
const courseId = ref(null)
const loading = ref(false)
const refreshing = ref(false)
const hasData = ref(false)
const chartRef = ref(null)
let chart = null
let disposed = false

const renderGraph = async (refresh = false) => {
  if (loading.value) return
  if (!courseId.value) {
    ElMessage.warning('请选择课程')
    return
  }
  loading.value = true
  refreshing.value = refresh
  const id = courseId.value
  try {
    const data = await api.graph(id, refresh)
    if (disposed || id !== courseId.value) return
    if (!data.nodes?.length) {
      ElMessage.warning('未抽取到知识点')
      return
    }
    hasData.value = true
    const colors = getComputedStyle(chartRef.value)
    const option = {
      animation: motionEnabled(),
      tooltip: {},
      // Canvas 不继承 CSS 变量，读取工作面色值保证图谱与页面保持同一对比关系。
      series: [
        {
          type: 'graph',
          layout: 'force',
          roam: true,
          label: { show: true, fontSize: 12, color: colors.getPropertyValue('--ink').trim() },
          edgeSymbol: ['none', 'none'],
          edgeLabel: { show: false },
          force: { repulsion: 260, edgeLength: 90, layoutAnimation: motionEnabled() },
          lineStyle: { color: colors.getPropertyValue('--accent-line').trim(), width: 1, curveness: 0.1 },
          itemStyle: { color: colors.getPropertyValue('--accent').trim(), borderColor: colors.getPropertyValue('--surface').trim(), borderWidth: 1 },
          emphasis: { focus: 'adjacency', itemStyle: { color: colors.getPropertyValue('--accent-strong').trim() } },
          data: data.nodes.map((n) => ({
            name: n.name,
            // 节点大小随频次变化
            symbolSize: Math.min(18 + n.value * 4, 52),
            value: n.value
          })),
          links: data.edges.map((e) => ({
            source: e.source,
            target: e.target,
            lineStyle: { width: Math.min(e.weight, 5) }
          }))
        }
      ]
    }
    if (!chart) {
      chart = echarts.init(chartRef.value)
    }
    chart.setOption(option, true)
  } finally {
    loading.value = false
    refreshing.value = false
  }
}

const onResize = () => chart && chart.resize()

onMounted(async () => {
  courses.value = await api.listCourses()
  window.addEventListener('resize', onResize)
})

onBeforeUnmount(() => {
  disposed = true
  window.removeEventListener('resize', onResize)
  if (chart) chart.dispose()
})
</script>

<style scoped>
.graph-controls { padding: 24px 26px 6px; }
.graph-workspace { padding: 26px; min-width: 0; }
.graph-box {
  height: min(62dvh, 680px);
  min-height: 360px;
  background: var(--well);
  border: 1px solid var(--well-line);
  border-radius: 16px;
}
@media (max-width: 560px) {
  .graph-controls { padding: 20px 20px 4px; }
  .graph-workspace { padding: 18px; }
  .graph-controls :deep(.el-form-item) { display: block; margin-right: 0; }
  .graph-controls :deep(.el-form-item__content) { gap: 10px; }
  .graph-controls :deep(.el-select) { width: 100% !important; }
  .graph-controls :deep(.el-button + .el-button) { margin-left: 0; }
  .graph-box { min-height: 320px; }
}
</style>
