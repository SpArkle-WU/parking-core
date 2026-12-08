<template>
  <div class="app-container agent-config">
    <el-card shadow="never" class="runtime-panel">
      <div slot="header" class="panel-header"><span>Agent 运行配置</span><el-button size="mini" icon="el-icon-refresh" @click="loadRuntime">刷新</el-button></div>
      <el-table v-loading="runtimeLoading" :data="runtimeList" size="small">
        <el-table-column label="Agent" prop="agentType" width="190" />
        <el-table-column label="状态" width="100"><template slot-scope="scope"><el-switch v-model="scope.row.enabled" :active-value="1" :inactive-value="0" @change="saveRuntime(scope.row)" /></template></el-table-column>
        <el-table-column label="模型" prop="modelName" min-width="180"><template slot-scope="scope"><span>{{ scope.row.modelName || '使用环境变量' }}</span></template></el-table-column>
        <el-table-column label="Temperature" width="130" prop="temperature" />
        <el-table-column label="工具模式" width="120" prop="toolMode" />
        <el-table-column label="超时(秒)" width="100" prop="timeoutSeconds" />
        <el-table-column label="操作" width="90"><template slot-scope="scope"><el-button v-hasPermi="['business:agentConfig:edit']" type="text" size="small" @click="editRuntime(scope.row)">编辑</el-button></template></el-table-column>
      </el-table>
    </el-card>

    <el-card shadow="never" class="prompt-panel">
      <div slot="header" class="panel-header"><span>Prompt 版本</span><div><el-select v-model="queryParams.agentType" size="mini" clearable placeholder="全部 Agent" class="type-filter" @change="getPrompts"><el-option v-for="item in agentTypes" :key="item.value" :label="item.label" :value="item.value" /></el-select><el-button v-hasPermi="['business:agentConfig:add']" type="primary" size="mini" icon="el-icon-plus" @click="openPrompt()">新增版本</el-button></div></div>
      <el-table v-loading="promptLoading" :data="promptList" size="small">
        <el-table-column label="Agent" prop="agentType" width="190" />
        <el-table-column label="名称" prop="promptName" min-width="180" />
        <el-table-column label="版本" prop="version" width="70" />
        <el-table-column label="状态" prop="status" width="100"><template slot-scope="scope"><el-tag :type="scope.row.status === 'ENABLED' ? 'success' : (scope.row.status === 'DRAFT' ? 'warning' : 'info')">{{ statusLabel(scope.row.status) }}</el-tag></template></el-table-column>
        <el-table-column label="更新时间" prop="updateTime" width="160" />
        <el-table-column label="操作" width="210"><template slot-scope="scope"><el-button v-hasPermi="['business:agentConfig:edit']" type="text" size="small" @click="openPrompt(scope.row)">编辑</el-button><el-button v-if="scope.row.status !== 'ENABLED'" v-hasPermi="['business:agentConfig:publish']" type="text" size="small" @click="changePrompt(scope.row, true)">启用</el-button><el-button v-else v-hasPermi="['business:agentConfig:publish']" type="text" size="small" @click="changePrompt(scope.row, false)">停用</el-button></template></el-table-column>
      </el-table>
      <pagination v-show="promptTotal > 0" :total="promptTotal" :page.sync="queryParams.pageNum" :limit.sync="queryParams.pageSize" @pagination="getPrompts" />
    </el-card>

    <el-dialog :title="promptForm.id ? '编辑 Prompt' : '新增 Prompt 版本'" :visible.sync="promptVisible" width="760px">
      <el-form ref="promptForm" :model="promptForm" :rules="promptRules" label-width="100px">
        <el-form-item label="Agent 类型" prop="agentType"><el-select v-model="promptForm.agentType" :disabled="!!promptForm.id"><el-option v-for="item in agentTypes" :key="item.value" :label="item.label" :value="item.value" /></el-select></el-form-item>
        <el-form-item label="Prompt 名称" prop="promptName"><el-input v-model="promptForm.promptName" maxlength="128" /></el-form-item>
        <el-form-item label="Prompt 内容" prop="promptContent"><el-input v-model="promptForm.promptContent" type="textarea" :rows="18" maxlength="20000" show-word-limit /></el-form-item>
        <el-form-item label="备注"><el-input v-model="promptForm.remark" maxlength="500" /></el-form-item>
      </el-form>
      <div slot="footer"><el-button @click="promptVisible = false">取消</el-button><el-button type="primary" @click="submitPrompt">保存草稿</el-button></div>
    </el-dialog>

    <el-dialog title="编辑 Agent 运行参数" :visible.sync="runtimeVisible" width="520px">
      <el-form :model="runtimeForm" label-width="120px">
        <el-form-item label="模型名称"><el-input v-model="runtimeForm.modelName" placeholder="留空使用环境变量" /></el-form-item>
        <el-form-item label="Temperature"><el-input-number v-model="runtimeForm.temperature" :min="0" :max="2" :step="0.1" /></el-form-item>
        <el-form-item label="最大Token"><el-input-number v-model="runtimeForm.maxTokens" :min="1" :max="65536" /></el-form-item>
        <el-form-item label="工具模式"><el-select v-model="runtimeForm.toolMode"><el-option label="本地工具" value="LOCAL" /><el-option label="MCP工具" value="MCP" /><el-option label="本地 + MCP" value="BOTH" /></el-select></el-form-item>
        <el-form-item label="超时(秒)"><el-input-number v-model="runtimeForm.timeoutSeconds" :min="1" :max="600" /></el-form-item>
        <el-form-item label="备注"><el-input v-model="runtimeForm.remark" maxlength="500" /></el-form-item>
      </el-form>
      <div slot="footer"><el-button @click="runtimeVisible = false">取消</el-button><el-button type="primary" @click="submitRuntime">保存</el-button></div>
    </el-dialog>
  </div>
