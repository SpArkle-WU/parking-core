<template>
  <div class="app-container incident-page">
    <header class="incident-header"><div><h2>运营事件中心</h2><p>统一跟踪异常、责任人、处理结果和复核闭环</p></div><div><el-button v-hasPermi="['business:incident:dispatchRule']" icon="el-icon-setting" @click="openRules">派单规则</el-button><el-button icon="el-icon-refresh" @click="getList">刷新</el-button></div></header>
    <el-form :inline="true" size="small" :model="query">
      <el-form-item label="车库"><el-select v-model="query.garageId" clearable filterable placeholder="全部授权车库"><el-option v-for="garage in garages" :key="garage.id" :label="garage.garageName" :value="garage.id" /></el-select></el-form-item>
      <el-form-item label="状态"><el-select v-model="query.status" clearable><el-option v-for="item in statuses" :key="item.value" :label="item.label" :value="item.value" /></el-select></el-form-item>
      <el-form-item label="等级"><el-select v-model="query.level" clearable><el-option v-for="item in levels" :key="item.value" :label="item.label" :value="item.value" /></el-select></el-form-item>
      <el-form-item><el-button type="primary" icon="el-icon-search" @click="search">查询</el-button><el-button @click="reset">重置</el-button></el-form-item>
    </el-form>
    <el-table v-loading="loading" :data="rows" size="small">
      <el-table-column prop="incidentNo" label="事件编号" width="170" />
      <el-table-column prop="title" label="事件" min-width="190" show-overflow-tooltip />
      <el-table-column prop="incidentType" label="类型" width="130"><template slot-scope="scope">{{ typeLabel(scope.row.incidentType) }}</template></el-table-column>
      <el-table-column label="等级" width="90"><template slot-scope="scope"><el-tag size="mini" :type="levelType(scope.row.level)">{{ levelLabel(scope.row.level) }}</el-tag></template></el-table-column>
      <el-table-column label="状态" width="110"><template slot-scope="scope"><el-tag size="mini" :type="statusType(scope.row.status)">{{ statusLabel(scope.row.status) }}</el-tag></template></el-table-column>
      <el-table-column prop="assigneeName" label="责任人" width="100"><template slot-scope="scope">{{ scope.row.assigneeName || '未分派' }}</template></el-table-column>
      <el-table-column prop="createTime" label="创建时间" width="160" />
      <el-table-column label="操作" width="320" fixed="right"><template slot-scope="scope">
        <el-button v-hasPermi="['business:incident:query']" type="text" size="small" @click="openDetail(scope.row)">详情</el-button>
        <el-button v-if="['OPEN','ASSIGNED'].includes(scope.row.status)" v-hasPermi="['business:incident:assign']" type="text" size="small" @click="openAssign(scope.row)">派单</el-button>
        <el-button v-if="scope.row.status === 'ASSIGNED'" v-hasPermi="['business:incident:handle']" type="text" size="small" @click="simpleAction(scope.row, 'accept', '确认接单？')">接单</el-button>
        <el-button v-if="scope.row.status === 'ASSIGNED'" v-hasPermi="['business:incident:handle']" type="text" size="small" @click="simpleAction(scope.row, 'start', '确认开始处理？')">开始处理</el-button>
        <el-button v-if="scope.row.status === 'IN_PROGRESS'" v-hasPermi="['business:incident:handle']" type="text" size="small" @click="promptAction(scope.row, 'resolve', '提交处理结果', '请填写现场处理结果')">提交复核</el-button>
        <el-button v-if="scope.row.status === 'WAITING_VERIFY'" v-hasPermi="['business:incident:verify']" type="text" size="small" @click="verifyAction(scope.row)">复核</el-button>
        <el-button v-if="scope.row.status === 'RESOLVED'" v-hasPermi="['business:incident:close']" type="text" size="small" @click="promptAction(scope.row, 'close', '关闭事件', '请填写关闭说明')">关闭</el-button>
        <el-button v-if="!['CLOSED','CANCELLED'].includes(scope.row.status)" v-hasPermi="['business:incident:close']" class="danger-action" type="text" size="small" @click="promptAction(scope.row, 'cancel', '取消事件', '请填写取消原因')">取消</el-button>
      </template></el-table-column>
    </el-table>
    <pagination v-show="total > 0" :total="total" :page.sync="query.pageNum" :limit.sync="query.pageSize" @pagination="getList" />

    <el-dialog title="事件派单" :visible.sync="assignVisible" width="460px">
      <el-form label-width="90px"><el-form-item label="事件">{{ current.incidentNo }}</el-form-item><el-form-item label="责任人 ID"><el-input-number v-model="assignForm.assigneeId" :min="1" :controls="false" /></el-form-item><el-alert title="责任人名称和车库权限由服务端校验" type="info" :closable="false" show-icon /></el-form>
      <div slot="footer"><el-button @click="assignVisible = false">取消</el-button><el-button type="primary" @click="submitAssign">确认派单</el-button></div>
    </el-dialog>

    <el-dialog title="自动派单规则" :visible.sync="rulesVisible" width="760px">
      <el-form :inline="true" size="small" class="rule-form">
        <el-form-item label="规则编码"><el-input v-model.trim="ruleForm.ruleCode" maxlength="40" /></el-form-item>
        <el-form-item label="车库"><el-select v-model="ruleForm.garageId" filterable><el-option v-for="garage in garages" :key="garage.id" :label="garage.garageName" :value="garage.id" /></el-select></el-form-item>
        <el-form-item label="等级"><el-select v-model="ruleForm.level"><el-option label="全部等级" value="*" /><el-option v-for="item in levels" :key="item.value" :label="item.label" :value="item.value" /></el-select></el-form-item>
        <el-form-item label="责任人 ID"><el-input-number v-model="ruleForm.assigneeId" :min="1" :controls="false" /></el-form-item>
        <el-form-item label="优先级"><el-input-number v-model="ruleForm.priority" :min="1" /></el-form-item>
        <el-form-item><el-checkbox v-model="ruleForm.enabled">启用</el-checkbox></el-form-item>
        <el-form-item><el-button type="primary" @click="submitRule">{{ ruleForm.id ? '更新规则' : '新增规则' }}</el-button><el-button @click="resetRule">清空</el-button></el-form-item>
      </el-form>
      <el-alert title="自动化开关启用后，规则只负责建单和派单，不会提交或通过审批。" type="info" :closable="false" show-icon />
      <el-table :data="dispatchRules" size="small" class="rule-table"><el-table-column prop="ruleCode" label="编码" min-width="140" /><el-table-column prop="garageId" label="车库 ID" width="85" /><el-table-column prop="level" label="等级" width="90" /><el-table-column prop="assigneeId" label="责任人 ID" width="100" /><el-table-column prop="priority" label="优先级" width="80" /><el-table-column label="状态" width="70"><template slot-scope="scope">{{ scope.row.enabled ? '启用' : '停用' }}</template></el-table-column><el-table-column label="操作" width="110"><template slot-scope="scope"><el-button type="text" @click="editRule(scope.row)">编辑</el-button><el-button type="text" class="danger-action" @click="deleteRule(scope.row)">删除</el-button></template></el-table-column></el-table>
    </el-dialog>

    <el-drawer title="事件闭环详情" :visible.sync="detailVisible" size="48%">
      <div v-if="detail.incident" class="detail-body">
        <div class="detail-title"><div><span>{{ detail.incident.incidentNo }}</span><h3>{{ detail.incident.title }}</h3></div><el-tag :type="statusType(detail.incident.status)">{{ statusLabel(detail.incident.status) }}</el-tag></div>
        <el-descriptions :column="2" border size="small"><el-descriptions-item label="等级">{{ levelLabel(detail.incident.level) }}</el-descriptions-item><el-descriptions-item label="责任人">{{ detail.incident.assigneeName || '未分派' }}</el-descriptions-item><el-descriptions-item label="来源">{{ detail.incident.sourceType }} #{{ detail.incident.sourceId }}</el-descriptions-item><el-descriptions-item label="设备 / 传感器">{{ detail.incident.deviceId || '--' }} / {{ detail.incident.sensorId || '--' }}</el-descriptions-item><el-descriptions-item label="说明" :span="2">{{ detail.incident.description || '--' }}</el-descriptions-item></el-descriptions>
        <h4>闭环时间线</h4>
        <el-timeline><el-timeline-item v-for="event in detail.timeline" :key="event.id" :timestamp="event.occurredAt" placement="top"><el-card shadow="never"><strong>{{ eventLabel(event.eventType) }}</strong><p>{{ event.content }}</p><small>{{ event.actorName || event.actorType }} · {{ event.fromStatus || '创建' }} → {{ event.toStatus }}</small></el-card></el-timeline-item></el-timeline>
      </div>
    </el-drawer>
  </div>
