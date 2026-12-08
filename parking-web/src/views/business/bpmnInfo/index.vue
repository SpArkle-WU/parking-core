<template>
  <div class="app-container">
    <!-- 高级搜索部分 -->
    <el-form :model="queryParams" ref="queryForm" size="small" :inline="true" v-show="showSearch" label-width="68px">
      <el-form-item label="流程类型" prop="bpmnType">
        <el-select v-model="queryParams.bpmnType" placeholder="请选择流程类型" clearable>
          <el-option
            v-for="dict in inspectionFlowTypes"
            :key="dict.value"
            :label="dict.label"
            :value="dict.value"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="部署时间">
        <el-date-picker
          v-model="daterangeDeployTime"
          style="width: 240px"
          value-format="yyyy-MM-dd HH:mm:ss"
          type="daterange"
          range-separator="-"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
        ></el-date-picker>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="el-icon-search" size="mini" @click="handleQuery">搜索</el-button>
        <el-button icon="el-icon-refresh" size="mini" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <!-- 按钮部分 -->
    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button
          type="primary"
          plain
          icon="el-icon-plus"
          size="mini"
          @click="uploadOpenHandle"
        >流程定义部署</el-button>
      </el-col>
    </el-row>

    <!-- 表格数据部分 -->
    <el-table v-loading="loading" :data="bpmnInfoList">
      <el-table-column label="流程名称" align="center" prop="bpmnLabel" />
      <el-table-column label="流程类型" align="center" prop="bpmnType">
        <template slot-scope="scope">
          <dict-tag :options="inspectionFlowTypes" :value="scope.row.bpmnType"/>
        </template>
      </el-table-column>
      <el-table-column label="流程定义key" align="center" prop="processDefinitionKey" />
      <el-table-column label="部署时间" align="center" prop="deployTime" width="180">
        <template slot-scope="scope">
          <span>{{ parseTime(scope.row.deployTime, '{y}-{m}-{d} {h}:{i}:{s}') }}</span>
        </template>
      </el-table-column>
      <el-table-column label="流程版本" align="center" prop="version" />
      <el-table-column label="描述信息" align="center" prop="info" />
      <el-table-column label="流程文件" align="center" class-name="small-padding fixed-width">
        <template slot-scope="scope">
          <el-button
            size="mini"
            type="text"
            icon="el-icon-search"
            @click="xmlResourceHandle(scope.row.id)"
          >查看</el-button>
        </template>
      </el-table-column>
      <el-table-column label="流程图" align="center" class-name="small-padding fixed-width">
        <template slot-scope="scope">
          <el-button
            size="mini"
            type="text"
            icon="el-icon-search"
            @click="pngResourceHandle(scope.row.id)"
          >查看</el-button>
        </template>
      </el-table-column>
      <el-table-column label="操作" align="center" class-name="small-padding fixed-width">
        <template slot-scope="scope">
          <el-button
            size="mini"
            type="text"
            icon="el-icon-delete"
            @click="cancelBpmnInfoHandle(scope.row.id)"
          >撤销</el-button>
        </template>
      </el-table-column>
    </el-table>
    
    <pagination
      v-show="total>0"
      :total="total"
      :page.sync="queryParams.pageNum"
      :limit.sync="queryParams.pageSize"
      @pagination="getList"
    />

    <!-- 流程定义部署（文件上传） 对话框 -->
    <el-dialog :title="title" :visible.sync="open" width="500px" append-to-body>
      <el-form ref="form" :model="form" :rules="rules" label-width="100px">
        <el-row>
          <el-col :span="24">
            <el-form-item label="流程类型" prop="bpmnType">
              <el-select v-model="form.bpmnType" placeholder="请选择流程类型">
                <el-option
                  v-for="dict in inspectionFlowTypes"
                  :key="dict.value"
                  :label="dict.label"
                  :value="parseInt(dict.value)"
                ></el-option>
              </el-select>
            </el-form-item>
          </el-col>
          <el-col>
            <el-form-item label="请选择文件: ">
              <el-upload
                ref="upfile"
                action="upload"
                style="display: inline"
                :auto-upload="false"
                :on-change="handleChange"
                :limit="1"
                :file-list="fileList"
              >
              <el-button type="success">选择文件</el-button>
              </el-upload>
              </el-form-item>
            </el-col>
          <el-col :span="24">
            <el-form-item label="描述信息" prop="info">
              <el-input v-model="form.info" placeholder="请输入描述信息" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <div slot="footer" class="dialog-footer">
        <el-button type="primary" @click="submitForm">确 定</el-button>
        <el-button @click="cancel">取 消</el-button>
      </div>
    </el-dialog>

    <!-- 流程文件查看 XML -->
    <el-dialog :title="xmlTitle" :visible.sync="xmlOpen" width="800px" append-to-body>
      {{ xmlResource }}
    </el-dialog>
    <!-- 流程图查看 png -->
    <el-dialog :title="pngTitle" :visible.sync="pngOpen" width="800px" append-to-body>
      <div v-html="pngResource"></div>
    </el-dialog>
  </div>
</template>

<script>
import { listBpmnInfo ,addBpmnInfo ,readResource ,cancelBpmnInfo  } from "@/api/business/bpmnInfo"

