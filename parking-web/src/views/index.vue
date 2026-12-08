<template>
  <div class="dashboard-container">
    <!-- 欢迎横幅 -->
    <div class="welcome-banner">
      <div class="banner-glow banner-glow--1"></div>
      <div class="banner-glow banner-glow--2"></div>
      <div class="banner-left">
        <h2 class="banner-title">{{ greeting }}，{{ nickName }}</h2>
        <p class="banner-subtitle">{{ todayText }} · 欢迎使用泊巡智助停车运营管理平台</p>
      </div>
      <div class="banner-right">
        <el-button type="primary" round size="medium" class="banner-btn" @click="goWorkspace">
          <svg-icon icon-class="message" class="btn-icon" /> 进入智能工作台
        </el-button>
      </div>
    </div>

    <!-- 统计卡片（示例数据，接入接口后替换） -->
    <div class="stat-grid">
      <div v-for="item in statCards" :key="item.label" class="stat-card">
        <div class="stat-icon" :style="{ background: item.bg, color: item.color }">
          <svg-icon :icon-class="item.icon" />
        </div>
        <div class="stat-info">
          <div class="stat-value">{{ item.value }}</div>
          <div class="stat-label">{{ item.label }}</div>
        </div>
        <div class="stat-trend" :style="{ color: item.trendColor }">
          {{ item.trend }}
        </div>
      </div>
    </div>

    <!-- 快捷入口 -->
    <div class="section-title">
      <span>快捷入口</span>
      <em>QUICK ACCESS</em>
    </div>
    <div class="quick-grid">
      <div v-for="entry in quickEntries" :key="entry.label" class="quick-card" @click="handleQuick(entry)">
        <div class="quick-icon" :style="{ background: entry.bg, color: entry.color }">
          <svg-icon :icon-class="entry.icon" />
        </div>
        <div class="quick-label">{{ entry.label }}</div>
        <div class="quick-desc">{{ entry.desc }}</div>
      </div>
    </div>

    <!-- 底部面板 -->
    <div class="bottom-grid">
      <el-card class="panel-card" shadow="never">
        <div slot="header" class="panel-header">
          <span class="panel-title"><i class="el-icon-data-line"></i> 今日运营概览</span>
        </div>
        <div class="overview-list">
          <div v-for="(item, idx) in overviewList" :key="item.label" class="overview-item">
            <span class="overview-label">{{ item.label }}</span>
            <div class="overview-bar">
              <div class="overview-bar-inner" :style="{ width: item.percent + '%', background: item.color }"></div>
            </div>
            <span class="overview-value">{{ item.value }}</span>
          </div>
        </div>
      </el-card>

      <el-card class="panel-card" shadow="never">
        <div slot="header" class="panel-header">
          <span class="panel-title"><i class="el-icon-bell"></i> 待办提醒</span>
        </div>
        <div class="todo-list">
          <div v-for="item in todoList" :key="item.title" class="todo-item">
            <span class="todo-dot" :style="{ background: item.color }"></span>
            <span class="todo-title">{{ item.title }}</span>
            <span class="todo-time">{{ item.time }}</span>
          </div>
          <div class="todo-empty">
            <el-empty description="暂无待办事项" :image-size="56"></el-empty>
          </div>
        </div>
      </el-card>
    </div>

    <div class="dashboard-note">* 统计卡片与运营概览为静态示例数据，可对接后端接口后替换。</div>
  </div>
</template>

