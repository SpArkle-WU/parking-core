<template>
  <div v-loading="loading" class="inspection-progress">
    <el-button size="mini" icon="el-icon-refresh" @click="refresh">刷新工单 #{{ orderId }} 进度</el-button>
    <template v-if="progress">
      <p>审批：{{ labels[progress.approvalStatus] || progress.approvalStatus }} · 执行：{{ labels[progress.executionStatus] || progress.executionStatus }} · 复核：{{ labels[progress.verificationStatus] || progress.verificationStatus }}</p>
      <el-table v-if="progress.inspectionItems.length" :data="progress.inspectionItems" size="mini">
        <el-table-column prop="action" label="检查项" />
        <el-table-column prop="expectedResult" label="判断标准" />
      </el-table>
      <p v-if="progress.execution && progress.execution.verificationContent">复核意见：{{ progress.execution.verificationContent }}</p>
      <el-button v-if="progress.approvalStatus === 'DRAFT'" size="mini" :disabled="busy" @click="submitApproval">发起审批</el-button>
      <el-button v-if="canStart" v-hasPermi="['business:inspectionOrder:execute']" size="mini" :disabled="busy" @click="start">开始现场巡检</el-button>
      <el-button v-if="progress.executionStatus === 'IN_PROGRESS'" v-hasPermi="['business:inspectionOrder:execute']" size="mini" :disabled="busy" @click="openResults">提交逐项结果</el-button>
      <el-button v-if="progress.verificationStatus === 'WAITING_VERIFY'" v-hasPermi="['business:inspectionOrder:verify']" size="mini" :disabled="busy" @click="verify(true)">复核通过</el-button>
      <el-button v-if="progress.verificationStatus === 'WAITING_VERIFY'" v-hasPermi="['business:inspectionOrder:verify']" size="mini" :disabled="busy" @click="verify(false)">退回重新检查</el-button>
    </template>
    <el-dialog title="提交现场巡检结果" :visible.sync="resultsVisible" width="640px" append-to-body>
      <div v-for="item in results" :key="item.itemId" class="check-result">
        <p>{{ item.action }}</p>
        <el-select v-model="item.outcome" placeholder="检查结论" size="small">
          <el-option label="通过" value="PASS" /><el-option label="未通过" value="FAIL" /><el-option label="未验证" value="UNVERIFIED" />
        </el-select>
        <el-input v-model="item.evidence" type="textarea" :rows="2" maxlength="1000" placeholder="填写现场观测、测量结果或证据说明" />
      </div>
      <span slot="footer"><el-button @click="resultsVisible = false">取消</el-button><el-button type="primary" :loading="busy" @click="complete">提交结果</el-button></span>
    </el-dialog>
  </div>
</template>

<script>
import { getInspectionProgress, inspectionExecutionAction, submitAudit } from '@/api/business/inspectionOrder'
export default {
  name: 'InspectionProgress',
  props: { orderId: { type: Number, required: true } },
  data() {
    return { loading: false, busy: false, progress: null, resultsVisible: false, results: [],
      labels: { DRAFT: '待发起', IN_REVIEW: '审批中', APPROVED: '已通过', REJECTED: '已拒绝', CANCELLED: '已撤回',
        NOT_STARTED: '未开始', IN_PROGRESS: '执行中', COMPLETED: '已提交', PENDING: '待执行后复核',
        WAITING_VERIFY: '待人工复核', PASSED: '复核通过', FAILED: '复核未通过', NOT_RECORDED: '暂无现场记录' } }
  },
  computed: {
    canStart() { return this.progress.approvalStatus === 'APPROVED' && this.progress.executionStatus === 'NOT_STARTED' }
  },
  watch: { orderId: { immediate: true, handler() { this.refresh() } } },
  methods: {
    async submitApproval() {
      try {
        const result = await this.$prompt('请输入审批人用户 ID', '发起巡检审批', { inputPattern: /^[1-9]\d*$/, inputErrorMessage: '请输入正整数 ID' })
        this.busy = true
        await submitAudit(this.orderId, Number(result.value))
        await this.refresh()
      } catch (error) { if (error !== 'cancel' && error !== 'close') this.$message.error(error.message || '审批发起失败') }
      finally { this.busy = false }
    },
    async refresh() {
      this.loading = true
      try { this.progress = (await getInspectionProgress(this.orderId)).data }
      catch (error) { this.$message.error(error.message || '进度查询失败') }
      finally { this.loading = false }
    },
    async perform(action, data) {
      this.busy = true
      try {
        await inspectionExecutionAction(this.orderId, action, { version: this.progress.execution.version, ...data })
        this.$message.success('已保存巡检状态')
        await this.refresh()
        return true
      } catch (error) { this.$message.error(error.message || '操作失败，请刷新后重试'); return false }
      finally { this.busy = false }
    },
    async start() {
      try { await this.$confirm('开始后请逐项记录现场结果。', '开始巡检'); await this.perform('start', {}) }
      catch (ignored) {}
    },
    openResults() {
      this.results = this.progress.inspectionItems.map(item => ({ itemId: item.id, action: item.action, outcome: 'UNVERIFIED', evidence: '' }))
      this.resultsVisible = true
    },
    async complete() {
      if (this.results.some(item => !item.evidence.trim())) { this.$message.warning('请填写每个检查项的现场证据'); return }
      if (await this.perform('complete', { results: this.results.map(({ itemId, outcome, evidence }) => ({ itemId, outcome, evidence })) })) this.resultsVisible = false
    },
    async verify(passed) {
      try {
        const result = await this.$prompt('请填写复核依据。复核不会自动关闭告警。', passed ? '复核通过' : '退回检查',
          { inputType: 'textarea', inputValidator: value => !!value && !!value.trim() && value.length <= 1000 || '请填写1至1000字复核意见' })
        await this.perform('verify', { passed, content: result.value })
      } catch (ignored) {}
    }
  }
}
</script>

<style scoped>
.inspection-progress { margin-top: 12px; }
.inspection-progress p { font-size: 13px; line-height: 1.8; }
.check-result { margin-bottom: 16px; }
.check-result .el-textarea { margin-top: 8px; }
</style>
