<template>
  <div class="app-container agent-monitor" v-loading="loading">
    <div class="monitor-header">
      <div>
        <h2>智能体运行监控</h2>
        <p>展示当前 Agent 进程启动后的累计运行指标</p>
      </div>
      <el-button icon="el-icon-refresh" size="small" @click="loadMetrics">刷新</el-button>
    </div>

    <el-row :gutter="18">
      <el-col v-for="card in cards" :key="card.key" :xs="24" :sm="12" :lg="8">
        <el-card class="metric-card" shadow="hover">
          <div class="metric-icon" :class="card.color"><i :class="card.icon" /></div>
          <div class="metric-content">
            <div class="metric-label">{{ card.label }}</div>
            <div class="metric-value">{{ card.value }}<small>{{ card.unit }}</small></div>
            <div class="metric-note">{{ card.note }}</div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-card class="runtime-card" shadow="never">
      <div slot="header"><span><i class="el-icon-info" /> 统计说明</span></div>
      <el-descriptions :column="2" border>
        <el-descriptions-item label="统计开始">{{ formatTime(metrics.startedAt) }}</el-descriptions-item>
        <el-descriptions-item label="最后刷新">{{ formatTime(metrics.updatedAt) }}</el-descriptions-item>
        <el-descriptions-item label="成功请求">{{ metrics.successCount || 0 }}</el-descriptions-item>
        <el-descriptions-item label="失败请求">{{ metrics.failureCount || 0 }}</el-descriptions-item>
      </el-descriptions>
      <p class="scope-note">请求指标覆盖同步对话、流式对话和巡检操作；指标保存在 Agent 进程内存中，服务重启后清零。</p>
    </el-card>
  </div>
</template>

<script>
import { getAgentMetrics } from '@/api/monitor/agent'

export default {
  name: 'AgentMonitor',
  data() {
    return { loading: false, timer: null, metrics: {} }
  },
  computed: {
    cards() {
      return [
        { key: 'requests', label: '请求数', value: this.metrics.requestCount || 0, unit: '次', note: '同步、流式与巡检请求', icon: 'el-icon-chat-line-square', color: 'blue' },
        { key: 'rate', label: '成功率', value: this.formatNumber(this.metrics.successRate), unit: '%', note: '成功请求 / 已结束请求', icon: 'el-icon-circle-check', color: 'green' },
        { key: 'duration', label: '平均耗时', value: this.metrics.averageDurationMs || 0, unit: 'ms', note: '已结束请求平均处理时间', icon: 'el-icon-timer', color: 'orange' },
        { key: 'tools', label: '工具调用次数', value: this.metrics.toolCallCount || 0, unit: '次', note: '本地工具与 MCP 工具', icon: 'el-icon-set-up', color: 'purple' },
        { key: 'fallback', label: 'ES 回退次数', value: this.metrics.esFallbackCount || 0, unit: '次', note: 'ES 无可用结果转词法召回', icon: 'el-icon-refresh-left', color: 'red' },
        { key: 'review', label: '审核拦截次数', value: this.metrics.reviewInterceptionCount || 0, unit: '次', note: 'NEEDS_CONFIRMATION 或 REJECT', icon: 'el-icon-warning-outline', color: 'yellow' }
      ]
    }
  },
  created() {
    this.loadMetrics()
    this.timer = setInterval(this.loadMetrics, 10000)
  },
  beforeDestroy() { if (this.timer) clearInterval(this.timer) },
  methods: {
    loadMetrics() {
      this.loading = true
      getAgentMetrics().then(data => { this.metrics = data || {} })
        .catch(error => this.$modal.msgError(error.message || '无法读取智能体运行指标'))
        .finally(() => { this.loading = false })
    },
    formatNumber(value) { return Number(value || 0).toFixed(2) },
    formatTime(value) { return value ? this.parseTime(value, '{y}-{m}-{d} {h}:{i}:{s}') : '--' }
  }
}
</script>

<style scoped>
.agent-monitor { background: #f4f7f6; min-height: calc(100vh - 84px); }
.monitor-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 18px; }
.monitor-header h2 { margin: 0 0 6px; color: #253832; }
.monitor-header p { margin: 0; color: #7b8b86; }
.metric-card { margin-bottom: 18px; border: 0; }
.metric-card ::v-deep .el-card__body { display: flex; align-items: center; min-height: 122px; }
.metric-icon { width: 56px; height: 56px; margin-right: 16px; border-radius: 14px; display: flex; align-items: center; justify-content: center; font-size: 25px; }
.metric-icon.blue { color: #2878d0; background: #eaf3fc; }
.metric-icon.green { color: #278361; background: #e7f5ef; }
.metric-icon.orange { color: #d47b19; background: #fff2df; }
.metric-icon.purple { color: #7458b7; background: #f0ebfb; }
.metric-icon.red { color: #c94f51; background: #fbe9e9; }
.metric-icon.yellow { color: #b28a22; background: #fff7da; }
.metric-content { min-width: 0; }
.metric-label { color: #70807b; font-size: 14px; }
.metric-value { margin: 7px 0 5px; color: #20332d; font-size: 30px; font-weight: 600; line-height: 1; }
.metric-value small { margin-left: 5px; color: #87948f; font-size: 13px; font-weight: 400; }
.metric-note { color: #9aa6a2; font-size: 12px; }
.runtime-card { margin-top: 2px; }
.scope-note { margin: 16px 0 0; color: #7b8b86; font-size: 13px; }
</style>
