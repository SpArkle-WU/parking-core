<template>
  <div
    ref="shell"
    class="mascot-shell"
    :class="{ dragging, hidden, 'workspace-mode': workspaceMode }"
    :style="positionStyle"
    @mouseenter="showTip"
    @mouseleave="hideTipLater"
  >
    <button v-if="hidden" class="mascot-restore" type="button" title="显示泊巡小助手" aria-label="显示泊巡小助手" @click="showMascot">
      <i class="el-icon-chat-dot-round" />
    </button>
    <transition v-else name="mascot-tip">
      <div v-if="tipVisible" class="mascot-tip" :class="tipPositionClass" role="status">{{ phrases[phraseIndex] }}</div>
    </transition>
    <button
      v-if="!hidden"
      class="mascot-button"
      type="button"
      title="拖动泊巡小助手，点击进入智能工作台"
      aria-label="拖动泊巡小助手，点击进入智能工作台"
      @mousedown="startDrag"
      @click="handleClick"
      @dblclick.stop="resetPosition"
    >
      <svg viewBox="0 0 72 82" class="mascot-svg" aria-hidden="true">
        <g class="antenna">
          <path d="M36 13V7" />
          <circle cx="36" cy="5" r="3" />
        </g>
        <g class="mascot-robot">
          <rect x="13" y="15" width="46" height="38" rx="13" class="robot-head" />
          <rect x="18" y="21" width="36" height="24" rx="9" class="robot-face" />
          <g class="robot-eyes">
            <circle cx="29" cy="33" r="3" />
            <circle cx="43" cy="33" r="3" />
          </g>
          <path d="M31 40c3 2 7 2 10 0" class="robot-smile" />
          <rect x="24" y="52" width="24" height="18" rx="8" class="robot-body" />
          <path d="M24 58l-8 5" class="robot-arm robot-arm-left" />
          <path d="M48 58l8-7" class="robot-arm robot-arm-right" />
          <path d="M30 69v6M42 69v6" class="robot-leg" />
          <circle cx="36" cy="60" r="2.5" class="robot-status" />
        </g>
      </svg>
      <span class="mascot-shadow" />
    </button>
    <div v-if="!hidden" class="mascot-tools">
      <button type="button" title="恢复默认位置" aria-label="恢复默认位置" @mousedown.stop @click.stop="resetPosition"><i class="el-icon-refresh-left" /></button>
      <button type="button" title="暂时隐藏" aria-label="暂时隐藏" @mousedown.stop @click.stop="hideMascot"><i class="el-icon-minus" /></button>
    </div>
  </div>
</template>

<script>
const POSITION_KEY = 'parkops-mascot-position'
const HIDDEN_KEY = 'parkops-mascot-hidden'
const MASCOT_WIDTH = 116
const MASCOT_HEIGHT = 138
const VIEWPORT_GAP = 10
const MENU_GAP = 12

