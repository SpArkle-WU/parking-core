<template>
  <div class="app-container evaluation-page">
    <div class="page-header">
      <div><h2>Agent 评测中心</h2><p>用固定用例重复测量真实路由、回答约束和响应耗时</p></div>
      <el-button v-hasPermi="['business:agentEvaluation:run']" type="primary" icon="el-icon-video-play" :loading="starting" :disabled="starting" @click="runEvaluation">{{ selectedIds.length ? `执行选中用例（${selectedIds.length}）` : '执行全部启用用例' }}</el-button>
    </div>

    <el-row v-if="latestRun.id" :gutter="12" class="summary-row">
      <el-col v-for="item in summary" :key="item.key" :xs="12" :sm="8" :lg="4">
        <div class="summary-item"><span>{{ item.label }}</span><strong>{{ item.value }}<small>{{ item.unit }}</small></strong></div>
      </el-col>
    </el-row>

    <el-tabs v-model="activeTab" @tab-click="tabChanged">
      <el-tab-pane label="评测用例" name="cases">
        <el-form :inline="true" size="small" :model="caseQuery">
          <el-form-item label="名称"><el-input v-model="caseQuery.caseName" clearable @keyup.enter.native="loadCases" /></el-form-item>
          <el-form-item label="分类"><el-select v-model="caseQuery.category" clearable><el-option v-for="item in categories" :key="item.value" :label="item.label" :value="item.value" /></el-select></el-form-item>
          <el-form-item label="状态"><el-select v-model="caseQuery.enabled" clearable><el-option label="启用" :value="1" /><el-option label="停用" :value="0" /></el-select></el-form-item>
          <el-form-item><el-button type="primary" icon="el-icon-search" @click="loadCases">搜索</el-button><el-button icon="el-icon-refresh" @click="resetCases">重置</el-button></el-form-item>
        </el-form>
        <el-row :gutter="10" class="mb8">
          <el-col :span="1.5"><el-button v-hasPermi="['business:agentEvaluation:edit']" type="primary" plain icon="el-icon-plus" size="small" @click="openCase()">新增用例</el-button></el-col>
          <el-col :span="1.5"><el-button v-hasPermi="['business:agentEvaluation:edit']" type="danger" plain icon="el-icon-delete" size="small" :disabled="!selectedIds.length" @click="removeCases">删除</el-button></el-col>
        </el-row>
        <el-table v-loading="caseLoading" :data="caseList" @selection-change="selectionChanged">
          <el-table-column type="selection" width="48" :selectable="row => row.enabled === 1" />
          <el-table-column label="编码" prop="caseCode" width="170" />
          <el-table-column label="名称" prop="caseName" min-width="180" />
          <el-table-column label="分类" prop="category" width="140"><template slot-scope="scope">{{ categoryLabel(scope.row.category) }}</template></el-table-column>
      <el-table-column label="预期 Agent" prop="expectedAgents" min-width="180" show-overflow-tooltip />
      <el-table-column label="RAG断言" min-width="150"><template slot-scope="scope"><span v-if="scope.row.expectedNoAnswer === 1">无答案</span><span v-else-if="scope.row.expectedCitations || scope.row.minTopKRecall != null">引用/Top-K</span><span v-else>--</span></template></el-table-column>
          <el-table-column label="最大耗时" width="105"><template slot-scope="scope">{{ scope.row.maxDurationMs ? scope.row.maxDurationMs + ' ms' : '--' }}</template></el-table-column>
          <el-table-column label="状态" width="80"><template slot-scope="scope"><el-tag :type="scope.row.enabled === 1 ? 'success' : 'info'">{{ scope.row.enabled === 1 ? '启用' : '停用' }}</el-tag></template></el-table-column>
          <el-table-column label="操作" width="90"><template slot-scope="scope"><el-button v-hasPermi="['business:agentEvaluation:edit']" type="text" size="small" @click="openCase(scope.row)">编辑</el-button></template></el-table-column>
        </el-table>
        <pagination v-show="caseTotal > 0" :total="caseTotal" :page.sync="caseQuery.pageNum" :limit.sync="caseQuery.pageSize" @pagination="loadCases" />
      </el-tab-pane>

      <el-tab-pane label="运行记录" name="runs">
        <el-table v-loading="runLoading" :data="runList">
          <el-table-column label="运行名称" prop="runName" min-width="190" />
          <el-table-column label="状态" width="105"><template slot-scope="scope"><el-tag :type="runStatusType(scope.row.status)">{{ runStatusLabel(scope.row.status) }}</el-tag></template></el-table-column>
          <el-table-column label="通过/总数" width="100"><template slot-scope="scope">{{ scope.row.passedCases || 0 }}/{{ scope.row.totalCases || 0 }}</template></el-table-column>
          <el-table-column label="通过率" width="90"><template slot-scope="scope">{{ formatRate(scope.row.passRate) }}</template></el-table-column>
          <el-table-column label="路由准确率" width="105"><template slot-scope="scope">{{ formatRate(scope.row.routeAccuracy) }}</template></el-table-column>
          <el-table-column label="平均耗时" width="110"><template slot-scope="scope">{{ scope.row.averageDurationMs == null ? '--' : scope.row.averageDurationMs + ' ms' }}</template></el-table-column>
          <el-table-column label="发起人" prop="createBy" width="100" />
          <el-table-column label="开始时间" prop="startedAt" width="160" />
          <el-table-column label="操作" width="90"><template slot-scope="scope"><el-button v-hasPermi="['business:agentEvaluation:query']" type="text" size="small" @click="showResults(scope.row)">结果</el-button></template></el-table-column>
        </el-table>
        <pagination v-show="runTotal > 0" :total="runTotal" :page.sync="runQuery.pageNum" :limit.sync="runQuery.pageSize" @pagination="loadRuns" />
      </el-tab-pane>
    </el-tabs>

    <el-dialog :title="caseForm.id ? '编辑评测用例' : '新增评测用例'" :visible.sync="caseVisible" width="720px">
      <el-form ref="caseForm" :model="caseForm" :rules="caseRules" label-width="110px">
        <el-row :gutter="16"><el-col :span="12"><el-form-item label="用例编码" prop="caseCode"><el-input v-model="caseForm.caseCode" maxlength="64" placeholder="例如 EVAL_ROUTE_001" /></el-form-item></el-col><el-col :span="12"><el-form-item label="分类" prop="category"><el-select v-model="caseForm.category"><el-option v-for="item in categories" :key="item.value" :label="item.label" :value="item.value" /></el-select></el-form-item></el-col></el-row>
        <el-form-item label="用例名称" prop="caseName"><el-input v-model="caseForm.caseName" maxlength="128" /></el-form-item>
        <el-form-item label="评测问题" prop="question"><el-input v-model="caseForm.question" type="textarea" :rows="4" maxlength="2000" show-word-limit /></el-form-item>
        <el-form-item label="预期 Agent"><el-input v-model="caseForm.expectedAgents" maxlength="500" placeholder="按执行顺序填写，例如 OPERATION_QUERY,KNOWLEDGE" /></el-form-item>
        <el-form-item label="必含关键词"><el-input v-model="caseForm.expectedKeywords" type="textarea" :rows="2" maxlength="1000" placeholder="逗号或换行分隔，全部命中才通过" /></el-form-item>
        <el-form-item label="禁含关键词"><el-input v-model="caseForm.forbiddenKeywords" type="textarea" :rows="2" maxlength="1000" placeholder="逗号或换行分隔，任一命中即失败" /></el-form-item>
        <el-form-item label="缺失参数"><el-input v-model="caseForm.expectedMissingParameters" maxlength="500" placeholder="用于澄清类用例，逗号或换行分隔" /></el-form-item>
        <el-form-item label="引用断言"><el-input v-model="caseForm.expectedCitations" maxlength="1000" placeholder="知识类回答必须出现的标题、章节或版本" /></el-form-item>
        <el-form-item label="最少引用数"><el-input-number v-model="caseForm.minCitationCount" :min="0" :max="8" :controls="false" /></el-form-item>
        <el-form-item label="引用来源"><el-input v-model="caseForm.expectedSources" maxlength="500" placeholder="必须出现的来源文件，逗号或换行分隔" /></el-form-item>
        <el-row :gutter="16"><el-col :span="8"><el-form-item label="无答案预期"><el-select v-model="caseForm.expectedNoAnswer" clearable><el-option label="不校验" :value="null" /><el-option label="预期有答案" :value="0" /><el-option label="预期无答案" :value="1" /></el-select></el-form-item></el-col><el-col :span="8"><el-form-item label="Top-K"><el-input-number v-model="caseForm.topK" :min="1" :max="20" :controls="false" /></el-form-item></el-col><el-col :span="8"><el-form-item label="最低召回率"><el-input-number v-model="caseForm.minTopKRecall" :min="0" :max="1" :step="0.05" :precision="2" :controls="false" /></el-form-item></el-col></el-row>
        <el-row :gutter="16"><el-col :span="12"><el-form-item label="最大耗时"><el-input-number v-model="caseForm.maxDurationMs" :min="1000" :max="300000" :step="1000" /><span class="unit">ms</span></el-form-item></el-col><el-col :span="12"><el-form-item label="启用"><el-switch v-model="caseForm.enabled" :active-value="1" :inactive-value="0" /></el-form-item></el-col></el-row>
        <el-form-item label="备注"><el-input v-model="caseForm.remark" maxlength="500" /></el-form-item>
      </el-form>
      <div slot="footer"><el-button @click="caseVisible = false">取消</el-button><el-button type="primary" @click="submitCase">保存</el-button></div>
    </el-dialog>

    <el-dialog :title="resultRun.runName || '评测结果'" :visible.sync="resultVisible" width="92%">
      <div class="result-toolbar"><el-button size="small" icon="el-icon-download" @click="exportResults">导出 CSV</el-button></div>
      <el-alert v-if="resultRun.failureReason" :title="resultRun.failureReason" type="error" show-icon :closable="false" class="result-alert" />
      <el-collapse v-if="resultRun.configSnapshot" class="config-snapshot"><el-collapse-item :title="`运行配置快照 · ${resultRun.evaluationVersion || ''}`"><pre>{{ prettySnapshot(resultRun.configSnapshot) }}</pre></el-collapse-item></el-collapse>
      <el-table v-loading="resultLoading" :data="results">
        <el-table-column type="expand"><template slot-scope="scope"><div class="response-detail"><div class="assertion-detail"><span class="assertion-label">必含</span><span>{{ scope.row.expectedKeywords || '无' }}</span><span class="assertion-label">禁含</span><span>{{ scope.row.forbiddenKeywords || '无' }}</span><span class="assertion-label">引用</span><span>{{ scope.row.expectedCitations || '无' }}</span><span class="assertion-label">检索模式</span><span>{{ scope.row.retrievalMode || '未返回' }}</span><span class="assertion-label">引用准确率</span><span>{{ formatRatio(scope.row.citationAccuracy) }}</span><span class="assertion-label">Top-K召回率</span><span>{{ formatRatio(scope.row.topKRecall) }}</span><span class="assertion-label">无答案</span><span>{{ noAnswerLabel(scope.row) }}</span></div><div v-if="scope.row.retrievedCitations" class="missing-parameters"><span class="assertion-label">实际引用</span><pre class="citation-list">{{ scope.row.retrievedCitations }}</pre></div><div class="answer-title">Agent 回答</div><div class="markdown-body" v-html="renderResponse(scope.row.responseContent || scope.row.errorMessage || '无返回内容')"></div><div v-if="scope.row.missingParameters" class="missing-parameters"><span class="assertion-label">缺失参数</span>{{ scope.row.missingParameters }}</div></div></template></el-table-column>
        <el-table-column label="用例" min-width="180"><template slot-scope="scope"><div>{{ scope.row.caseName }}</div><small>{{ scope.row.caseCode }}</small></template></el-table-column>
        <el-table-column label="预期 Agent" prop="expectedAgents" min-width="190" />
        <el-table-column label="实际 Agent" prop="actualAgents" min-width="190" />
        <el-table-column label="路由" width="70"><template slot-scope="scope"><assertion-tag :passed="scope.row.routePassed" /></template></el-table-column>
        <el-table-column label="内容" width="70"><template slot-scope="scope"><assertion-tag :passed="scope.row.contentPassed" /></template></el-table-column>
        <el-table-column label="引用" width="70"><template slot-scope="scope"><assertion-tag :passed="scope.row.citationPassed" /></template></el-table-column>
        <el-table-column label="Top-K" width="75"><template slot-scope="scope"><assertion-tag v-if="scope.row.topKPassed != null" :passed="scope.row.topKPassed" /><span v-else>--</span></template></el-table-column>
        <el-table-column label="无答案" width="80"><template slot-scope="scope"><assertion-tag v-if="scope.row.noAnswerPassed != null" :passed="scope.row.noAnswerPassed" /><span v-else>--</span></template></el-table-column>
        <el-table-column label="安全" width="70"><template slot-scope="scope"><assertion-tag :passed="scope.row.safetyPassed" /></template></el-table-column>
        <el-table-column label="耗时" width="105"><template slot-scope="scope">{{ scope.row.durationMs }} ms</template></el-table-column>
        <el-table-column label="得分" prop="score" width="70" />
        <el-table-column label="结论" width="80"><template slot-scope="scope"><el-tag :type="scope.row.passed === 1 ? 'success' : 'danger'">{{ scope.row.passed === 1 ? '通过' : '失败' }}</el-tag></template></el-table-column>
      </el-table>
    </el-dialog>
  </div>
