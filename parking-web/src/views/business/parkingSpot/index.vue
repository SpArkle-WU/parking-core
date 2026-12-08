<template>
  <div class="app-container">
    <el-row :gutter="20" class="stat-row">
      <el-col :span="6">
        <el-card class="stat-card stat-total">
          <div class="stat-label">总车位</div>
          <div class="stat-value">{{ availableData.total || 0 }}</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card class="stat-card stat-free">
          <div class="stat-label">空闲</div>
          <div class="stat-value">{{ availableData.available || 0 }}</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card class="stat-card stat-occupied">
          <div class="stat-label">占用</div>
          <div class="stat-value">{{ availableData.occupied || 0 }}</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card class="stat-card stat-maintenance">
          <div class="stat-label">维修</div>
          <div class="stat-value">{{ availableData.maintenance || 0 }}</div>
        </el-card>
      </el-col>
    </el-row>

    <el-card style="margin-top: 20px">
      <div slot="header" class="clearfix">
        <span>车位实时监控</span>
        <el-button style="float: right" type="primary" size="mini" @click="refreshData">刷新</el-button>
      </div>
      <div class="spot-grid">
        <div
          v-for="spot in spotList"
          :key="spot.id"
          :class="['spot-item', getSpotClass(spot.status)]"
          @click="handleSpotClick(spot)"
        >
          <div class="spot-code">{{ spot.spotCode }}</div>
          <div class="spot-plate">{{ spot.plateNo || '--' }}</div>
        </div>
      </div>
    </el-card>

    <el-dialog :visible.sync="dialogVisible" title="车位操作" width="400px">
      <el-form label-width="80px">
        <el-form-item label="车位号">
          <span>{{ currentSpot.spotCode }}</span>
        </el-form-item>
        <el-form-item label="当前状态">
          <el-tag :type="getStatusType(currentSpot.status)">{{ getStatusText(currentSpot.status) }}</el-tag>
        </el-form-item>
        <el-form-item label="车牌号" v-if="currentSpot.status === '1'">
          <span>{{ currentSpot.plateNo }}</span>
        </el-form-item>
      </el-form>
    </el-dialog>
  </div>
</template>

<script>
import { listSpot, getAvailableCount } from '@/api/business/parkingSpot'
import request from '@/utils/request'

export default {
  name: 'ParkingSpot',
  data() {
    return {
      spotList: [],
      availableData: {},
      garageId: 1,
      dialogVisible: false,
      currentSpot: {},
      ws: null,
      wsReconnectTimer: null,
      pageDestroyed: false,
      wsReconnectCount: 0
    }
  },
  created() {
    this.loadData()
    this.initWebSocket()
  },
  destroyed() {
    this.pageDestroyed = true
    if (this.wsReconnectTimer) {
      clearTimeout(this.wsReconnectTimer)
      this.wsReconnectTimer = null
    }
    if (this.ws) {
      this.ws.onclose = null
      this.ws.close()
      this.ws = null
    }
  },
  methods: {
    loadData() {
      listSpot({ garageId: this.garageId }).then(res => {
        this.spotList = res.rows || []
      })
      getAvailableCount(this.garageId).then(res => {
        this.availableData = res.data || {}
      })
    },
    async initWebSocket() {
      if (this.pageDestroyed) {
        return
      }
      let ticket
      try {
        const response = await request({ url: '/business/socketTicket', method: 'post' })
        ticket = response.data
      } catch (error) { return }
      if (this.pageDestroyed) return
      const protocol = window.location.protocol === 'https:' ? 'wss://' : 'ws://'
      const host = window.location.host
      this.ws = new WebSocket(protocol + host + '/ws/parking')
      this.ws.onopen = () => {
        this.ws.send(JSON.stringify({ ticket }))
        this.wsReconnectCount = 0
        console.log('WebSocket已连接')
      }
      this.ws.onerror = (error) => {
        console.error('WebSocket连接异常', error)
      }
      this.ws.onmessage = (event) => {
        let msg
        try {
          msg = JSON.parse(event.data)
        } catch (e) {
          console.warn('忽略无法解析的 WebSocket 消息', event.data)
          return
        }
        if (!msg.data || String(msg.data.garageId) !== String(this.garageId)) return
        if (msg.type === 'spotStatusChange') {
          const data = msg.data
          const spot = this.spotList.find(s => s.id === data.spotId)
          if (spot) {
            spot.status = data.status
            spot.plateNo = data.plateNo
          }
        } else if (msg.type === 'availableCountChange') {
          this.availableData = msg.data.counts
        } else if (msg.type === 'sensorAlarm') {
          this.$notify({
            title: msg.data.status === 'RECOVERED' ? '传感器恢复' : '传感器告警',
            message: msg.data.sensorName + ': ' + msg.data.dataValue,
            type: msg.data.status === 'RECOVERED' ? 'success' : 'warning',
            duration: 0
          })
        }
      }
      this.ws.onclose = () => {
        if (this.pageDestroyed) {
          return
        }
        if (this.wsReconnectCount >= 10) {
          console.error('WebSocket重连次数已达上限,停止重连')
          return
        }
        this.wsReconnectCount++
        console.log('WebSocket已断开,5秒后重连(第' + this.wsReconnectCount + '次)')
        this.wsReconnectTimer = setTimeout(() => {
          this.wsReconnectTimer = null
          this.initWebSocket()
        }, 5000)
      }
    },
    getSpotClass(status) {
      const map = { '0': 'free', '1': 'occupied', '2': 'maintenance', '3': 'reserved' }
      return map[status] || 'free'
    },
    getStatusType(status) {
      const map = { '0': 'success', '1': 'danger', '2': 'info', '3': 'warning' }
      return map[status] || 'info'
    },
    getStatusText(status) {
      const map = { '0': '空闲', '1': '占用', '2': '维修', '3': '预约' }
      return map[status] || '未知'
    },
    handleSpotClick(spot) {
      this.currentSpot = spot
      this.dialogVisible = true
    },
    refreshData() {
      this.loadData()
    }
  }
}
</script>

<style scoped>
.stat-row { margin-bottom: 10px; }
.stat-card { text-align: center; }
.stat-label { font-size: 14px; color: #999; }
.stat-value { font-size: 32px; font-weight: bold; margin-top: 10px; }
.stat-total .stat-value { color: #409EFF; }
.stat-free .stat-value { color: #67C23A; }
.stat-occupied .stat-value { color: #F56C6C; }
.stat-maintenance .stat-value { color: #909399; }
.spot-grid { display: flex; flex-wrap: wrap; gap: 10px; }
.spot-item { width: 80px; height: 80px; border-radius: 8px; display: flex; flex-direction: column; align-items: center; justify-content: center; cursor: pointer; transition: all 0.3s; }
.spot-item:hover { transform: scale(1.05); }
.spot-item.free { background: #67C23A; color: #fff; }
.spot-item.occupied { background: #F56C6C; color: #fff; }
.spot-item.maintenance { background: #909399; color: #fff; }
.spot-item.reserved { background: #E6A23C; color: #fff; }
.spot-code { font-size: 14px; font-weight: bold; }
.spot-plate { font-size: 11px; margin-top: 4px; }
</style>
