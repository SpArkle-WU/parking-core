<template>
  <div class="app-container">
    <el-form :inline="true" size="small" :model="queryParams">
      <el-form-item label="文档名称"><el-input v-model="queryParams.documentName" clearable @keyup.enter.native="getList" /></el-form-item>
      <el-form-item label="状态">
        <el-select v-model="queryParams.status" clearable>
          <el-option v-for="item in statuses" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
      </el-form-item>
      <el-form-item><el-button type="primary" icon="el-icon-search" @click="getList">搜索</el-button><el-button icon="el-icon-refresh" @click="resetQuery">重置</el-button></el-form-item>
    </el-form>
    <el-row :gutter="10" class="mb8"><el-col :span="1.5"><el-button v-hasPermi="['business:knowledge:add']" type="primary" icon="el-icon-upload2" size="small" @click="openUpload">上传 Markdown</el-button></el-col></el-row>
    <el-table v-loading="loading" :data="list">
      <el-table-column label="文档名称" prop="documentName" min-width="220" />
      <el-table-column label="标题" prop="title" min-width="180" />
      <el-table-column label="大小" prop="fileSize" width="100"><template slot-scope="scope">{{ formatSize(scope.row.fileSize) }}</template></el-table-column>
      <el-table-column label="状态" prop="status" width="120"><template slot-scope="scope"><el-tag :type="statusType(scope.row.status)">{{ statusLabel(scope.row.status) }}</el-tag></template></el-table-column>
      <el-table-column label="失败原因" prop="failureReason" min-width="180" show-overflow-tooltip />
      <el-table-column label="创建时间" prop="createTime" width="160" />
      <el-table-column label="操作" width="300" fixed="right"><template slot-scope="scope">
        <el-button v-if="scope.row.status === 'PENDING_REVIEW'" v-hasPermi="['business:knowledge:review']" type="text" size="small" @click="review(scope.row, true)">通过</el-button>
        <el-button v-if="scope.row.status === 'PENDING_REVIEW'" v-hasPermi="['business:knowledge:review']" type="text" size="small" @click="review(scope.row, false)">驳回</el-button>
        <el-button v-if="scope.row.status === 'DRAFT' || scope.row.status === 'OFFLINE'" v-hasPermi="['business:knowledge:publish']" type="text" size="small" @click="publish(scope.row)">发布</el-button>
        <el-button v-if="scope.row.status === 'PUBLISHED'" v-hasPermi="['business:knowledge:offline']" type="text" size="small" @click="offline(scope.row)">下线</el-button>
        <el-button v-hasPermi="['business:knowledge:remove']" type="text" size="small" @click="remove(scope.row)">删除</el-button>
      </template></el-table-column>
    </el-table>
    <pagination v-show="total > 0" :total="total" :page.sync="queryParams.pageNum" :limit.sync="queryParams.pageSize" @pagination="getList" />
    <el-dialog title="上传 Markdown 文档" :visible.sync="uploadVisible" width="520px">
      <el-form label-width="90px">
        <el-form-item label="文件"><el-upload :auto-upload="false" :limit="1" accept=".md,.markdown" :on-change="selectFile" :file-list="fileList"><el-button size="small">选择文件</el-button></el-upload></el-form-item>
        <el-form-item label="知识标题"><el-input v-model="uploadForm.title" maxlength="255" /></el-form-item>
        <el-form-item label="备注"><el-input v-model="uploadForm.remark" type="textarea" maxlength="500" /></el-form-item>
      </el-form>
      <div slot="footer"><el-button @click="uploadVisible = false">取消</el-button><el-button type="primary" @click="submitUpload">上传</el-button></div>
    </el-dialog>
  </div>
</template>

<script>
import { listKnowledge, uploadKnowledge, reviewKnowledge, publishKnowledge, offlineKnowledge, delKnowledge } from '@/api/business/knowledge'

export default {
  name: 'KnowledgeDocument',
  data() { return { loading: false, list: [], total: 0, fileList: [], uploadVisible: false, uploadForm: { title: '', remark: '' }, queryParams: { pageNum: 1, pageSize: 10, documentName: '', status: '' }, statuses: [{ value: 'PENDING_REVIEW', label: '待审核' }, { value: 'DRAFT', label: '已审核' }, { value: 'PUBLISHED', label: '已发布' }, { value: 'OFFLINE', label: '已下线' }, { value: 'FAILED', label: '失败' }] } },
  created() { this.getList() },
  methods: {
    getList() { this.loading = true; listKnowledge(this.queryParams).then(res => { this.list = res.rows || []; this.total = res.total || 0 }).finally(() => { this.loading = false }) },
    resetQuery() { this.queryParams.documentName = ''; this.queryParams.status = ''; this.queryParams.pageNum = 1; this.getList() },
    openUpload() { this.fileList = []; this.uploadForm = { title: '', remark: '' }; this.uploadVisible = true },
    selectFile(file, files) { const ext = (file.name.split('.').pop() || '').toLowerCase(); if (!['md', 'markdown'].includes(ext) || file.size > 10 * 1024 * 1024) { this.$modal.msgError('仅支持 10MB 以内的 Markdown 文件'); this.fileList = []; return } this.fileList = files.slice(-1) },
    submitUpload() { if (!this.fileList.length) { this.$modal.msgError('请选择 Markdown 文件'); return } const data = new FormData(); data.append('file', this.fileList[0].raw); data.append('title', this.uploadForm.title); data.append('remark', this.uploadForm.remark); uploadKnowledge(data).then(() => { this.$modal.msgSuccess('上传成功，等待审核'); this.uploadVisible = false; this.getList() }) },
    review(row, approved) { const reason = approved ? '' : '后台审核未通过'; this.$modal.confirm(approved ? '确认通过该文档？' : '确认驳回该文档？').then(() => reviewKnowledge(row.id, approved, reason)).then(() => { this.$modal.msgSuccess('审核完成'); this.getList() }) },
    publish(row) { this.$modal.confirm('发布后 Agent 将自动读取该文档，确认发布？').then(() => publishKnowledge(row.id)).then(() => { this.$modal.msgSuccess('发布成功'); this.getList() }) },
    offline(row) { this.$modal.confirm('下线后 Agent 将不再读取该文档，确认下线？').then(() => offlineKnowledge(row.id)).then(() => { this.$modal.msgSuccess('下线成功'); this.getList() }) },
    remove(row) { this.$modal.confirm('确认删除该知识文档？').then(() => delKnowledge(row.id)).then(() => { this.$modal.msgSuccess('删除成功'); this.getList() }) },
    statusLabel(status) { const item = this.statuses.find(item => item.value === status); return item ? item.label : status },
    statusType(status) { return { PUBLISHED: 'success', FAILED: 'danger', PENDING_REVIEW: 'warning', OFFLINE: 'info' }[status] || '' },
    formatSize(size) { if (!size) return '0 B'; if (size < 1024) return size + ' B'; if (size < 1024 * 1024) return (size / 1024).toFixed(1) + ' KB'; return (size / 1024 / 1024).toFixed(1) + ' MB' }
  }
}
</script>