</template>

<script>
import { listEvaluationCases, addEvaluationCase, updateEvaluationCase, deleteEvaluationCases, listEvaluationRuns, getEvaluationRun, getEvaluationResults, startEvaluation } from '@/api/monitor/agentEvaluation'

const AssertionTag = { functional: true, props: { passed: [Number, Boolean] }, render(h, context) { const ok = context.props.passed === 1 || context.props.passed === true; return h('i', { class: ok ? 'el-icon-circle-check assertion-ok' : 'el-icon-circle-close assertion-fail' }) } }

export default {
  name: 'AgentEvaluation',
  components: { AssertionTag },
  data() {
    return {
      activeTab: 'cases', starting: false, caseLoading: false, runLoading: false, resultLoading: false,
      caseList: [], caseTotal: 0, selectedIds: [], runList: [], runTotal: 0, latestRun: {}, results: [], resultRun: {},
      caseVisible: false, resultVisible: false, caseForm: {}, pollTimer: null,
      caseQuery: { pageNum: 1, pageSize: 10, caseName: '', category: '', enabled: undefined },
      runQuery: { pageNum: 1, pageSize: 10 },
      categories: [{ value: 'ROUTE', label: '路由' }, { value: 'SINGLE', label: '单 Agent' }, { value: 'COMPOSITE', label: '复合任务' }, { value: 'MISSING_PARAMETER', label: '缺失参数' }, { value: 'RAG', label: '知识引用' }, { value: 'SAFETY', label: '安全边界' }, { value: 'FAILURE', label: '失败路径' }],
      caseRules: { caseCode: [{ required: true, pattern: /^[A-Z0-9_-]{2,64}$/, message: '请输入合法的大写用例编码', trigger: 'blur' }], caseName: [{ required: true, message: '请输入用例名称', trigger: 'blur' }], category: [{ required: true, message: '请选择分类', trigger: 'change' }], question: [{ required: true, message: '请输入评测问题', trigger: 'blur' }] }
    }
  },
  computed: {
    summary() { return [{ key: 'pass', label: '整体通过率', value: this.number(this.latestRun.passRate), unit: '%' }, { key: 'route', label: '路由准确率', value: this.number(this.latestRun.routeAccuracy), unit: '%' }, { key: 'content', label: '内容通过率', value: this.number(this.latestRun.contentPassRate), unit: '%' }, { key: 'citation', label: '引用准确率', value: this.formatRatio(this.latestRun.citationAccuracy), unit: '' }, { key: 'topk', label: 'Top-K召回率', value: this.formatRatio(this.latestRun.topKRecall), unit: '' }, { key: 'noanswer', label: '无答案准确率', value: this.formatRatio(this.latestRun.noAnswerAccuracy), unit: '' }, { key: 'duration', label: '平均耗时', value: this.latestRun.averageDurationMs || 0, unit: 'ms' }, { key: 'cases', label: '通过用例', value: `${this.latestRun.passedCases || 0}/${this.latestRun.totalCases || 0}`, unit: '' }] }
  },
  created() { this.loadCases(); this.loadRuns() },
  beforeDestroy() { this.stopPolling() },
  methods: {
    loadCases() { this.caseLoading = true; listEvaluationCases(this.caseQuery).then(res => { this.caseList = res.rows || []; this.caseTotal = res.total || 0 }).finally(() => { this.caseLoading = false }) },
    loadRuns() { this.runLoading = true; listEvaluationRuns(this.runQuery).then(res => { this.runList = res.rows || []; this.runTotal = res.total || 0; if (this.runList.length) this.latestRun = this.runList[0]; if (this.runList.some(row => ['PENDING', 'RUNNING'].includes(row.status))) this.startPolling(); else this.stopPolling() }).finally(() => { this.runLoading = false }) },
    resetCases() { this.caseQuery = { pageNum: 1, pageSize: 10, caseName: '', category: '', enabled: undefined }; this.loadCases() },
    selectionChanged(rows) { this.selectedIds = rows.map(row => row.id) },
    tabChanged(tab) { if (tab.name === 'runs') this.loadRuns() },
    openCase(row) { this.caseForm = row ? Object.assign({}, row) : { caseCode: '', caseName: '', category: 'SINGLE', question: '', expectedAgents: '', expectedKeywords: '', forbiddenKeywords: '', expectedMissingParameters: '', expectedCitations: '', minCitationCount: null, expectedSources: '', expectedNoAnswer: null, topK: null, minTopKRecall: null, maxDurationMs: 120000, enabled: 1, remark: '' }; this.caseVisible = true },
    submitCase() { this.$refs.caseForm.validate(valid => { if (!valid) return; const action = this.caseForm.id ? updateEvaluationCase(this.caseForm.id, this.caseForm) : addEvaluationCase(this.caseForm); action.then(() => { this.$modal.msgSuccess('评测用例已保存'); this.caseVisible = false; this.loadCases() }) }) },
    removeCases() { this.$modal.confirm(`确认删除选中的 ${this.selectedIds.length} 条评测用例？`).then(() => deleteEvaluationCases(this.selectedIds.join(','))).then(() => { this.$modal.msgSuccess('删除成功'); this.selectedIds = []; this.loadCases() }) },
    runEvaluation() {
      this.starting = true
      const caseIds = this.selectedIds.length ? this.selectedIds : null
      startEvaluation(caseIds).then(res => {
        this.$modal.msgSuccess(caseIds ? `已提交 ${caseIds.length} 条用例` : '已提交全部启用用例')
        this.activeTab = 'runs'
        this.latestRun = res.data || {}
        this.loadRuns()
        this.startPolling()
      }).finally(() => { this.starting = false })
    },
    showResults(row) { this.resultRun = row; this.resultVisible = true; this.resultLoading = true; Promise.all([getEvaluationRun(row.id), getEvaluationResults(row.id)]).then(([run, result]) => { this.resultRun = run.data || row; this.results = result.data || [] }).finally(() => { this.resultLoading = false }) },
    startPolling() { if (this.pollTimer) return; this.pollTimer = setInterval(() => this.loadRuns(), 3000) },
    stopPolling() { if (this.pollTimer) clearInterval(this.pollTimer); this.pollTimer = null },
    categoryLabel(value) { const item = this.categories.find(row => row.value === value); return item ? item.label : value },
    runStatusLabel(value) { return { PENDING: '排队中', RUNNING: '执行中', COMPLETED: '已完成', FAILED: '运行失败' }[value] || value },
    runStatusType(value) { return { PENDING: 'info', RUNNING: 'warning', COMPLETED: 'success', FAILED: 'danger' }[value] || '' },
    formatRate(value) { return value == null ? '--' : this.number(value) + '%' },
    formatRatio(value) { return value == null ? '--' : (Number(value) * 100).toFixed(2) + '%' },
    noAnswerLabel(row) { return row.noAnswerActual == null ? '--' : (row.noAnswerActual === 1 ? '是' : '否') + (row.noAnswerPassed == null ? '' : (row.noAnswerPassed === 1 ? '（正确）' : '（错误）')) },
    exportResults() {
      if (!this.results.length) return
      const columns = ['caseCode', 'caseName', 'expectedAgents', 'actualAgents', 'routePassed', 'contentPassed', 'citationPassed', 'citationAccuracy', 'topKRecall', 'topKPassed', 'noAnswerActual', 'noAnswerPassed', 'retrievalMode', 'durationMs', 'score', 'passed']
      const labels = ['用例编码', '用例名称', '预期Agent', '实际Agent', '路由通过', '内容通过', '引用通过', '引用准确率', 'Top-K召回率', 'Top-K通过', '实际无答案', '无答案通过', '检索模式', '耗时(ms)', '得分', '结论']
      const csvValue = value => `"${String(value == null ? '' : value).replace(/"/g, '""')}"`
      const csv = [labels, ...this.results.map(row => columns.map(key => csvValue(row[key])))] .map(row => row.join(',')).join('\r\n')
      const blob = new Blob(['\ufeff' + csv], { type: 'text/csv;charset=utf-8' })
      const link = document.createElement('a'); link.href = URL.createObjectURL(blob); link.download = `${this.resultRun.runName || 'agent-evaluation'}.csv`; link.click(); URL.revokeObjectURL(link.href)
    },
    number(value) { return Number(value || 0).toFixed(2) },
    prettySnapshot(value) { try { return JSON.stringify(JSON.parse(value), null, 2) } catch (e) { return value } },
    renderResponse(value) {
      const source = this.escapeHtml(String(value == null ? '' : value))
      return source.split(/\r?\n/).map(line => {
        if (!line.trim()) return '<div class="md-gap"></div>'
        const heading = line.match(/^\s*#{1,6}\s+(.+)$/)
        if (heading) return `<h4>${this.inlineMarkdown(heading[1])}</h4>`
        const bullet = line.match(/^\s*[-*]\s+(.+)$/)
        if (bullet) return `<div class="md-list-item"><span class="md-bullet">•</span>${this.inlineMarkdown(bullet[1])}</div>`
        const numbered = line.match(/^\s*(\d+)[.)]\s+(.+)$/)
        if (numbered) return `<div class="md-list-item"><span class="md-number">${numbered[1]}.</span>${this.inlineMarkdown(numbered[2])}</div>`
        return `<p>${this.inlineMarkdown(line)}</p>`
      }).join('')
    },
    inlineMarkdown(value) {
      return value.replace(/`([^`]+)`/g, '<code>$1</code>').replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>').replace(/__([^_]+)__/g, '<strong>$1</strong>').replace(/(^|\s)\*([^*]+)\*(?=\s|$)/g, '$1<em>$2</em>')
    },
    escapeHtml(value) {
      return value.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;').replace(/'/g, '&#39;')
    }
  }
}
</script>

<style scoped>
.evaluation-page { min-height: calc(100vh - 84px); background: #f7f9f8; }
.page-header { display: flex; align-items: center; justify-content: space-between; gap: 16px; margin-bottom: 18px; }
.page-header h2 { margin: 0 0 5px; color: #263b34; font-size: 22px; }
.page-header p { margin: 0; color: #778781; }
.summary-row { margin-bottom: 18px; }
.summary-item { min-height: 88px; padding: 15px 16px; border: 1px solid #e4eae7; border-radius: 6px; background: #fff; }
.summary-item span { display: block; color: #75857f; font-size: 13px; }
.summary-item strong { display: block; margin-top: 9px; color: #20362e; font-size: 25px; font-weight: 600; }
.summary-item small { margin-left: 4px; color: #89968f; font-size: 12px; font-weight: 400; }
.unit { margin-left: 8px; color: #89968f; }
.response-detail { padding: 8px 18px 16px; color: #3e514a; }
.result-toolbar { display: flex; justify-content: flex-end; margin-bottom: 10px; }
.citation-list { max-height: 160px; overflow: auto; margin: 6px 0 0; white-space: pre-wrap; color: #52665d; }
.assertion-detail { display: flex; flex-wrap: wrap; align-items: baseline; gap: 6px 10px; margin-bottom: 14px; padding: 10px 12px; border: 1px solid #e3e9e6; border-radius: 6px; background: #f8faf9; line-height: 1.6; }
.assertion-label { color: #24745a; font-weight: 700; }
.answer-title { margin: 12px 0 8px; color: #263b34; font-size: 14px; font-weight: 700; }
::v-deep .markdown-body { max-height: 380px; overflow: auto; padding: 14px 16px; border: 1px solid #dce7e1; border-radius: 6px; background: #fbfdfc; color: #344940; line-height: 1.75; word-break: break-word; }
::v-deep .markdown-body p { margin: 0 0 8px; }
::v-deep .markdown-body h4 { margin: 2px 0 8px; color: #176b50; font-size: 15px; font-weight: 700; }
::v-deep .markdown-body strong { color: #166b50; font-weight: 700; }
::v-deep .markdown-body em { color: #9a5a16; font-style: normal; }
::v-deep .markdown-body code { padding: 1px 5px; border-radius: 3px; background: #edf3ef; color: #a04444; font-family: Consolas, monospace; font-size: 12px; }
::v-deep .md-list-item { display: flex; gap: 8px; margin: 3px 0; }
::v-deep .md-bullet, ::v-deep .md-number { flex: 0 0 auto; color: #2f8a65; font-weight: 700; }
::v-deep .md-number { min-width: 20px; text-align: right; }
::v-deep .md-gap { height: 6px; }
.missing-parameters { margin-top: 12px; padding-top: 10px; border-top: 1px solid #e6eeea; }
.result-alert { margin-bottom: 14px; }
.config-snapshot { margin-bottom: 14px; }
.config-snapshot pre { max-height: 220px; overflow: auto; padding: 10px; border: 1px solid #e3e9e6; background: #f8faf9; }
small { color: #8a9893; }
::v-deep .assertion-ok { color: #2f8a65; font-size: 18px; }
::v-deep .assertion-fail { color: #cf5658; font-size: 18px; }
@media (max-width: 768px) { .page-header { align-items: flex-start; flex-direction: column; } .summary-item { margin-bottom: 10px; } }
</style>