</template>

<script>
import { listIncidents, getIncident, actOnIncident, listDispatchRules, saveDispatchRule, removeDispatchRule } from '@/api/business/incident'
import { listParkingGarages } from '@/api/business/parkingGarage'

function requestId(action, id) { return `${action}-${id}-${Date.now()}-${Math.random().toString(36).slice(2, 9)}` }

export default {
  name: 'OperationsIncident',
  data() {
    return {
      loading: false, rows: [], total: 0, garages: [], current: {}, detail: {}, detailVisible: false, assignVisible: false, rulesVisible: false, dispatchRules: [],
      assignForm: { assigneeId: undefined },
      ruleForm: { id: undefined, ruleCode: '', garageId: undefined, incidentType: 'DEVICE_ALARM', level: '*', assigneeId: undefined, priority: 100, enabled: true },
      query: { pageNum: 1, pageSize: 10, garageId: undefined, status: '', level: '' },
      statuses: [{ value: 'OPEN', label: '待分派' }, { value: 'ASSIGNED', label: '已分派' }, { value: 'IN_PROGRESS', label: '处理中' }, { value: 'WAITING_VERIFY', label: '待复核' }, { value: 'RESOLVED', label: '已解决' }, { value: 'CLOSED', label: '已关闭' }, { value: 'CANCELLED', label: '已取消' }],
      levels: [{ value: 'WARN', label: '警告' }, { value: 'MAJOR', label: '重要' }, { value: 'CRITICAL', label: '紧急' }]
    }
  },
  created() { this.loadGarages(); this.getList(); if (this.$route.query.id) this.openDetail({ id: this.$route.query.id }) },
  methods: {
    loadGarages() { listParkingGarages({ pageNum: 1, pageSize: 1000 }).then(res => { this.garages = res.rows || [] }) },
    getList() { this.loading = true; listIncidents(this.query).then(res => { this.rows = res.rows || []; this.total = res.total || 0 }).finally(() => { this.loading = false }) },
    search() { this.query.pageNum = 1; this.getList() },
    reset() { this.query = { pageNum: 1, pageSize: 10, garageId: undefined, status: '', level: '' }; this.getList() },
    async openDetail(row) { this.detail = await getIncident(row.id); this.detailVisible = true },
    openAssign(row) { this.current = row; this.assignForm = { assigneeId: row.assigneeId }; this.assignVisible = true },
    async submitAssign() { if (!this.assignForm.assigneeId) return this.$message.warning('请填写责任人ID'); await actOnIncident(this.current.id, 'assign', { ...this.assignForm, requestId: requestId('assign', this.current.id) }); this.assignVisible = false; this.$message.success('派单成功'); this.getList() },
    async openRules() { this.dispatchRules = await listDispatchRules(); this.rulesVisible = true },
    resetRule() { this.ruleForm = { id: undefined, ruleCode: '', garageId: undefined, incidentType: 'DEVICE_ALARM', level: '*', assigneeId: undefined, priority: 100, enabled: true } },
    editRule(row) { this.ruleForm = { ...row } },
    async submitRule() { if (!this.ruleForm.ruleCode || !this.ruleForm.garageId || !this.ruleForm.assigneeId) return this.$message.warning('请填写规则编码、车库和责任人'); await saveDispatchRule(this.ruleForm); this.$message.success('派单规则已保存'); this.resetRule(); this.dispatchRules = await listDispatchRules() },
    async deleteRule(row) { await this.$confirm(`确认删除规则 ${row.ruleCode}？`, '删除派单规则', { type: 'warning' }); await removeDispatchRule(row.id); this.$message.success('派单规则已删除'); this.dispatchRules = await listDispatchRules() },
    async simpleAction(row, action, message) { await this.$confirm(message, '运营事件', { type: 'warning' }); await actOnIncident(row.id, action, { requestId: requestId(action, row.id) }); this.$message.success('操作成功'); this.getList() },
    async promptAction(row, action, title, message) { try { const answer = await this.$prompt(message, title, { inputType: 'textarea', inputValidator: value => Boolean(value && value.trim()), inputErrorMessage: '内容不能为空' }); await actOnIncident(row.id, action, { requestId: requestId(action, row.id), content: answer.value.trim() }); this.$message.success('操作成功'); this.getList() } catch (error) { if (error !== 'cancel' && error !== 'close') throw error } },
    async verifyAction(row) { try { const approved = await this.$confirm('选择“通过”将事件标记为已解决；选择“驳回”将退回处理中。', '处理结果复核', { confirmButtonText: '通过', cancelButtonText: '驳回', distinguishCancelAndClose: true, type: 'warning' }).then(() => true).catch(action => { if (action === 'cancel') return false; throw action }); const answer = await this.$prompt('请填写复核意见', approved ? '复核通过' : '复核驳回', { inputType: 'textarea', inputValidator: value => Boolean(value && value.trim()), inputErrorMessage: '复核意见不能为空' }); await actOnIncident(row.id, 'verify', { requestId: requestId('verify', row.id), approved, content: answer.value.trim() }); this.$message.success('复核完成'); this.getList() } catch (error) { if (error !== 'cancel' && error !== 'close') this.$message.error(error.message || '复核失败') } },
    statusLabel(value) { const item = this.statuses.find(item => item.value === value); return item ? item.label : value },
    statusType(value) { return { OPEN: 'danger', ASSIGNED: 'warning', IN_PROGRESS: '', WAITING_VERIFY: 'warning', RESOLVED: 'success', CLOSED: 'info', CANCELLED: 'info' }[value] || '' },
    levelLabel(value) { const item = this.levels.find(item => item.value === value); return item ? item.label : value },
    levelType(value) { return { WARN: 'warning', MAJOR: 'danger', CRITICAL: 'danger' }[value] || 'info' },
    typeLabel(value) { return { DEVICE_ALARM: '设备告警', DEVICE_OFFLINE: '设备离线', SPOT_ANOMALY: '车位异常', FEE_ANOMALY: '收费异常' }[value] || value },
    eventLabel(value) { return { CREATED: '事件创建', ASSIGNED: '事件派单', ACCEPTED: '责任人接单', STARTED: '开始处理', RESOLUTION_SUBMITTED: '提交复核', VERIFIED: '复核通过', VERIFY_REJECTED: '复核驳回', CLOSED: '事件关闭', CANCELLED: '事件取消' }[value] || value }
  }
}
</script>

<style scoped lang="scss">
.incident-page { background: #f5f7f8; min-height: calc(100vh - 84px); }
.incident-header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 18px; }
.incident-header h2 { margin: 0 0 5px; font-size: 21px; }
.incident-header p { margin: 0; color: #7a858e; font-size: 13px; }
.danger-action { color: #c45656; }
.detail-body { padding: 0 24px 30px; }
.detail-title { display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 18px; }
.detail-title span { color: #7a858e; font-size: 12px; }
.detail-title h3 { margin: 5px 0 0; }
.detail-body h4 { margin: 24px 0 16px; }
.detail-body ::v-deep .el-timeline { padding-left: 6px; }
.detail-body .el-card p { margin: 8px 0; color: #4f5c65; line-height: 1.6; }
.detail-body .el-card small { color: #89939a; }
.rule-form { margin-bottom: 10px; }
.rule-form .el-input, .rule-form .el-select { width: 150px; }
.rule-table { margin-top: 14px; }
</style>
