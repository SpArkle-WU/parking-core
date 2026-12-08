<template>
  <div class="operations-center">
    <header class="page-header">
      <div>
        <h1>智慧运营中心</h1>
        <p>告警诊断、知识检索、巡检确认与车库日报</p>
      </div>
      <el-tag size="small" effect="plain">人工确认闭环</el-tag>
    </header>

    <el-tabs v-model="activeTab" class="work-tabs" @tab-click="handleTabClick">
      <el-tab-pane label="停车场看板" name="dashboard">
        <section class="dashboard-toolbar">
          <el-select v-model="selectedGarageId" filterable placeholder="选择授权车库" :loading="garagesLoading" @change="loadDashboard">
            <el-option v-for="garage in garages" :key="garage.id" :label="garage.garageName" :value="garage.id" />
          </el-select>
          <span class="observed-at">{{ dashboardSummary ? `数据更新于 ${dashboardSummary.observedAt}` : '尚未加载数据' }}</span>
          <el-button size="small" icon="el-icon-refresh" :loading="dashboardLoading" @click="loadDashboard">刷新</el-button>
        </section>
        <el-alert v-if="!garagesLoading && !garages.length" title="当前账号没有可访问的车库" type="info" :closable="false" show-icon />
        <template v-if="dashboardSummary">
          <div class="dashboard-heading"><div><span class="eyebrow">单车库实时运营</span><h2>{{ dashboardSummary.garageName }}</h2></div><span>每 15 秒自动刷新</span></div>
          <div class="dashboard-metrics">
            <div v-for="item in dashboardMetrics" :key="item.label" class="dashboard-metric"><span>{{ item.label }}</span><strong>{{ item.value }}</strong><small>{{ item.note }}</small></div>
          </div>
          <section class="dashboard-section">
            <div class="section-heading"><h3>车位状态</h3><el-select v-model="spotQuery.status" clearable placeholder="全部状态" size="small" @change="filterSpots"><el-option v-for="item in spotStatuses" :key="item.value" :label="item.label" :value="item.value" /></el-select></div>
            <el-table :data="spots" v-loading="spotsLoading" size="small" empty-text="暂无车位数据">
              <el-table-column prop="spotCode" label="车位号" min-width="100" />
              <el-table-column prop="areaName" label="区域" min-width="100" />
              <el-table-column label="状态" width="110"><template slot-scope="scope"><el-tag size="mini" :type="spotStatusType(scope.row.status)">{{ spotStatusLabel(scope.row.status) }}</el-tag></template></el-table-column>
              <el-table-column prop="plateNo" label="车牌" min-width="110"><template slot-scope="scope">{{ scope.row.plateNo || '--' }}</template></el-table-column>
              <el-table-column label="操作" width="150"><template slot-scope="scope"><el-dropdown v-if="scope.row.status !== '1'" v-hasPermi="['business:parkingSpot:status']" size="mini" @command="status => updateSpot(scope.row, status)"><el-button size="mini" plain>调整状态<i class="el-icon-arrow-down el-icon--right" /></el-button><el-dropdown-menu slot="dropdown"><el-dropdown-item v-for="item in changeableSpotStatuses(scope.row.status)" :key="item.value" :command="item.value">设为{{ item.label }}</el-dropdown-item></el-dropdown-menu></el-dropdown><span v-else class="muted">车辆在场</span></template></el-table-column>
            </el-table>
            <div class="dashboard-pagination"><el-pagination :current-page.sync="spotQuery.pageNum" :page-size="spotQuery.pageSize" :total="spotTotal" layout="total, prev, pager, next" @current-change="loadSpots" /></div>
          </section>
          <section class="dashboard-section">
            <div class="section-heading"><h3>活动设备告警 <el-badge :value="dashboardAlarms.length" :hidden="!dashboardAlarms.length" /></h3><el-button type="text" @click="openAlarmWorkspace">进入告警处置</el-button></div>
            <el-table :data="dashboardAlarms" v-loading="dashboardAlarmLoading" size="small" empty-text="当前车库没有活动告警">
              <el-table-column prop="id" label="告警 ID" width="90" /><el-table-column prop="ruleCode" label="规则" min-width="130" show-overflow-tooltip /><el-table-column prop="alarmLevel" label="级别" width="90" /><el-table-column prop="lastTime" label="最近发生时间" width="170" />
              <el-table-column label="操作" width="260"><template slot-scope="scope"><el-button type="text" @click="diagnoseAlarm(scope.row)">智能诊断</el-button><el-button v-hasPermi="['business:incident:add']" type="text" @click="createIncident(scope.row)">生成事件</el-button><el-button v-hasPermi="['business:sensor:edit']" type="text" class="danger-link" @click="closeAlarm(scope.row)">关闭告警</el-button></template></el-table-column>
            </el-table>
          </section>
        </template>
      </el-tab-pane>
      <el-tab-pane label="告警智能处置" name="alarm">
        <section class="workspace-grid">
          <div class="control-panel">
            <h2>选择告警</h2>
            <el-form label-position="top">
              <el-form-item label="车库 ID">
                <div class="inline-control">
                  <el-input-number v-model="alarmGarageId" :min="1" :controls="false" />
                  <el-button icon="el-icon-refresh" :loading="alarmListLoading" @click="loadActiveAlarms">加载活动告警</el-button>
                </div>
              </el-form-item>
              <el-table v-if="activeAlarms.length" :data="activeAlarms" size="mini" class="alarm-table" highlight-current-row @current-change="selectAlarm">
                <el-table-column prop="id" label="ID" width="56" />
                <el-table-column prop="ruleCode" label="规则" show-overflow-tooltip />
                <el-table-column prop="alarmLevel" label="级别" width="58" />
              </el-table>
              <el-form-item label="告警 ID">
                <el-input-number v-model="alarmForm.alarmId" :min="1" :controls="false" />
              </el-form-item>
              <el-form-item label="处置关注点">
                <el-input v-model="alarmForm.question" type="textarea" :rows="4" maxlength="2000" show-word-limit placeholder="例如：分析异常原因并给出现场巡检重点" />
              </el-form-item>
              <el-button type="primary" icon="el-icon-cpu" :loading="alarmLoading" @click="runAlarmResolution">开始智能处置</el-button>
            </el-form>
            <p class="boundary-note"><i class="el-icon-lock" />系统只生成诊断和草稿，不会自动关闭告警或写入工单。</p>
          </div>

          <div class="result-panel">
            <div v-if="!alarmResult" class="empty-result">
              <i class="el-icon-warning-outline" />
              <span>输入告警 ID 后开始诊断</span>
            </div>
            <template v-else>
              <div class="result-title">
                <div><span class="eyebrow">告警 #{{ alarmResult.alarm.id }}</span><h2>{{ alarmStatus }}</h2></div>
                <el-tag :type="alarmResult.alarm.status === 'ACTIVE' ? 'danger' : 'info'" size="small">{{ alarmResult.alarm.status }}</el-tag>
              </div>
              <dl class="fact-grid">
                <div><dt>车库</dt><dd>{{ alarmResult.alarm.garageId }}</dd></div>
                <div><dt>设备</dt><dd>{{ alarmResult.alarm.deviceId || '--' }}</dd></div>
                <div><dt>传感器</dt><dd>{{ alarmResult.alarm.sensorId || '--' }}</dd></div>
                <div><dt>最近值</dt><dd>{{ alarmResult.alarm.lastValue || '--' }}</dd></div>
              </dl>
              <div class="analysis-block"><h3>诊断与知识依据</h3><pre>{{ alarmResult.analysis }}</pre></div>
              <div v-if="alarmResult.knowledgeReferences && alarmResult.knowledgeReferences.length" class="analysis-block">
                <h3>引用资料</h3><p v-for="reference in alarmResult.knowledgeReferences" :key="reference.citation">{{ reference.citation }}</p>
              </div>
              <div v-if="alarmResult.inspectionDraft" class="draft-block">
                <div><span class="eyebrow">待人工确认</span><h3>{{ alarmResult.inspectionDraft.draft.orderNo }}</h3></div>
                <p>{{ alarmResult.inspectionDraft.draft.description }}</p>
                <el-table :data="alarmResult.inspectionDraft.draft.inspectionItems || []" size="mini">
                  <el-table-column prop="action" label="待验证检查项" /><el-table-column prop="expectedResult" label="判断标准" />
                </el-table>
                <el-button :disabled="confirming" @click="editAlarmDraft">修改后重新确认</el-button>
                <el-button :disabled="confirming" @click="cancelAlarmDraft">取消草稿</el-button>
                <el-button type="success" icon="el-icon-check" :loading="confirming" @click="confirmAlarmDraft">确认创建巡检工单</el-button>
              </div>
              <el-alert v-else :title="alarmResult.nextAction" type="warning" :closable="false" show-icon />
              <InspectionProgress v-if="alarmResult.orderId" :order-id="alarmResult.orderId" />
            </template>
          </div>
        </section>
      </el-tab-pane>

      <el-tab-pane label="车库运营日报" name="report">
        <section class="report-toolbar">
          <el-form :inline="true">
            <el-form-item label="车库 ID"><el-input-number v-model="reportForm.garageId" :min="1" :controls="false" /></el-form-item>
            <el-form-item label="统计日期"><el-date-picker v-model="reportForm.date" type="date" value-format="yyyy-MM-dd" :clearable="false" /></el-form-item>
            <el-form-item label="关注点"><el-input v-model="reportForm.focus" maxlength="500" placeholder="可选：重点关注设备风险" /></el-form-item>
            <el-form-item>
              <el-button type="primary" icon="el-icon-document" :loading="reportLoading" @click="runDailyReport">生成日报</el-button>
              <el-button icon="el-icon-time" :loading="historyLoading" @click="loadReportHistory">历史日报</el-button>
            </el-form-item>
          </el-form>
        </section>

        <div v-if="reportResult" class="report-content">
          <div class="metric-grid">
            <div v-for="item in reportMetrics" :key="item.label" class="metric-item">
              <i :class="item.icon" /><div><span>{{ item.label }}</span><strong>{{ item.value }}</strong></div>
            </div>
          </div>
          <section class="report-document">
            <div class="result-title">
              <div><span class="eyebrow">{{ reportResult.facts.statisticDate }}</span><h2>{{ reportResult.facts.garageName }}运营日报</h2></div>
              <span class="observed-at">数据观察时间 {{ reportResult.facts.observedAt }}</span>
            </div>
            <pre>{{ reportResult.report }}</pre>
            <div class="report-actions">
              <el-button size="mini" icon="el-icon-download" @click="exportReport(reportResult)">导出当前日报</el-button>
            </div>
          </section>
        </div>
        <div v-else class="report-placeholder"><i class="el-icon-data-analysis" /><span>选择车库和日期生成运营日报</span></div>
        <section v-if="reportHistoryVisible" class="report-history">
          <div class="history-heading"><h3>日报历史</h3><span>按车库和统计日期查询，生成同日内容会幂等更新</span></div>
          <el-table :data="reportHistory" size="small" v-loading="historyLoading" @row-click="openReportHistory">
            <el-table-column prop="statisticDate" label="统计日期" width="130" />
            <el-table-column prop="garageName" label="车库" min-width="160" show-overflow-tooltip />
            <el-table-column prop="observedAt" label="数据观察时间" width="180" />
            <el-table-column prop="generatedBy" label="来源" width="150" />
            <el-table-column label="操作" width="130"><template slot-scope="scope"><el-button type="text" icon="el-icon-view" @click.stop="openReportHistory(scope.row)">查看</el-button></template></el-table-column>
          </el-table>
          <div class="history-pagination"><el-pagination layout="total, prev, pager, next" :current-page.sync="historyQuery.pageNum" :page-size="historyQuery.pageSize" :total="historyTotal" @current-change="loadReportHistory" /></div>
        </section>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script>