export default {
  name: 'Mascot',
  data() {
    return {
      phrases: [
        '你好，我是泊巡小助手',
        '需要查询车位或设备吗？',
        '发现告警后记得及时复核',
        '点击我进入智能工作台'
      ],
      phraseIndex: 0,
      tipVisible: false,
      phraseTimer: null,
      hideTimer: null,
      position: null,
      dragging: false,
      dragMoved: false,
      suppressClick: false,
      dragStart: null,
      clickTimer: null,
      hidden: false
    }
  },
  computed: {
    workspaceMode() {
      return this.$route && this.$route.path === '/agent/workspace'
    },
    positionStyle() {
      if (!this.position || this.hidden) return null
      return {
        left: `${this.position.left}px`,
        top: `${this.position.top}px`,
        right: 'auto',
        bottom: 'auto'
      }
    },
    tipPositionClass() {
      return this.position && this.position.left < 250 ? 'mascot-tip--right' : ''
    }
  },
  mounted() {
    this.hidden = localStorage.getItem(HIDDEN_KEY) === 'true'
    this.restorePosition()
    window.addEventListener('resize', this.keepInViewport)
    window.addEventListener('blur', this.endDrag)
    this.hideTimer = setTimeout(() => this.showTip(), 900)
    this.phraseTimer = setInterval(() => {
      this.nextPhrase()
      this.tipVisible = true
      this.hideTipLater(3200)
    }, 14000)
  },
  beforeDestroy() {
    clearInterval(this.phraseTimer)
    clearTimeout(this.hideTimer)
    clearTimeout(this.clickTimer)
    window.removeEventListener('resize', this.keepInViewport)
    window.removeEventListener('blur', this.endDrag)
    this.removeDragListeners()
  },
  methods: {
    nextPhrase() {
      this.phraseIndex = (this.phraseIndex + 1) % this.phrases.length
    },
    showTip() {
      clearTimeout(this.hideTimer)
      this.tipVisible = true
    },
    hideTipLater(delay = 2200) {
      clearTimeout(this.hideTimer)
      this.hideTimer = setTimeout(() => { this.tipVisible = false }, delay)
    },
    startDrag(event) {
      if (event.button !== 0) return
      const rect = this.$refs.shell.getBoundingClientRect()
      this.dragStart = {
        mouseX: event.clientX,
        mouseY: event.clientY,
        offsetX: event.clientX - rect.left,
        offsetY: event.clientY - rect.top
      }
      this.dragMoved = false
      document.addEventListener('mousemove', this.drag)
      document.addEventListener('mouseup', this.endDrag)
    },
    drag(event) {
      if (!this.dragStart) return
      const distance = Math.hypot(event.clientX - this.dragStart.mouseX, event.clientY - this.dragStart.mouseY)
      if (!this.dragging && distance < 5) return
      this.dragging = true
      this.dragMoved = true
      this.position = this.clampPosition(
        event.clientX - this.dragStart.offsetX,
        event.clientY - this.dragStart.offsetY
      )
      event.preventDefault()
    },
    endDrag() {
      if (this.dragMoved) {
        this.suppressClick = true
        this.snapToEdge()
        this.savePosition()
        setTimeout(() => { this.suppressClick = false }, 0)
      }
      this.dragging = false
      this.dragStart = null
      this.removeDragListeners()
    },
    removeDragListeners() {
      document.removeEventListener('mousemove', this.drag)
      document.removeEventListener('mouseup', this.endDrag)
    },
    clampPosition(left, top) {
      const minLeft = this.leftSafeOffset()
      return {
        left: Math.min(Math.max(minLeft, left), Math.max(minLeft, window.innerWidth - MASCOT_WIDTH - VIEWPORT_GAP)),
        top: Math.min(Math.max(VIEWPORT_GAP, top), Math.max(VIEWPORT_GAP, window.innerHeight - MASCOT_HEIGHT - VIEWPORT_GAP))
      }
    },
    leftSafeOffset() {
      if (window.innerWidth <= 920) return VIEWPORT_GAP
      const menu = document.querySelector('.sidebar-container')
      if (!menu) return VIEWPORT_GAP
      const rect = menu.getBoundingClientRect()
      if (rect.width <= 0 || rect.right <= 0) return VIEWPORT_GAP
      return Math.min(rect.right + MENU_GAP, window.innerWidth - MASCOT_WIDTH - VIEWPORT_GAP)
    },
    snapToEdge() {
      if (!this.position) return
      const left = this.position.left
      const right = window.innerWidth - left - MASCOT_WIDTH
      const leftEdge = this.leftSafeOffset()
      this.position = this.clampPosition(left <= right ? leftEdge : window.innerWidth - MASCOT_WIDTH - VIEWPORT_GAP, this.position.top)
    },
    keepInViewport() {
      if (!this.position) return
      this.position = this.clampPosition(this.position.left, this.position.top)
      this.savePosition()
    },
    restorePosition() {
      try {
        const saved = JSON.parse(localStorage.getItem(POSITION_KEY))
        if (saved && Number.isFinite(saved.left) && Number.isFinite(saved.top)) {
          this.position = this.clampPosition(saved.left, saved.top)
        }
      } catch (ignored) {}
    },
    savePosition() {
      if (!this.position) return
      try {
        localStorage.setItem(POSITION_KEY, JSON.stringify(this.position))
      } catch (ignored) {}
    },
    resetPosition() {
      clearTimeout(this.clickTimer)
      this.position = null
      this.dragMoved = false
      localStorage.removeItem(POSITION_KEY)
      this.phraseIndex = 0
      this.showTip()
      this.hideTipLater(2200)
    },
    hideMascot() {
      clearTimeout(this.clickTimer)
      this.hidden = true
      this.tipVisible = false
      localStorage.setItem(HIDDEN_KEY, 'true')
    },
    showMascot() {
      this.hidden = false
      localStorage.removeItem(HIDDEN_KEY)
      this.showTip()
      this.hideTipLater(2200)
    },
    handleClick() {
      if (this.suppressClick) return
      clearTimeout(this.clickTimer)
      this.clickTimer = setTimeout(() => {
        this.nextPhrase()
        this.showTip()
        this.hideTipLater(2600)
        if (this.$route.path !== '/agent/workspace') {
          this.$router.push('/agent/workspace').catch(() => {})
        }
      }, 220)
    }
  }
}
</script>

<style lang="scss" scoped>
.mascot-shell {
  position: fixed;
  right: 22px;
  bottom: 20px;
  z-index: 888;
  width: 116px;
  height: 138px;

  &.workspace-mode:not(.hidden):not(.dragging) {
    bottom: 146px;
  }

  &.hidden {
    right: 12px;
    bottom: 18px;
    width: 40px;
    height: 40px;
  }

  &.dragging {
    user-select: none;

    .mascot-button { cursor: grabbing; }
    .mascot-svg, .mascot-shadow, .robot-arm-right { animation-play-state: paused; }
  }
}

.mascot-restore {
  display: grid;
  width: 40px;
  height: 40px;
  place-items: center;
  border: 1px solid #cbd9ea;
  border-radius: 50%;
  background: #fff;
  color: #2d6db5;
  box-shadow: 0 4px 14px rgba(23, 54, 95, .18);
  cursor: pointer;
  font-size: 19px;
}