<script>
export default {
  name: "Index",
  data() {
    return {
      statCards: [
        { label: "停车场数量", value: "12", trend: "较上月 +2", trendColor: "#22a06b", icon: "parking", bg: "linear-gradient(135deg,#e8f1fc,#d4e5f8)", color: "#2d6db5" },
        { label: "设备在线率", value: "98.6%", trend: "较昨日 +0.4%", trendColor: "#22a06b", icon: "online", bg: "linear-gradient(135deg,#e6f7f0,#d0f0e0)", color: "#22a06b" },
        { label: "今日告警", value: "3", trend: "较昨日 -5", trendColor: "#e0483e", icon: "bell", bg: "linear-gradient(135deg,#fdeeee,#fadcdc)", color: "#e0483e" },
        { label: "巡检完成率", value: "87.5%", trend: "本周目标 90%", trendColor: "#d48806", icon: "inspection", bg: "linear-gradient(135deg,#fdf3e6,#fae7cd)", color: "#d48806" }
      ],
      quickEntries: [
        { label: "智能工作台", desc: "AI 助手 · 运营问答", icon: "robot", bg: "linear-gradient(135deg,#e8f1fc,#d4e5f8)", color: "#2d6db5", paths: ["/agent/workspace"] },
        { label: "停车业务", desc: "车位 · 停车 · 流程", icon: "car", bg: "linear-gradient(135deg,#e6f7f0,#d0f0e0)", color: "#22a06b", paths: ["/parking/parkingSpot", "/parking/bpmnInfo"] },
        { label: "设备监控", desc: "运营 · 巡检 · 告警", icon: "camera", bg: "linear-gradient(135deg,#fdf3e6,#fae7cd)", color: "#d48806", paths: ["/monitor/operations-daily", "/monitor/agent"] },
        { label: "系统管理", desc: "用户 · 角色 · 菜单", icon: "system", bg: "linear-gradient(135deg,#f1eefd,#e5dffa)", color: "#7c5cd6", paths: ["/system/user", "/system/role", "/system/menu"] }
      ],
      overviewList: [
        { label: "车位使用率", value: "82%", percent: 82, color: "#2d6db5" },
        { label: "道闸设备在线", value: "95%", percent: 95, color: "#22a06b" },
        { label: "今日营收目标", value: "68%", percent: 68, color: "#d48806" },
        { label: "巡检任务进度", value: "74%", percent: 74, color: "#e0483e" }
      ],
      todoList: [
        { title: "3 条告警待处理", time: "刚刚", color: "#e0483e" },
        { title: "2 项停车位预约待确认", time: "10 分钟前", color: "#d48806" },
        { title: "设备月度巡检计划待下发", time: "1 小时前", color: "#2d6db5" }
      ],
      nickName: ""
    }
  },
  computed: {
    greeting() {
      const hour = new Date().getHours()
      if (hour < 6) return "夜深了"
      if (hour < 9) return "早上好"
      if (hour < 12) return "上午好"
      if (hour < 14) return "中午好"
      if (hour < 18) return "下午好"
      return "晚上好"
    },
    todayText() {
      const now = new Date()
      const week = ["日", "一", "二", "三", "四", "五", "六"]
      const pad = n => String(n).padStart(2, "0")
      return `${now.getFullYear()} 年 ${pad(now.getMonth() + 1)} 月 ${pad(now.getDate())} 日 星期${week[now.getDay()]}`
    }
  },
  created() {
    this.nickName = this.$store.getters.nickName || "管理员"
  },
  methods: {
    goWorkspace() {
      this.$router.push("/agent/workspace").catch(() => {})
    },
    handleQuick(entry) {
      const target = (entry.paths || []).find(path => {
        const resolved = this.$router.resolve(path).route
        return resolved.path === path && resolved.matched.length > 0
      })
      if (target) return this.$router.push(target).catch(() => {})
      this.$modal.msgWarning(`当前账号没有可访问的${entry.label}页面`)
    }
  }
}
</script>

<style lang="scss" scoped>
.dashboard-container {
  padding: 20px;
  max-width: 1440px;
  margin: 0 auto;
}

/* 欢迎横幅 */
.welcome-banner {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 28px 32px;
  border-radius: 12px;
  background: linear-gradient(120deg, #0e1e3d 0%, #16336b 55%, #2d6db5 100%);
  box-shadow: 0 8px 28px rgba(14, 30, 61, .28);
  overflow: hidden;
  color: #fff;

  .banner-glow {
    position: absolute;
    border-radius: 50%;
    pointer-events: none;

    &--1 {
      top: -80px;
      right: 10%;
      width: 240px;
      height: 240px;
      background: radial-gradient(circle, rgba(120, 180, 255, .25) 0%, transparent 70%);
    }

    &--2 {
      bottom: -100px;
      left: 30%;
      width: 300px;
      height: 300px;
      background: radial-gradient(circle, rgba(255, 255, 255, .08) 0%, transparent 70%);
    }
  }

  .banner-left {
    position: relative;
    z-index: 1;

    .banner-title {
      margin: 0 0 8px 0;
      font-size: 24px;
      font-weight: 700;
      letter-spacing: 1px;
    }

    .banner-subtitle {
      margin: 0;
      font-size: 13px;
      opacity: .75;
      letter-spacing: 1px;
    }
  }

  .banner-right {
    position: relative;
    z-index: 1;

    .banner-btn {
      border: none;
      background: rgba(255, 255, 255, .16);
      color: #fff;
      backdrop-filter: blur(4px);
      font-weight: 500;

      &:hover {
        background: rgba(255, 255, 255, .26);
        color: #fff;
      }

      .btn-icon {
        margin-right: 6px;
        width: 16px;
        height: 16px;
      }
    }
  }
}

/* 统计卡片 */
.stat-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 16px;
  margin-top: 20px;
}