import { resolveAlarm, generateDailyReport, confirmInspectionDraft, updateInspectionDraft, cancelInspectionDraft } from '@/api/agent'
import InspectionProgress from '@/components/InspectionProgress'
import { listAlarmEvents, closeAlarmEvent } from '@/api/business/alarmEvent'
import { listDailyReports, getDailyReport, getOperationsSummary } from '@/api/business/operationsDaily'
import { listParkingGarages } from '@/api/business/parkingGarage'
import { listSpot, updateSpotStatus } from '@/api/business/parkingSpot'
import { createIncidentFromAlarm } from '@/api/business/incident'

function today() {
  const date = new Date()
  const offset = date.getTimezoneOffset() * 60000
  return new Date(date.getTime() - offset).toISOString().slice(0, 10)
}

export default {
  name: 'OperationsDaily',
  components: { InspectionProgress },
  data() {
    return {
      activeTab: 'dashboard',
      garages: [],
      selectedGarageId: null,
      garagesLoading: false,
      dashboardLoading: false,
      dashboardAlarmLoading: false,
      spotsLoading: false,
      dashboardSummary: null,
      spots: [],
      spotTotal: 0,
      spotQuery: { pageNum: 1, pageSize: 10, status: undefined },
      dashboardAlarms: [],
      refreshTimer: null,
      alarmLoading: false,
      confirming: false,
      reportLoading: false,
      historyLoading: false,
      reportHistoryVisible: false,
      reportHistory: [],
      historyTotal: 0,
      historyQuery: { pageNum: 1, pageSize: 10 },
      alarmListLoading: false,
      alarmGarageId: 1,
      activeAlarms: [],
      alarmForm: { alarmId: 1, question: '' },
      reportForm: { garageId: 1, date: today(), focus: '' },
      alarmResult: null,
      reportResult: null
    }
  },
  computed: {
    dashboardMetrics() {
      const data = this.dashboardSummary || {}
      return [
        { label: '车位总数', value: data.totalSpotCount || 0, note: '当前车库' },
        { label: '空闲车位', value: data.availableSpotCount || 0, note: `${data.occupiedSpotCount || 0} 个占用` },
        { label: '维修 / 预约', value: `${data.maintenanceSpotCount || 0} / ${data.reservedSpotCount || 0}`, note: '车位状态' },
        { label: '设备状态', value: `${data.normalDeviceCount || 0} / ${data.abnormalDeviceCount || 0}`, note: `正常 / 异常，共 ${data.totalDeviceCount || 0} 台` },
        { label: '活动告警', value: data.activeAlarmCount || 0, note: '待处理告警' },
        { label: '今日进 / 出', value: `${data.entryVehicleCount || 0} / ${data.exitVehicleCount || 0}`, note: '车辆通行' }
      ]
    },
    spotStatuses() {
      return [{ value: '0', label: '空闲' }, { value: '1', label: '占用' }, { value: '2', label: '维修' }, { value: '3', label: '预约' }]
    },
    alarmStatus() {
      const alarm = this.alarmResult && this.alarmResult.alarm
      return alarm ? `${alarm.ruleCode || '设备'} · ${alarm.alarmLevel || '未知级别'}` : ''
    },
    reportMetrics() {
      const facts = this.reportResult ? this.reportResult.facts : {}
      return [
        { label: '停车订单', value: facts.parkingOrderCount, icon: 'el-icon-tickets' },
        { label: '入场 / 出场', value: `${facts.entryVehicleCount} / ${facts.exitVehicleCount}`, icon: 'el-icon-sort' },
        { label: '空闲 / 占用', value: `${facts.availableSpotCount} / ${facts.occupiedSpotCount}`, icon: 'el-icon-s-grid' },
        { label: '活动告警', value: facts.activeAlarmCount, icon: 'el-icon-warning-outline' },
        { label: '新增 / 恢复告警', value: `${facts.newAlarmCount} / ${facts.recoveredAlarmCount}`, icon: 'el-icon-refresh' },
        { label: '待办巡检', value: facts.pendingInspectionCount, icon: 'el-icon-finished' },
        { label: '正常 / 异常设备', value: `${facts.normalDeviceCount} / ${facts.abnormalDeviceCount}`, icon: 'el-icon-monitor' },
        { label: '当日巡检工单', value: facts.inspectionOrderCount, icon: 'el-icon-document-checked' }
      ]
    }
  },
  created() {
    if (this.$route.query.tab === 'alarm') this.activeTab = 'alarm'
    this.loadGarages()
    this.startDashboardRefresh()
  },
  activated() {
    this.startDashboardRefresh()
  },
  deactivated() {
    this.stopDashboardRefresh()
  },
  beforeDestroy() {
    this.stopDashboardRefresh()
  },
  methods: {
    async loadGarages() {
      this.garagesLoading = true
      try {
        const response = await listParkingGarages({ pageNum: 1, pageSize: 1000 })
        this.garages = response.rows || []
        if (this.garages.length && !this.selectedGarageId) this.selectedGarageId = this.garages[0].id
        if (this.selectedGarageId) {
          this.alarmGarageId = this.selectedGarageId
          this.reportForm.garageId = this.selectedGarageId
        }
        if (this.selectedGarageId) await this.loadDashboard()
        if (this.activeTab === 'alarm' && this.selectedGarageId) this.loadActiveAlarms()
      } catch (error) {
        this.$message.error(error.message || '授权车库加载失败')
      } finally { this.garagesLoading = false }
    },
    handleTabClick(tab) {
      if (tab.name === 'dashboard') { this.loadDashboard(); this.startDashboardRefresh() } else {
        this.stopDashboardRefresh()
        if (tab.name === 'alarm') this.loadActiveAlarms()
      }
    },
    startDashboardRefresh() {
      this.stopDashboardRefresh()
      if (this.activeTab === 'dashboard') this.refreshTimer = setInterval(() => this.loadDashboard(), 15000)
    },
    stopDashboardRefresh() { if (this.refreshTimer) { clearInterval(this.refreshTimer); this.refreshTimer = null } },
    async loadDashboard() {
      if (!this.selectedGarageId || this.activeTab !== 'dashboard') return
      this.dashboardLoading = true
      try {
        const date = today()
        const summary = await getOperationsSummary(this.selectedGarageId, date)
        this.dashboardSummary = summary
        await Promise.all([this.loadSpots(), this.loadDashboardAlarms()])
      } catch (error) { this.$message.error(error.message || '停车场看板加载失败') } finally { this.dashboardLoading = false }
    },
    async loadSpots() {
      if (!this.selectedGarageId) return
      this.spotsLoading = true
      try {
        const response = await listSpot({ ...this.spotQuery, garageId: this.selectedGarageId })
        this.spots = response.rows || []
        this.spotTotal = response.total || 0
      } catch (error) { this.$message.error(error.message || '车位状态加载失败') } finally { this.spotsLoading = false }
    },
    filterSpots() { this.spotQuery.pageNum = 1; this.loadSpots() },
    async loadDashboardAlarms() {
      this.dashboardAlarmLoading = true
      try {
        const response = await listAlarmEvents({ garageId: this.selectedGarageId, status: 'ACTIVE', pageNum: 1, pageSize: 20 })
        this.dashboardAlarms = response.rows || []
      } catch (error) { this.$message.error(error.message || '活动告警加载失败') } finally { this.dashboardAlarmLoading = false }
    },
    spotStatusLabel(status) { return ({ '0': '空闲', '1': '占用', '2': '维修', '3': '预约' })[status] || '未知' },
    spotStatusType(status) { return ({ '0': 'success', '1': 'danger', '2': 'warning', '3': 'info' })[status] || 'info' },
    changeableSpotStatuses(current) { return this.spotStatuses.filter(item => item.value !== current) },
    async updateSpot(spot, status) {
      try {
        let plateNo
        if (status === '1') {
          const answer = await this.$prompt('请输入驶入车辆车牌号。', '登记车位占用', { confirmButtonText: '继续', cancelButtonText: '取消', inputValidator: value => Boolean(value && value.trim()), inputErrorMessage: '车牌号不能为空' })
          plateNo = answer.value.trim()
        }
        await this.$confirm(`确认将车位 ${spot.spotCode} 从“${this.spotStatusLabel(spot.status)}”调整为“${this.spotStatusLabel(status)}”？`, '确认状态变更', { type: 'warning' })
        await updateSpotStatus(spot.id, status, plateNo)
        this.$message.success('车位状态已更新')
        await this.loadDashboard()
      } catch (error) { if (error !== 'cancel' && error !== 'close') this.$message.error(error.message || '车位状态更新失败') }
    },
    diagnoseAlarm(alarm) {
      this.alarmGarageId = this.selectedGarageId
      this.alarmForm.alarmId = alarm.id
      this.alarmForm.question = '请分析告警原因并给出现场处置建议。'
      this.activeTab = 'alarm'
      this.runAlarmResolution()
    },
    async createIncident(alarm) {
      try {
        await this.$confirm(`确认将告警 #${alarm.id} 纳入运营事件闭环？重复操作不会重复创建。`, '生成运营事件', { type: 'warning' })
        const incident = await createIncidentFromAlarm(alarm.id, { requestId: `alarm-${alarm.id}-${Date.now()}`, content: `${alarm.ruleCode || '设备'}告警处置` })
        this.$message.success(`运营事件 ${incident.incidentNo} 已就绪`)
        const target = this.$router.resolve('/parking/incident').route
        if (target.matched.length && target.matched[target.matched.length - 1].path !== '*') this.$router.push({ path: '/parking/incident', query: { id: incident.id } }).catch(() => {})
      } catch (error) { if (error !== 'cancel' && error !== 'close') this.$message.error(error.message || '运营事件创建失败') }
    },
    openAlarmWorkspace() { this.alarmGarageId = this.selectedGarageId; this.activeTab = 'alarm'; this.loadActiveAlarms() },
    async closeAlarm(alarm) {
      try {
        const answer = await this.$prompt('请填写关闭原因，关闭操作会写入告警处置状态。', '关闭告警', { confirmButtonText: '确认关闭', cancelButtonText: '取消', inputType: 'textarea', inputValidator: value => Boolean(value && value.trim()), inputErrorMessage: '关闭原因不能为空' })
        await closeAlarmEvent(alarm.id, answer.value.trim())
        this.$message.success('告警已关闭')
        await this.loadDashboard()
      } catch (error) { if (error !== 'cancel' && error !== 'close') this.$message.error(error.message || '关闭告警失败') }
    },
    async loadActiveAlarms() {
      this.alarmListLoading = true
      try {
        const response = await listAlarmEvents({ garageId: this.alarmGarageId, status: 'ACTIVE', pageNum: 1, pageSize: 20 })
        this.activeAlarms = response.rows || []
        if (!this.activeAlarms.length) this.$message.info('当前车库没有活动告警')
      } catch (error) {
        this.$message.error(error.message || '活动告警加载失败')
      } finally {
        this.alarmListLoading = false
      }
    },
    selectAlarm(row) {
      if (row) this.alarmForm.alarmId = row.id
    },
    async runAlarmResolution() {
      if (!this.alarmForm.alarmId) return
      this.alarmLoading = true
      this.alarmResult = null
      try {
        this.alarmResult = await resolveAlarm(this.alarmForm)
      } catch (error) {
        this.$message.error(error.message || '告警处置失败')
      } finally {
        this.alarmLoading = false
      }
    },
    async confirmAlarmDraft() {
      const draft = this.alarmResult && this.alarmResult.inspectionDraft
      if (!draft) return
      try {
        await this.$confirm('确认后将创建真实巡检工单，是否继续？', '人工确认', { type: 'warning' })
        this.confirming = true
        const result = await confirmInspectionDraft(draft.confirmationToken)
        this.$set(this.alarmResult, 'inspectionDraft', null)
        this.$set(this.alarmResult, 'nextAction', `巡检工单已创建：${result.orderId || '请在工单列表查看'}`)
        this.$set(this.alarmResult, 'orderId', result.orderId)
        this.$message.success(result.message || '巡检工单已创建')
      } catch (error) {
        if (error !== 'cancel') this.$message.error(error.message || '确认创建失败')
      } finally {
        this.confirming = false
      }
    },
    async editAlarmDraft() {
      const draft = this.alarmResult.inspectionDraft
      try {
        const result = await this.$prompt('检查项和引用将保留，修改后原确认令牌失效。', '修改巡检说明',
          { inputValue: draft.draft.description, inputType: 'textarea', inputValidator: value => !!value && !!value.trim() && value.length <= 500 || '请填写1至500字说明' })
        this.$set(this.alarmResult, 'inspectionDraft', await updateInspectionDraft({ confirmationToken: draft.confirmationToken, description: result.value, priority: draft.draft.priority }))
      } catch (error) { if (error !== 'cancel' && error !== 'close') this.$message.error(error.message || '草稿修改失败') }
    },
    async cancelAlarmDraft() {
      try {
        await this.$confirm('取消后将不再允许使用此草稿创建工单。', '取消草稿')
        await cancelInspectionDraft(this.alarmResult.inspectionDraft.confirmationToken)
        this.$set(this.alarmResult, 'inspectionDraft', null)
        this.$set(this.alarmResult, 'nextAction', '巡检草稿已取消，告警及诊断证据仍保留。')
      } catch (error) { if (error !== 'cancel' && error !== 'close') this.$message.error(error.message || '取消失败') }
    },
    async runDailyReport() {
      if (!this.reportForm.garageId || !this.reportForm.date) return
      this.reportLoading = true
      this.reportResult = null
      try {
        this.reportResult = await generateDailyReport(this.reportForm)
      } catch (error) {
        this.$message.error(error.message || '日报生成失败')
      } finally {
        this.reportLoading = false
      }
    },
    async loadReportHistory() {
      this.reportHistoryVisible = true
      this.historyLoading = true
      try {
        const response = await listDailyReports({ ...this.historyQuery, garageId: this.reportForm.garageId, date: this.reportForm.date })
        this.reportHistory = response.rows || []
        this.historyTotal = response.total || 0
      } catch (error) {
        this.$message.error(error.message || '日报历史加载失败')
      } finally {
        this.historyLoading = false
      }
    },
    async openReportHistory(row) {
      if (!row || !row.id) return
      try {
        const detail = await getDailyReport(row.id)
        let facts = {}
        try { facts = typeof detail.factsJson === 'string' ? JSON.parse(detail.factsJson) : (detail.facts || {}) } catch (ignored) {}
        this.reportResult = { reportId: detail.id, facts, report: detail.reportContent, generatedAt: detail.observedAt }
        this.activeTab = 'report'
      } catch (error) {
        this.$message.error(error.message || '日报详情加载失败')
      }
    },
    exportReport(result) {
      if (!result) return
      const facts = JSON.stringify(result.facts || {}, null, 2)
      const text = `智慧停车运营日报\n\n${result.report || ''}\n\n统计事实：\n${facts}`
      const blob = new Blob([text], { type: 'text/plain;charset=utf-8' })
      const url = URL.createObjectURL(blob)
      const link = document.createElement('a')
      link.href = url
      link.download = `运营日报-${(result.facts && result.facts.statisticDate) || 'unknown'}.txt`
      link.click()
      URL.revokeObjectURL(url)
    }
  }
}
</script>