.mascot-button {
  position: absolute;
  inset: 0;
  width: 116px;
  height: 138px;
  padding: 0;
  border: 0;
  background: transparent;
  cursor: grab;
  -webkit-tap-highlight-color: transparent;
}

.mascot-svg {
  position: relative;
  z-index: 1;
  width: 116px;
  height: 130px;
  overflow: visible;
  animation: mascot-float 3.2s ease-in-out infinite;
}

.robot-head { fill: #2d6db5; stroke: #1a4a8a; stroke-width: 1.5; }
.robot-face { fill: #edf6ff; }
.robot-eyes { fill: #17365f; transform-origin: 36px 33px; animation: mascot-blink 4.6s infinite; }
.robot-smile { fill: none; stroke: #3f6f9f; stroke-width: 1.6; stroke-linecap: round; }
.robot-body { fill: #245f9f; stroke: #1a4a8a; stroke-width: 1.5; }
.robot-status { fill: #55c98b; }
.robot-arm, .robot-leg { fill: none; stroke: #1a4a8a; stroke-width: 4; stroke-linecap: round; }
.robot-arm-right { transform-origin: 48px 58px; animation: mascot-wave 2.8s ease-in-out infinite; }
.antenna { fill: #55c98b; stroke: #1a4a8a; stroke-width: 2; stroke-linecap: round; }

.mascot-shadow {
  position: absolute;
  left: 28px;
  bottom: 2px;
  width: 60px;
  height: 10px;
  border-radius: 50%;
  background: rgba(26, 52, 84, .16);
  animation: mascot-shadow 3.2s ease-in-out infinite;
}

.mascot-tip {
  position: absolute;
  right: calc(100% + 8px);
  bottom: 82px;
  width: max-content;
  max-width: 210px;
  padding: 8px 11px;
  border: 1px solid #dce5f0;
  border-radius: 7px;
  background: #fff;
  color: #34445b;
  box-shadow: 0 5px 18px rgba(23, 54, 95, .14);
  font-size: 12px;
  line-height: 1.5;
  white-space: nowrap;

  &::after {
    content: '';
    position: absolute;
    right: -5px;
    bottom: 10px;
    width: 9px;
    height: 9px;
    border-top: 1px solid #dce5f0;
    border-right: 1px solid #dce5f0;
    background: #fff;
    transform: rotate(45deg);
  }
}

.mascot-tip--right {
  right: auto;
  left: calc(100% + 8px);

  &::after {
    right: auto;
    left: -5px;
    border: 0;
    border-bottom: 1px solid #dce5f0;
    border-left: 1px solid #dce5f0;
  }
}

.mascot-tip-enter-active, .mascot-tip-leave-active { transition: opacity .2s ease, transform .2s ease; }
.mascot-tip-enter, .mascot-tip-leave-to { opacity: 0; transform: translateX(5px); }
.mascot-button:hover .mascot-svg { animation-play-state: paused; transform: translateY(-3px); }
.mascot-button:focus-visible { outline: 3px solid #8eb8e4; outline-offset: 2px; border-radius: 12px; }

.mascot-tools {
  position: absolute;
  top: 4px;
  right: -2px;
  z-index: 3;
  display: flex;
  gap: 3px;
  opacity: 0;
  transform: translateY(4px);
  transition: opacity .18s ease, transform .18s ease;

  button {
    display: grid;
    width: 24px;
    height: 24px;
    place-items: center;
    padding: 0;
    border: 1px solid #d7e1ee;
    border-radius: 50%;
    background: #fff;
    color: #63758c;
    box-shadow: 0 2px 7px rgba(23, 54, 95, .12);
    cursor: pointer;
    font-size: 12px;

    &:hover { border-color: #9bb7d8; color: #2d6db5; }
  }
}

.mascot-shell:hover .mascot-tools,
.mascot-tools:focus-within { opacity: 1; transform: translateY(0); }

@keyframes mascot-float {
  0%, 100% { transform: translateY(0); }
  50% { transform: translateY(-5px); }
}

@keyframes mascot-shadow {
  0%, 100% { opacity: .6; transform: scaleX(1); }
  50% { opacity: .35; transform: scaleX(.78); }
}

@keyframes mascot-blink {
  0%, 91%, 100% { transform: scaleY(1); }
  94%, 97% { transform: scaleY(.12); }
}

@keyframes mascot-wave {
  0%, 60%, 100% { transform: rotate(0); }
  68%, 82% { transform: rotate(-22deg); }
  75%, 90% { transform: rotate(10deg); }
}

@media (prefers-reduced-motion: reduce) {
  .mascot-svg, .mascot-shadow, .robot-eyes, .robot-arm-right { animation: none; }
}

@media (max-width: 600px) {
  .mascot-shell { right: 10px; bottom: 10px; transform: scale(.9); transform-origin: right bottom; }
  .mascot-shell.workspace-mode:not(.hidden):not(.dragging) { bottom: 106px; }
  .mascot-tip { display: none; }
}
</style>