</template>

<script>
import { listAgentPrompts, addAgentPrompt, updateAgentPrompt, enableAgentPrompt, disableAgentPrompt, listAgentRuntimeConfigs, updateAgentRuntimeConfig } from '@/api/monitor/agentConfig'

export default {
  name: 'AgentConfig',
  data() {
    return {
      runtimeLoading: false, promptLoading: false, runtimeList: [], promptList: [], promptTotal: 0,
      runtimeVisible: false, promptVisible: false, runtimeForm: {},
      queryParams: { pageNum: 1, pageSize: 10, agentType: '' },
      promptForm: {},
      agentTypes: [{ value: 'ROUTE', label: '路由' }, { value: 'OPERATION_QUERY', label: '运营查询' }, { value: 'DEVICE_DIAGNOSIS', label: '设备诊断' }, { value: 'INSPECTION', label: '巡检' }, { value: 'KNOWLEDGE', label: '知识助手' }, { value: 'REVIEW', label: '结果审核' }],
      promptRules: { agentType: [{ required: true, message: '请选择 Agent 类型', trigger: 'change' }], promptName: [{ required: true, message: '请输入 Prompt 名称', trigger: 'blur' }], promptContent: [{ required: true, message: '请输入 Prompt 内容', trigger: 'blur' }] }
    }
  },
  created() { this.loadRuntime(); this.getPrompts() },
  methods: {
    loadRuntime() { this.runtimeLoading = true; listAgentRuntimeConfigs().then(res => { this.runtimeList = res.data || [] }).finally(() => { this.runtimeLoading = false }) },
    getPrompts() { this.promptLoading = true; listAgentPrompts(this.queryParams).then(res => { this.promptList = res.rows || []; this.promptTotal = res.total || 0 }).finally(() => { this.promptLoading = false }) },
    editRuntime(row) { this.runtimeForm = Object.assign({}, row); this.runtimeVisible = true },
    saveRuntime(row) { updateAgentRuntimeConfig(row.agentType, row).then(() => { this.$modal.msgSuccess('运行状态已更新'); this.loadRuntime() }).catch(() => { row.enabled = row.enabled ? 0 : 1 }) },
    submitRuntime() { updateAgentRuntimeConfig(this.runtimeForm.agentType, this.runtimeForm).then(() => { this.$modal.msgSuccess('运行配置已保存'); this.runtimeVisible = false; this.loadRuntime() }) },
    openPrompt(row) { this.promptForm = row ? Object.assign({}, row) : { agentType: '', promptName: '', promptContent: '', remark: '' }; if (row && row.status !== 'DRAFT') { this.promptForm.id = null; this.promptForm.promptName = row.promptName + '（新版本）' } this.promptVisible = true },
    submitPrompt() { this.$refs.promptForm.validate(valid => { if (!valid) return; const action = this.promptForm.id ? updateAgentPrompt(this.promptForm.id, this.promptForm) : addAgentPrompt(this.promptForm); action.then(() => { this.$modal.msgSuccess('Prompt 草稿已保存'); this.promptVisible = false; this.getPrompts() }) }) },
    changePrompt(row, enabled) { const action = enabled ? enableAgentPrompt(row.id) : disableAgentPrompt(row.id); this.$modal.confirm(enabled ? '启用后该 Agent 将使用此 Prompt，确认？' : '停用后将回退 classpath 默认 Prompt，确认？').then(() => action).then(() => { this.$modal.msgSuccess(enabled ? 'Prompt 已启用' : 'Prompt 已停用'); this.getPrompts() }) },
    statusLabel(value) { return { DRAFT: '草稿', ENABLED: '已启用', DISABLED: '已停用' }[value] || value }
  }
}
</script>

<style scoped>
.agent-config { background: #f6f8f7; min-height: calc(100vh - 84px); }
.runtime-panel, .prompt-panel { margin-bottom: 18px; }
.panel-header { display: flex; align-items: center; justify-content: space-between; }
.type-filter { width: 150px; margin-right: 10px; }
</style>
