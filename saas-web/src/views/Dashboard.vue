<template>
  <div>
    <el-row :gutter="16">
      <el-col :span="6">
        <el-card class="stat-card">
          <div class="label">工单总数</div>
          <div class="value">{{ stats.total ?? '-' }}</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card class="stat-card">
          <div class="label">待处理</div>
          <div class="value warn">{{ stats.pending ?? '-' }}</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card class="stat-card">
          <div class="label">SLA 超时</div>
          <div class="value" :class="{ danger: (stats.breached || 0) > 0 }">{{ stats.breached ?? '-' }}</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card class="stat-card">
          <div class="label">待我审批</div>
          <div class="value">{{ myTasks.length }}</div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16" style="margin-top: 16px">
      <el-col :span="16">
        <el-card>
          <template #header>近 14 天工单趋势</template>
          <div ref="trendRef" style="height: 280px"></div>
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card>
          <template #header>工单状态分布</template>
          <div ref="pieRef" style="height: 280px"></div>
        </el-card>
      </el-col>
    </el-row>

    <el-card style="margin-top: 16px">
      <template #header>待我审批的任务</template>
      <el-table :data="myTasks" size="small">
        <el-table-column prop="nodeName" label="审批节点" width="160" />
        <el-table-column prop="approverName" label="审批人" width="120" />
        <el-table-column label="操作">
          <template #default="{ row }">
            <el-button size="small" type="primary" @click="$router.push('/workflow')">去处理</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import * as echarts from 'echarts'
import { ticketApi, workflowApi } from '../api'

const stats = ref<any>({})
const myTasks = ref<any[]>([])
const trendRef = ref<HTMLElement>()
const pieRef = ref<HTMLElement>()

onMounted(async () => {
  const [statsR, trendR, tasksR] = await Promise.all([
    ticketApi.stats(), ticketApi.trend(14), workflowApi.myTasks()
  ])
  stats.value = statsR.data || {}
  myTasks.value = tasksR.data || []

  const trend = trendR.data || []
  const trendChart = echarts.init(trendRef.value!)
  trendChart.setOption({
    tooltip: { trigger: 'axis' },
    grid: { left: 40, right: 20, top: 20, bottom: 30 },
    xAxis: { type: 'category', data: trend.map((d: any) => d.date.slice(5)) },
    yAxis: { type: 'value', minInterval: 1 },
    series: [{
      type: 'line', smooth: true, data: trend.map((d: any) => d.total),
      areaStyle: { opacity: 0.15 }, itemStyle: { color: '#409EFF' }
    }]
  })

  const byStatus = stats.value.byStatus || {}
  const statusNames: Record<string, string> = {
    PENDING: '待接单', APPROVING: '审批中', PROCESSING: '处理中', RESOLVED: '已解决', CLOSED: '已关闭'
  }
  const pieChart = echarts.init(pieRef.value!)
  pieChart.setOption({
    tooltip: { trigger: 'item' },
    legend: { bottom: 0 },
    color: ['#e6a23c', '#f56c6c', '#409EFF', '#67c23a', '#909399'],
    series: [{
      type: 'pie', radius: ['38%', '62%'],
      data: Object.entries(byStatus).map(([k, v]) => ({ name: statusNames[k] || k, value: v }))
    }]
  })
})
</script>