.stat-card {
  display: flex;
  align-items: center;
  background: #fff;
  border: 1px solid #e6ebf3;
  border-radius: 10px;
  padding: 20px;
  box-shadow: 0 1px 4px rgba(15, 30, 61, .04);
  transition: transform .25s, box-shadow .25s;
  position: relative;

  &:hover {
    transform: translateY(-3px);
    box-shadow: 0 10px 26px rgba(15, 30, 61, .10);
  }

  .stat-icon {
    width: 52px;
    height: 52px;
    border-radius: 12px;
    display: flex;
    align-items: center;
    justify-content: center;
    flex-shrink: 0;
    margin-right: 16px;

    .svg-icon {
      width: 26px;
      height: 26px;
    }
  }

  .stat-info {
    min-width: 0;

    .stat-value {
      font-size: 26px;
      font-weight: 700;
      color: #25355a;
      line-height: 1.2;
    }

    .stat-label {
      margin-top: 4px;
      font-size: 13px;
      color: #8a94a6;
    }
  }

  .stat-trend {
    position: absolute;
    top: 14px;
    right: 16px;
    font-size: 11px;
  }
}

/* 区块标题 */
.section-title {
  display: flex;
  align-items: baseline;
  gap: 10px;
  margin: 28px 0 14px 0;

  span {
    font-size: 16px;
    font-weight: 700;
    color: #25355a;
  }

  em {
    font-style: normal;
    font-size: 11px;
    letter-spacing: 2px;
    color: #b6c2d6;
  }
}

/* 快捷入口 */
.quick-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 16px;
}

.quick-card {
  background: #fff;
  border: 1px solid #e6ebf3;
  border-radius: 10px;
  padding: 22px 20px;
  cursor: pointer;
  transition: transform .25s, box-shadow .25s, border-color .25s;

  &:hover {
    transform: translateY(-3px);
    box-shadow: 0 10px 26px rgba(15, 30, 61, .10);
    border-color: #c3d2e8;
  }

  .quick-icon {
    width: 46px;
    height: 46px;
    border-radius: 10px;
    display: flex;
    align-items: center;
    justify-content: center;
    margin-bottom: 14px;

    .svg-icon {
      width: 24px;
      height: 24px;
    }
  }

  .quick-label {
    font-size: 15px;
    font-weight: 600;
    color: #25355a;
  }

  .quick-desc {
    margin-top: 4px;
    font-size: 12px;
    color: #8a94a6;
  }
}

/* 底部面板 */
.bottom-grid {
  display: grid;
  grid-template-columns: 1.4fr 1fr;
  gap: 16px;
  margin-top: 20px;
}

.panel-card {
  border-radius: 10px;
  border: 1px solid #e6ebf3;

  .panel-header {
    display: flex;
    align-items: center;

    .panel-title {
      font-size: 14px;
      font-weight: 600;
      color: #25355a;

      i {
        color: #2d6db5;
        margin-right: 6px;
      }
    }
  }
}

.overview-list {
  padding: 4px 0;

  .overview-item {
    display: flex;
    align-items: center;
    gap: 12px;
    padding: 10px 0;

    .overview-label {
      width: 110px;
      flex-shrink: 0;
      font-size: 13px;
      color: #5a6a8a;
    }

    .overview-bar {
      flex: 1;
      height: 8px;
      background: #eef2f8;
      border-radius: 4px;
      overflow: hidden;

      .overview-bar-inner {
        height: 100%;
        border-radius: 4px;
        transition: width .6s ease;
      }
    }

    .overview-value {
      width: 48px;
      text-align: right;
      font-size: 13px;
      font-weight: 600;
      color: #33415c;
    }
  }
}

.todo-list {
  padding: 4px 0;

  .todo-item {
    display: flex;
    align-items: center;
    padding: 12px 0;
    border-bottom: 1px dashed #eef2f8;

    &:last-of-type {
      border-bottom: none;
    }

    .todo-dot {
      width: 8px;
      height: 8px;
      border-radius: 50%;
      flex-shrink: 0;
      margin-right: 10px;
    }

    .todo-title {
      flex: 1;
      min-width: 0;
      font-size: 13px;
      color: #33415c;
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: nowrap;
    }

    .todo-time {
      font-size: 12px;
      color: #b6c2d6;
      flex-shrink: 0;
    }
  }

  .todo-empty {
    padding: 10px 0;
  }
}

.dashboard-note {
  margin-top: 16px;
  text-align: center;
  font-size: 12px;
  color: #b6c2d6;
}

/* 响应式 */
@media (max-width: 1200px) {
  .stat-grid,
  .quick-grid {
    grid-template-columns: repeat(2, 1fr);
  }

  .bottom-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 768px) {
  .stat-grid,
  .quick-grid {
    grid-template-columns: 1fr;
  }

  .welcome-banner {
    flex-direction: column;
    align-items: flex-start;
    gap: 16px;
  }
}
</style>
