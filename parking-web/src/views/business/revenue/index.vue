<template>
  <div class="app-container revenue-page">
    <el-form :inline="true" size="small">
      <el-form-item label="车库ID"><el-input v-model="query.garageId" placeholder="车库ID" /></el-form-item>
      <el-form-item label="日期范围"><el-date-picker v-model="dates" type="daterange" value-format="yyyy-MM-dd" range-separator="至" start-placeholder="开始" end-placeholder="结束" /></el-form-item>
      <el-form-item><el-button type="primary" icon="el-icon-data-analysis" @click="load">查询营收</el-button></el-form-item>
      <el-form-item><el-button icon="el-icon-refresh" @click="reconcile">执行对账</el-button></el-form-item>
    </el-form>
    <el-alert v-if="error" :title="error" type="error" show-icon :closable="false" />
    <div v-if="overview" class="metric-grid">
      <div v-for="item in metrics" :key="item.label" class="metric"><span>{{ item.label }}</span><strong>{{ item.value }}</strong></div>
    </div>
    <el-card v-if="overview" shadow="never" class="panel">
      <div slot="header">未来 7 日趋势预测 <span class="muted">{{ overview.forecast.algorithm }}</span></div>
      <el-table :data="overview.forecast.nextDays" size="small"><el-table-column prop="date" label="日期" /><el-table-column prop="predictedAmount" label="预测营收" /></el-table>
    </el-card>
    <el-card shadow="never" class="panel">
      <div slot="header">收费异常对账</div>
      <el-table :data="cases" size="small"><el-table-column prop="orderNo" label="订单" /><el-table-column prop="anomalyType" label="异常类型" /><el-table-column prop="expectedAmount" label="期望金额" /><el-table-column prop="actualAmount" label="实际金额" /><el-table-column prop="status" label="状态" /></el-table>
    </el-card>
  </div>
</template>

<script>
import { getRevenueOverview, listReconciliationCases, runReconciliation } from '@/api/business/revenue'

export default {
  name: 'RevenueOperations',
  data() { return { query: { garageId: '' }, dates: [], overview: null, cases: [], error: '' } },
  computed: {
    metrics() {
      if (!this.overview) return []
      return [
        { label: '应收金额', value: this.overview.receivableAmount },
        { label: '实收金额', value: this.overview.paidAmount },
        { label: '退款金额', value: this.overview.refundedAmount },
        { label: '已支付订单', value: this.overview.paidOrderCount },
        { label: '未支付订单', value: this.overview.unpaidCompletedCount }
      ]
    }
  },
  methods: {
    range() { return { garageId: Number(this.query.garageId), startDate: this.dates[0], endDate: this.dates[1] } },
    async load() {
      this.error = ''
      try { const params = this.range(); this.overview = await getRevenueOverview(params); this.cases = await listReconciliationCases({ garageId: params.garageId }) } catch (e) { this.error = e.message || '营收数据加载失败' }
    },
    async reconcile() {
      try { await runReconciliation(this.range()); await this.load(); this.$message.success('对账完成') } catch (e) { this.error = e.message || '对账失败' }
    }
  }
}
</script>

<style scoped>
.metric-grid { display: grid; grid-template-columns: repeat(5, minmax(140px, 1fr)); gap: 12px; margin: 16px 0; }
.metric { padding: 18px; background: #f7f9fc; border: 1px solid #ebeef5; }
.metric span { display: block; color: #909399; font-size: 13px; }
.metric strong { display: block; margin-top: 8px; color: #303133; font-size: 22px; }
.panel { margin-top: 16px; }
.muted { margin-left: 12px; color: #909399; font-size: 12px; }
@media (max-width: 900px) { .metric-grid { grid-template-columns: repeat(2, 1fr); } }
</style>