export default {
  name: "BpmnInfo",
  data() {
    return {
      inspectionFlowTypes: [{ label: '设备巡检', value: '3', raw: { listClass: 'primary', cssClass: '' } }],
      // 流程图对话框标题
      pngTitle:'',
      // 流程图对话框显示/隐藏
      pngOpen:false,
      // 流程图资源
      pngResource:'',
      // 流程文件对话框标题
      xmlTitle:'',
      // 流程文件对话框显示/隐藏
      xmlOpen:false,
      // 流程文件资源
      xmlResource:'',
      // 已选择的文件列表
      fileList:[],
      // 遮罩层
      loading: true,
      // 选中数组
      ids: [],
      // 非单个禁用
      single: true,
      // 非多个禁用
      multiple: true,
      // 显示搜索条件
      showSearch: true,
      // 总条数
      total: 0,
      // 流程定义明细表格数据
      bpmnInfoList: [],
      // 弹出层标题
      title: "",
      // 是否显示弹出层
      open: false,
      // 描述信息时间范围
      daterangeDeployTime: [],
      // 查询参数
      queryParams: {
        pageNum: 1,
        pageSize: 10,
        bpmnType: null,
        deployTime: null
      },
      // 表单参数
      form: {},
      // 表单校验
      rules: {
        bpmnType: [
          { required: true, message: "流程类型不能为空", trigger: "change" }
        ],
      }
    }
  },
  created() {
    this.getList()
  },
  methods: {
    /** 查询流程定义明细列表 */
    getList() {
      this.loading = true
      if (!this.queryParams.params) {
        this.queryParams.params = {}
      }
      if (null != this.daterangeDeployTime && '' != this.daterangeDeployTime) {
        this.queryParams.params["beginDeployTime"] = this.daterangeDeployTime[0]
        this.queryParams.params["endDeployTime"] = this.daterangeDeployTime[1]
      } else {
        this.queryParams.params["beginDeployTime"] = null
        this.queryParams.params["endDeployTime"] = null
      }
      listBpmnInfo(this.queryParams).then(response => {
        this.bpmnInfoList = response.rows
        this.total = response.total
        this.loading = false
      })
    },
    // 取消按钮
    cancel() {
      this.open = false
      this.reset()
    },
    // 表单重置
    reset() {
      this.form = {
        bpmnType: null,
        info: null
      }
      this.resetForm("form")
    },
    /** 搜索按钮操作 */
    handleQuery() {
      this.queryParams.pageNum = 1
      loading: false,
      this.getList()
    },
    /** 重置按钮操作 */
    resetQuery() {
      this.daterangeDeployTime = []
      this.queryParams.beginDeployTime = null
      this.queryParams.endDeployTime = null
      this.resetForm("queryForm")
      this.handleQuery()
    },
    /** 打开文件上传对话框 */
    uploadOpenHandle(){
      this.reset();
      this.fileList = [];
      this.open = true;
    },
    /** 选择文件功能 */
    handleChange(file,fileList){     
      // console.log(fileList[0]) 
      // 大小验证  不能超过10MB 
      let maxSize = 1024 * 1024 * 10;
      if(fileList[0].size > maxSize){
        this.$modal.msgError('最大只支持上传10MB文件!');
        this.fileList = []; // 清空非法文件
        return;
      }
      // 类型验证 xml 和 bpmn
      let fileName = fileList[0].name;
      console.log(fileName)
      let str = fileName.substring(fileName.lastIndexOf(".") + 1).toLowerCase();
      let arr = ['xml','bpmn'];
      if(!arr.includes(str)){
        this.$modal.msgError('只支持 XML 及 BPMN 文件');
        this.fileList = []; // 清空非法文件
        return;
      }
      // 验证通过后赋值。
      this.fileList = fileList;
    },
    /** 提交按钮 */
    submitForm() {
      this.$refs["form"].validate(valid => {
        if (valid) {
          // 提交前保证必须选择了文件
          if(!this.fileList || this.fileList.length === 0){
            this.$modal.msgError("请上传流程文件！");
            return;
          }
          // 封装参数  文件上传需要使用 formData 对象
          let formData = new FormData();
          // console.log(this.fileList[0].raw)
          // console.log(this.form.bpmnType)
          // console.log(this.form.info)
          formData.append("file",this.fileList[0].raw);         // 封装文件
          formData.append("bpmnLabel",this.fileList[0].name); // 文件名
          formData.append("bpmnType",this.form.bpmnType);    // 审批类型
          formData.append("info",this.form.info);            // 备注信息
          // 携带封装的参数发送异步请求
          addBpmnInfo(formData).then(resp => {
            this.title = "流程审批"
            this.getList();
            this.$modal.msgSuccess("部署成功");
            this.open = false;
          })
        }
      })
    },
    /** 流程文件查看按钮 */
    xmlResourceHandle(id){
      // 携带参数发送异步请求。请求资源
      readResource(id,'xml').then(resp => {
        this.xmlTitle = '流程文件查看';
        this.xmlResource = resp;    // 这里直接返回的是流。
        this.xmlOpen = true;
      })
    },
    /** 流程图查看按钮 */
    pngResourceHandle(id){
      // 携带参数发送异步请求。请求资源
      readResource(id,'png').then(resp => {
        this.pngTitle = '流程图查看';
        this.pngResource = resp;    // 这里直接返回的是流。
        this.pngOpen = true;
      })
    },
    /** 流程定义删除 */
    cancelBpmnInfoHandle(id){
      this.$modal.confirm('您确认要撤销当前的流程审核定义吗？').then(()=>{
        cancelBpmnInfo(id).then(()=>{
          this.getList();
          this.$modal.msgSuccess("撤销成功");
        })
      })
    },
    
    
  }
}
</script>