<style scoped lang="scss">
.operations-center { min-height: calc(100vh - 84px); padding: 24px 28px 40px; background: #f4f6f8; color: #25313b; }
.page-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 16px; }
.page-header h1 { margin: 0 0 5px; font-size: 22px; letter-spacing: 0; }
.page-header p { margin: 0; color: #75808a; font-size: 13px; }
.work-tabs { padding: 0 22px 24px; border: 1px solid #dfe4e8; border-radius: 6px; background: #fff; }
.workspace-grid { display: grid; grid-template-columns: 310px minmax(0, 1fr); gap: 24px; padding-top: 8px; }
.control-panel { padding-right: 24px; border-right: 1px solid #e5e9ec; }
.control-panel h2, .result-panel h2 { margin: 0 0 18px; font-size: 16px; }
.control-panel ::v-deep .el-input-number, .report-toolbar ::v-deep .el-input-number { width: 100%; }
.inline-control { display: grid; grid-template-columns: minmax(0, 1fr) auto; gap: 8px; }
.alarm-table { margin: -4px 0 18px; border: 1px solid #e3e7e9; }
.boundary-note { margin: 18px 0 0; color: #78838d; font-size: 12px; line-height: 1.65; }
.boundary-note i { margin-right: 5px; color: #21745e; }
.result-panel { min-height: 470px; }
.empty-result, .report-placeholder { min-height: 420px; display: grid; place-content: center; justify-items: center; gap: 12px; color: #8b969f; }
.empty-result i, .report-placeholder i { font-size: 36px; color: #91aaa2; }
.result-title { display: flex; align-items: flex-start; justify-content: space-between; gap: 16px; margin-bottom: 18px; }
.result-title h2 { margin: 4px 0 0; }
.eyebrow { color: #728078; font-size: 12px; }
.fact-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 1px; margin: 0 0 20px; overflow: hidden; border: 1px solid #e1e6e4; border-radius: 5px; background: #e1e6e4; }
.fact-grid div { padding: 12px; background: #f9fbfa; }
.fact-grid dt { color: #7a858e; font-size: 11px; }
.fact-grid dd { margin: 5px 0 0; color: #26353e; font-size: 15px; font-weight: 600; }
.analysis-block { padding: 16px; border-left: 3px solid #28785f; background: #f5f9f7; }
.analysis-block h3, .draft-block h3 { margin: 0 0 10px; font-size: 14px; }
pre { margin: 0; white-space: pre-wrap; overflow-wrap: anywhere; font-family: inherit; font-size: 13px; line-height: 1.75; }
.draft-block { margin-top: 18px; padding: 16px; border: 1px solid #b8d6cc; border-radius: 5px; background: #f8fcfa; }
.draft-block p { color: #55616a; font-size: 13px; line-height: 1.65; }
.report-toolbar { padding: 12px 0 0; border-bottom: 1px solid #e6eaed; }
.dashboard-toolbar { display: flex; align-items: center; gap: 14px; padding: 10px 0 18px; border-bottom: 1px solid #e6eaed; }
.dashboard-toolbar .el-select { width: 280px; }
.dashboard-toolbar .observed-at { margin-left: auto; }
.dashboard-heading { display: flex; align-items: end; justify-content: space-between; margin: 20px 0 14px; }
.dashboard-heading h2 { margin: 4px 0 0; font-size: 18px; }
.dashboard-heading > span, .muted { color: #7e8991; font-size: 12px; }
.dashboard-metrics { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 1px; margin-bottom: 24px; border: 1px solid #e1e6e4; background: #e1e6e4; }
.dashboard-metric { min-height: 92px; padding: 14px 16px; background: #fbfcfc; }
.dashboard-metric span, .dashboard-metric small { display: block; color: #78848a; font-size: 12px; }
.dashboard-metric strong { display: block; margin: 7px 0 4px; color: #25313b; font-size: 22px; }
.dashboard-metric small { font-size: 11px; }
.dashboard-section { margin: 22px 0 26px; }
.section-heading { display: flex; align-items: center; justify-content: space-between; margin-bottom: 10px; }
.section-heading h3 { display: flex; align-items: center; gap: 10px; margin: 0; font-size: 15px; }
.section-heading .el-select { width: 140px; }
.dashboard-pagination { padding: 14px 0 0; text-align: right; }
.danger-link { color: #c45656; }
.report-toolbar ::v-deep .el-form-item:nth-child(3) .el-input { width: 260px; }
.report-content { padding-top: 20px; }
.metric-grid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 10px; }
.metric-item { min-height: 82px; display: flex; align-items: center; gap: 13px; padding: 13px 15px; border: 1px solid #e0e5e8; border-radius: 5px; background: #fbfcfc; }
.metric-item i { color: #21745e; font-size: 22px; }
.metric-item span { display: block; color: #7b858e; font-size: 11px; }
.metric-item strong { display: block; margin-top: 5px; font-size: 20px; }
.report-document { max-width: 960px; margin: 24px auto 0; padding: 24px 30px; border-top: 3px solid #21745e; background: #f7f9f8; }
.report-actions { margin-top: 18px; text-align: right; }
.report-history { margin-top: 24px; padding-top: 18px; border-top: 1px solid #e3e8ea; }
.history-heading { display: flex; align-items: baseline; gap: 12px; margin-bottom: 12px; }
.history-heading h3 { margin: 0; font-size: 15px; }
.history-heading span { color: #7d888f; font-size: 12px; }
.history-pagination { padding: 14px 0 0; text-align: right; }
.observed-at { color: #7e8991; font-size: 11px; }
@media (max-width: 960px) {
  .workspace-grid { grid-template-columns: 1fr; }
  .control-panel { padding-right: 0; padding-bottom: 20px; border-right: 0; border-bottom: 1px solid #e5e9ec; }
  .metric-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .dashboard-metrics { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
@media (max-width: 600px) {
  .operations-center { padding: 16px 12px 30px; }
  .fact-grid, .metric-grid { grid-template-columns: 1fr 1fr; }
  .dashboard-toolbar { flex-wrap: wrap; }
  .dashboard-toolbar .el-select { width: 100%; }
  .dashboard-toolbar .observed-at { margin-left: 0; flex: 1; }
  .dashboard-metrics { grid-template-columns: 1fr 1fr; }
  .report-document { padding: 18px; }
}
</style>
