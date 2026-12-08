<template>
  <div class="agent-workspace">
    <div class="ai-bg-decoration">
      <span class="blob blob-1"></span>
      <span class="blob blob-2"></span>
      <span class="blob blob-3"></span>
    </div>

    <!-- 左侧：历史会话 -->
    <aside class="history-panel" :class="{ 'mobile-open': historyDrawerOpen }">
      <div class="panel-heading">
        <span>历史会话 <small>{{ historyItems.length }}</small></span>
        <div class="panel-heading-actions">
          <button class="icon-button" type="button" title="清空历史会话" :disabled="!historyItems.length" @click="clearHistory">
            <i class="el-icon-delete" />
          </button>
          <button class="icon-button panel-close" type="button" title="关闭历史会话" @click="historyDrawerOpen = false">
            <i class="el-icon-close" />
          </button>
        </div>
      </div>

      <button class="new-question" type="button" @click="startNewQuestion">
        <i class="el-icon-edit-outline" />新建问答
      </button>

      <label class="history-search">
        <i class="el-icon-search" />
        <input v-model.trim="historyQuery" type="search" placeholder="搜索会话" aria-label="搜索历史会话">
        <button v-if="historyQuery" type="button" title="清空搜索" @click="historyQuery = ''"><i class="el-icon-close" /></button>
      </label>

      <div v-if="groupedHistoryItems.length" class="history-list">
        <section v-for="group in groupedHistoryItems" :key="group.label" class="history-group">
          <h3>{{ group.label }}</h3>
          <article
            v-for="item in group.items"
            :key="item.id"
            class="history-session"
            :class="{ active: item.id === activeHistoryId }"
          >
            <div class="history-session-row">
              <button class="history-session-main" type="button" @click="restoreHistory(item)">
                <span class="history-title">{{ item.title }}</span>
                <span class="history-meta">
                  {{ item.questionCount }} 条问答 · {{ formatHistoryTime(item.updatedAt || item.createdAt) }}
                  <i v-if="summarizingSessions[item.sessionId]" class="el-icon-loading" title="正在生成会话概括" />
                  <i v-else-if="summaryErrors[item.sessionId]" class="el-icon-warning-outline summary-error" title="会话概括生成失败" />
                </span>
              </button>
              <button class="history-action" type="button" title="重命名会话" @click="renameHistory(item)"><i class="el-icon-edit-outline" /></button>
              <button class="history-action history-action--danger" type="button" title="删除会话" @click="deleteHistory(item)"><i class="el-icon-delete" /></button>
              <button class="history-expand" type="button" :title="item.expanded ? '收起会话' : '展开会话'" @click="toggleHistory(item)">
                <i :class="item.expanded ? 'el-icon-arrow-up' : 'el-icon-arrow-down'" />
              </button>
            </div>
            <div v-show="item.expanded" class="history-details">
              <p v-if="item.summary">{{ item.summary }}</p>
              <button v-if="summaryErrors[item.sessionId]" class="summary-retry" type="button" @click="refreshSessionSummary(item)">
                <i class="el-icon-refresh-right" />重新生成概括
              </button>
              <ol>
                <li v-for="(question, index) in sessionQuestions(item)" :key="index">{{ question }}</li>
              </ol>
            </div>
          </article>
        </section>
      </div>
      <div v-else class="history-empty">
        <svg-icon icon-class="message" class="empty-icon" />
        <span>{{ historyQuery ? '没有匹配的会话' : '暂无问答记录' }}</span>
      </div>
    </aside>

    <!-- 中部：对话区 -->
    <section class="conversation" aria-label="智能工作台对话区">
      <header class="conversation-header">
        <div class="heading-title">
          <span class="heading-mark"><svg-icon icon-class="robot" class="mark-icon" /></span>
          <div>
            <h1>泊巡智能工作台</h1>
            <p>运营数据查询助手</p>
          </div>
        </div>
        <div class="header-actions">
          <div class="mobile-panel-actions">
            <button class="history-drawer-trigger" type="button" title="历史会话" @click="historyDrawerOpen = true"><i class="el-icon-chat-line-square" /></button>
            <button class="context-drawer-trigger" type="button" title="当前能力" @click="contextDrawerOpen = true"><i class="el-icon-menu" /></button>
          </div>
          <div class="service-state" :class="stateClass">
            <span class="state-dot" />{{ stateText }}
          </div>
        </div>
      </header>

      <main ref="messages" class="message-list" aria-live="polite">
        <div v-if="messages.length === 0" class="empty-state">
          <div class="welcome-icon"><svg-icon icon-class="robot" class="welcome-icon-svg" /></div>
          <h2>今天需要查询什么？</h2>
          <p>可以查询当前账号有权限的车库、车位、设备和活动告警。</p>
          <div class="suggestion-list">
            <button v-for="item in suggestions" :key="item" type="button" class="suggestion-text" @click="useSuggestion(item)">
              {{ item }}
            </button>
          </div>
        </div>

        <div v-for="message in messages" :key="message.id" class="message-row" :class="message.role">
          <div v-if="message.role === 'assistant'" class="avatar assistant-avatar"><svg-icon icon-class="robot" class="avatar-icon" /></div>
          <div class="message-content">
            <div class="message-meta">
              <span>{{ message.role === 'user' ? '我的问题' : '泊巡助手' }}</span>
              <span v-if="message.agentType" class="agent-tag">{{ agentLabel(message.agentType) }}</span>
              <time>{{ message.time }}</time>
            </div>
            <div class="message-bubble" :class="{ pending: message.pending, failed: message.failed }">
              <div v-if="message.role === 'assistant' && message.parts && message.parts.length" class="task-run">
                <div class="task-run-header">
                  <span><svg-icon icon-class="clipboard-check" class="task-run-icon" />{{ message.parts.length > 1 ? '复合任务执行' : '智能任务执行' }}</span>
                  <span class="task-run-count">{{ completedParts(message) }}/{{ message.parts.length }} 已完成</span>
                </div>
                <div class="task-progress"><span :style="{ width: progressWidth(message) }" /></div>
                <ol class="agent-steps">
                  <li v-for="part in message.parts" :key="part.agentType" class="agent-step" :class="part.status">
                    <span class="step-icon"><i :class="stepIcon(part.status)" /></span>
                    <div class="step-body">
                      <div class="step-heading">
                        <strong>{{ agentLabel(part.agentType) }}</strong>
                        <span>{{ stepStatus(part.status) }}<em v-if="part.durationMs != null"> · {{ formatDuration(part.durationMs) }}</em></span>
                      </div>
                      <p v-if="part.statusMessage" class="step-status">{{ part.statusMessage }}</p>
                      <div v-if="part.content" class="step-content">
                        <p v-for="(line, lineIndex) in contentLines(part.content)" :key="lineIndex" class="step-content-line">
                          <template v-for="(segment, segmentIndex) in line">
                            <strong v-if="segment.kind === 'strong'" :key="segmentIndex">{{ segment.text }}</strong>
                            <span v-else-if="segment.kind === 'citation'" :key="segmentIndex" class="inline-citation">{{ segment.text }}</span>
                            <span v-else :key="segmentIndex">{{ segment.text }}</span>
                          </template>
                        </p>
                      </div>
                    </div>
                  </li>
                </ol>
              </div>
              <template v-else-if="message.content">
                <p v-for="(line, lineIndex) in answerLines(message)" :key="lineIndex" class="answer-line">
                  <template v-for="(segment, segmentIndex) in line">
                    <strong v-if="segment.kind === 'strong'" :key="segmentIndex">{{ segment.text }}</strong>
                    <span v-else-if="segment.kind === 'citation'" :key="segmentIndex" class="inline-citation">{{ segment.text }}</span>
                    <span v-else :key="segmentIndex">{{ segment.text }}</span>
                  </template>
                  <span v-if="message.pending && lineIndex === answerLines(message).length - 1" class="typing-caret" />
                </p>
              </template>
              <span v-else class="typing"><i /><i /><i /></span>
            </div>
            <div v-if="message.role === 'assistant' && !message.pending && !message.failed && responseActions(message).length" class="response-actions">
              <button v-for="action in responseActions(message)" :key="action.type" type="button" @click="handleResponseAction(action)">
                <i :class="action.icon" />{{ action.label }}
              </button>
            </div>
            <div v-if="message.role === 'assistant' && !message.pending && !message.failed && isLastAssistant(message) && followUps.length" class="follow-up-section">
              <div class="follow-up-heading">继续了解</div>
              <div class="follow-up-list">
                <div v-for="suggestion in followUps" :key="suggestion" class="follow-up-item">
                  <button class="follow-up-text" type="button" @click="question = suggestion">{{ suggestion }}</button>
                  <div class="follow-up-actions">
                    <button class="follow-up-action" type="button" title="发送" @click="useSuggestion(suggestion)"><i class="el-icon-position" /></button>
                    <button class="follow-up-action" type="button" title="填入输入框" @click="question = suggestion"><i class="el-icon-edit-outline" /></button>
                  </div>
                </div>
              </div>
            </div>
            <button v-if="message.failed" class="retry-button" type="button" @click="retryLast">
              <i class="el-icon-refresh-right" />重新提问
            </button>
          </div>
          <div v-if="message.role === 'user'" class="avatar user-avatar">{{ userInitial }}</div>
        </div>
      </main>

      <footer class="composer">
        <div v-if="statusMessage" class="run-status"><i class="el-icon-loading" />{{ statusMessage }}<span>{{ elapsedText }}</span></div>
        <form class="question-form" @submit.prevent="send">
          <el-input
            ref="questionInput"
            v-model="question"
            type="textarea"
            :rows="3"
            resize="none"
            maxlength="2000"
            placeholder="输入运营查询，例如：查询我有权限的车库"
            :disabled="sending"
            @keydown.native="handleKeydown"
          />
          <div class="form-footer">
          <div class="form-options">
              <button
                class="analysis-toggle"
                :class="{ active: deepAnalysis }"
                type="button"
                :aria-pressed="String(deepAnalysis)"
                :disabled="sending"
                @click="deepAnalysis = !deepAnalysis"
              >
                <i class="el-icon-magic-stick" />深度分析
              </button>
              <span class="key-hint">Enter 发送 · Shift+Enter 换行</span>
            </div>
            <div class="submit-area">
              <span class="counter">{{ question.length }}/2000</span>
              <el-tooltip :content="sending ? '停止生成' : '发送'" placement="top">
                <el-button
                  class="send-button"
                  :class="{ stop: sending }"
                  :icon="sending ? 'el-icon-video-pause' : 'el-icon-position'"
                  circle
                  :disabled="!sending && !question.trim()"
                  native-type="submit"
                  @click="sending ? stop() : null"
                />
              </el-tooltip>
            </div>
          </div>
        </form>
      </footer>
    </section>

    <!-- 右侧：上下文面板 -->
    <aside class="context-panel" :class="{ 'mobile-open': contextDrawerOpen }">
      <div class="context-section">
        <div class="panel-heading context-heading">
          <h2>智能看板</h2>
        </div>
        <ul class="capability-list">
          <li v-for="capability in resolvedCapabilities" :key="capability.label">
            <button type="button" :disabled="!capability.available" :title="capability.available ? capability.description : '当前账号暂无访问权限'" @click="navigateCapability(capability)">
              <span class="cap-icon" :class="capability.className"><svg-icon :icon-class="capability.icon" /></span>
              <span><strong>{{ capability.label }}</strong><small>{{ capability.available ? capability.description : '暂无权限' }}</small></span>
              <i :class="capability.available ? 'el-icon-arrow-right' : 'el-icon-lock'" />
            </button>
          </li>
        </ul>
      </div>
      <div class="context-section scope-section">
        <h2>数据范围</h2>
        <p>回答仅使用当前账号有权访问的业务数据，结果以查询时刻为准。</p>
      </div>
      <div class="context-section inspection-section">
        <div class="section-heading">
          <h2>巡检工单</h2>
          <el-button type="text" size="mini" @click="inspectionDialog = true">新建草稿</el-button>
        </div>
        <p>先生成草稿并人工确认，确认后才会创建业务工单。</p>
        <div v-if="inspectionDraft" class="draft-summary">
          <span>待确认工单 {{ inspectionDraft.draft.orderNo }}</span>
          <el-button type="success" size="mini" :loading="inspectionConfirming" @click="confirmDraft">确认创建</el-button>
        </div>
        <div v-if="createdInspection" class="draft-summary">
          <span>工单已创建 #{{ createdInspection.orderId || '待查询' }}</span>
          <el-button v-if="createdInspection.orderId" type="primary" size="mini" :loading="inspectionAuditing" @click="submitAudit">发起审批</el-button>
        </div>
      </div>
      <div class="context-section session-section">
        <div>
          <h2>当前会话</h2>
          <p>{{ shortSessionId }}</p>
        </div>
        <el-tooltip content="清空对话" placement="left">
          <el-button icon="el-icon-delete" circle size="mini" :disabled="sending || !messages.length" @click="clearMessages" />
        </el-tooltip>
      </div>
    </aside>

    <button v-if="historyDrawerOpen || contextDrawerOpen" class="panel-backdrop" type="button" aria-label="关闭侧栏" @click="closeDrawers" />

    <el-dialog title="生成巡检工单草稿" :visible.sync="inspectionDialog" width="460px" @closed="resetInspectionForm">
      <el-form ref="inspectionForm" :model="inspectionForm" label-width="86px">
        <el-form-item label="问题描述" required>
          <el-input v-model="inspectionForm.question" type="textarea" :rows="3" maxlength="2000" show-word-limit />
        </el-form-item>
        <el-form-item label="车库 ID" required>
          <el-input-number v-model="inspectionForm.garageId" :min="1" :controls="false" />
        </el-form-item>
        <el-form-item label="设备 ID" required>
          <el-input-number v-model="inspectionForm.deviceId" :min="1" :controls="false" />
        </el-form-item>
        <el-form-item label="巡检类型">
          <el-select v-model="inspectionForm.inspectionType"><el-option label="日常巡检" value="0" /><el-option label="故障巡检" value="1" /></el-select>
        </el-form-item>
        <el-form-item label="优先级">
          <el-select v-model="inspectionForm.priority"><el-option label="普通" value="0" /><el-option label="一般" value="1" /><el-option label="紧急" value="2" /></el-select>
        </el-form-item>
        <el-form-item label="工单描述">
          <el-input v-model="inspectionForm.description" type="textarea" :rows="2" maxlength="500" />
        </el-form-item>
      </el-form>
      <span slot="footer">
        <el-button @click="inspectionDialog = false">取消</el-button>
        <el-button type="primary" :loading="inspectionDrafting" @click="createDraft">生成草稿</el-button>
      </span>
    </el-dialog>
  </div>
</template>

<script>
import { chatAgent, streamAgent, createInspectionDraft, confirmInspectionDraft, submitInspectionAudit, generateSessionSummary, getSessionHistory, listSessionHistory, deleteSessionHistory, renameSessionHistory } from '@/api/agent'

const SESSION_KEY = 'parkops-agent-session'
const HISTORY_KEY = 'parkops-agent-history'
const MAX_HISTORY_SESSIONS = 30
const SUMMARY_DELAY_MS = 3500

function createSessionId() {
  return `web_${Date.now().toString(36)}_${Math.random().toString(36).slice(2, 10)}`
}

function currentTime() {
  return new Date().toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' })
}

const FOLLOW_STOP_WORDS = ['请问', '告诉我', '帮我', '我想', '想要', '有没有', '有哪些', '有什么', '什么时候', '怎么样', '怎么', '如何', '哪些', '什么', '怎样', '哪里', '多久', '多少', '是否', '能否', '可以', '适合', '应该', '需要', '安排', '查询', '查看', '统计', '了解', '推荐', '介绍', '停车', '一下', '的', '了', '吗', '呢', '吧', '请']
const PUNCTUATION_PATTERN = /[，。！？?、；;：:（）()【】\[\]"“”‘’'、,.!]/g

function buildFollowUps(question) {
  const stopPattern = new RegExp(FOLLOW_STOP_WORDS.join('|'), 'g')
  const keyword = question.replace(PUNCTUATION_PATTERN, ' ').replace(stopPattern, ' ').replace(/\s+/g, ' ').trim().slice(0, 24) || '当前业务'
  return [
    `${keyword}的详细数据是怎样的？`,
    `${keyword}最近有没有异常情况？`,
    `${keyword}有哪些优化建议？`
  ]
}

function splitAnswerLine(line) {
  const tokenPattern = /\*\*([^*]+)\*\*|\[来源:\s*([^\]]+)\]/g
  const segments = []
  let cursor = 0
  let match
  while ((match = tokenPattern.exec(line)) !== null) {
    const start = match.index
    if (start > cursor) {
      segments.push({ kind: 'text', text: line.slice(cursor, start) })
    }
    if (match[1]) {
      segments.push({ kind: 'strong', text: match[1] })
    } else if (match[2]) {
      segments.push({ kind: 'citation', text: `来源: ${match[2].trim()}` })
    }
    cursor = start + match[0].length
  }
  if (cursor < line.length) {
    segments.push({ kind: 'text', text: line.slice(cursor) })
  }
  return segments.length ? segments : [{ kind: 'text', text: '' }]
}

export default {
  name: 'AgentWorkspace',
  data() {
    return {
      question: '',
      deepAnalysis: false,
      messages: [],
      sending: false,
      connected: true,
      statusMessage: '',
      abortController: null,
      lastQuestion: '',
      sessionId: '',
      historyItems: [],
      activeHistoryId: '',
      summarizingSessions: {},
      summaryErrors: {},
      summaryVersions: {},
      summaryTimers: {},
      historyQuery: '',
      historyDrawerOpen: false,
      contextDrawerOpen: false,
      elapsedSeconds: 0,
      elapsedTimer: null,
      requestStartedAt: 0,
      requestCancelled: false,
      suggestions: [
        '查询我有权限的车库',
        '查询我有权限的车库及空闲车位',
        '查询我有权限的车库设备状态',
        '查询我有权限的车库活动告警'
      ],
      capabilities: [
        { label: '智能体运行监控', description: '查看调用、耗时与异常', icon: 'robot', className: 'cap-icon--blue', paths: ['/monitor/agent'] },
        { label: '智能体配置', description: '管理模型参数与 Prompt', icon: 'system', className: 'cap-icon--green', paths: ['/monitor/agentConfig', '/monitor/agent-config'] },
        { label: 'Agent评测中心', description: '执行用例并查看结果', icon: 'clipboard-check', className: 'cap-icon--orange', paths: ['/monitor/agentEvaluation', '/monitor/agent-evaluation'] },
        { label: '智慧运营中心', description: '查看告警与运营日报', icon: 'chart', className: 'cap-icon--red', paths: ['/monitor/operations-daily'] }
      ],
      inspectionDialog: false,
      inspectionDrafting: false,
      inspectionConfirming: false,
      inspectionAuditing: false,
      inspectionDraft: null,
      createdInspection: null,
      inspectionForm: {
        question: '', garageId: 1, deviceId: 1, inspectionType: '0', priority: '1', description: ''
      }
    }
  },
  computed: {
    userInitial() {
      const name = this.$store.getters.name || '我'
      return name.slice(0, 1).toUpperCase()
    },
    stateText() {
      if (this.sending) return '处理中'
      return this.connected ? '服务就绪' : '连接异常'
    },
    stateClass() {
      return { active: this.connected && !this.sending, busy: this.sending, error: !this.connected }
    },
    shortSessionId() {
      return this.sessionId ? this.sessionId.slice(-12) : '--'
    },
    elapsedText() {
      return this.elapsedSeconds < 60 ? `${this.elapsedSeconds} 秒` : `${Math.floor(this.elapsedSeconds / 60)} 分 ${this.elapsedSeconds % 60} 秒`
    },
    resolvedCapabilities() {
      return this.capabilities.map(capability => {
        const target = this.resolveCapabilityPath(capability.paths)
        return { ...capability, target, available: Boolean(target) }
      })
    },
    groupedHistoryItems() {
      const query = this.historyQuery.toLowerCase()
      const filtered = this.historyItems.filter(item => {
        if (!query) return true
        const questions = this.sessionQuestions(item).join(' ')
        return `${item.title} ${item.summary || ''} ${questions}`.toLowerCase().includes(query)
      })
      const now = new Date()
      const todayStart = new Date(now.getFullYear(), now.getMonth(), now.getDate()).getTime()
      const weekStart = todayStart - 6 * 24 * 60 * 60 * 1000
      const groups = [
        { label: '今天', items: [] },
        { label: '最近 7 天', items: [] },
        { label: '更早', items: [] }
      ]
      filtered.forEach(item => {
        const time = item.updatedAt || item.createdAt || 0
        if (time >= todayStart) groups[0].items.push(item)
        else if (time >= weekStart) groups[1].items.push(item)
        else groups[2].items.push(item)
      })
      return groups.filter(group => group.items.length)
    },
    followUps() {
      const last = this.messages[this.messages.length - 1]
      if (!last || last.role !== 'assistant' || last.pending || last.failed || !this.lastQuestion) return []
      return buildFollowUps(this.lastQuestion)
    }
  },
  created() {
    this.sessionId = sessionStorage.getItem(SESSION_KEY) || createSessionId()
    sessionStorage.setItem(SESSION_KEY, this.sessionId)
    this.loadHistory()
    this.loadServerHistory()
    const current = this.historyItems.find(item => item.sessionId === this.sessionId)
    if (current) this.restoreHistory(current)
  },
  beforeDestroy() {
    this.stop()
    Object.values(this.summaryTimers).forEach(timer => clearTimeout(timer))
    this.stopElapsedTimer()
  },
  methods: {
    /* ---------- 历史问答 ---------- */
    historyStorageKey() {
      return `${HISTORY_KEY}:${this.$store.getters.id || 'current'}`
    },
    loadHistory() {
      try {
        const storageKey = this.historyStorageKey()
        const stored = localStorage.getItem(storageKey) || localStorage.getItem(HISTORY_KEY) || sessionStorage.getItem(HISTORY_KEY)
        const parsed = stored ? JSON.parse(stored) : []
        if (Array.isArray(parsed)) {
          this.historyItems = parsed.filter(item => item && Array.isArray(item.messages)).map((item, index) => {
            const questions = item.messages.filter(message => message.role === 'user' && message.content)
            const firstQuestion = questions[0] ? questions[0].content : (item.question || '未命名会话')
            const sessionId = item.sessionId || item.id || `legacy_${index}_${Date.now()}`
            return {
              id: sessionId,
              sessionId,
              title: item.title || firstQuestion,
              summary: item.summary || '',
              customTitle: Boolean(item.customTitle),
              questionCount: questions.length,
              createdAt: item.createdAt || Date.now(),
              updatedAt: item.updatedAt || item.createdAt || Date.now(),
              messages: item.messages,
              expanded: false
            }
          }).slice(0, MAX_HISTORY_SESSIONS)
          this.persistHistory()
          localStorage.removeItem(HISTORY_KEY)
          sessionStorage.removeItem(HISTORY_KEY)
        }
      } catch (error) {
        localStorage.removeItem(this.historyStorageKey())
      }
    },
    async loadServerHistory() {
      try {
        const all = await listSessionHistory()
        if (Array.isArray(all)) {
          all.forEach(item => {
            if (!item || !item.sessionId || !Array.isArray(item.messages) || !item.messages.length) return
            const questions = item.messages.filter(message => message.role === 'user' && message.content)
            const existing = this.historyItems.find(history => history.sessionId === item.sessionId)
            const record = {
              id: item.sessionId,
              sessionId: item.sessionId,
              title: item.title || (existing ? existing.title : (questions[0] ? questions[0].content : '未命名会话')),
              summary: item.summary || (existing ? existing.summary : ''),
              customTitle: item.customTitle != null ? Boolean(item.customTitle) : (existing ? Boolean(existing.customTitle) : false),
              questionCount: questions.length,
              createdAt: existing ? existing.createdAt : Date.now(),
              updatedAt: Date.now(),
              messages: item.messages.map((message, index) => ({ id: `server-${item.sessionId}-${index}`, role: message.role, content: message.content, time: message.createdAt || '' })),
              expanded: existing ? existing.expanded : false
            }
            this.historyItems = [record, ...this.historyItems.filter(history => history.sessionId !== item.sessionId)].slice(0, MAX_HISTORY_SESSIONS)
          })
          this.persistHistory()
        }
        const result = await getSessionHistory(this.sessionId)
        if (!result || !Array.isArray(result.messages) || !result.messages.length) return
        const messages = result.messages
          .filter(message => message && message.content)
          .map((message, index) => ({
            id: `server-${this.sessionId}-${index}`,
            role: message.role,
            content: message.content,
            time: message.createdAt ? new Date(message.createdAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }) : '',
            pending: false,
            failed: message.status === 'failed' || message.status === 'cancelled'
          }))
        if (!messages.length || this.messages.length) return
        this.messages = messages
        const questions = messages.filter(message => message.role === 'user')
        this.lastQuestion = questions.length ? questions[questions.length - 1].content : ''
        this.saveHistory()
        this.scrollToBottom()
      } catch (error) {
        // 本地历史仍可用，服务端会话暂时不可用时不阻塞工作台。
      }
    },
    saveHistory() {
      if (!this.lastQuestion) return
      const now = Date.now()
      const existing = this.historyItems.find(item => item.sessionId === this.sessionId)
      const questions = this.messages.filter(message => message.role === 'user' && message.content)
      const item = {
        id: this.sessionId,
        sessionId: this.sessionId,
        title: existing ? existing.title : (questions[0] ? questions[0].content : this.lastQuestion),
        summary: existing ? existing.summary : '',
        customTitle: existing ? Boolean(existing.customTitle) : false,
        questionCount: questions.length,
        createdAt: existing ? existing.createdAt : now,
        updatedAt: now,
        messages: JSON.parse(JSON.stringify(this.messages)),
        expanded: existing ? existing.expanded : false
      }
      this.historyItems = [item, ...this.historyItems.filter(history => history.sessionId !== this.sessionId)].slice(0, MAX_HISTORY_SESSIONS)
      this.activeHistoryId = item.id
      this.persistHistory()
      return item
    },
    persistHistory() {
      try {
        const stored = this.historyItems.map(({ expanded, ...item }) => item)
        localStorage.setItem(this.historyStorageKey(), JSON.stringify(stored))
      } catch (error) {
        // 当前会话仍可正常使用，仅在浏览器存储不可用时跳过
      }
    },
    restoreHistory(item) {
      this.stop()
      this.sessionId = item.sessionId
      sessionStorage.setItem(SESSION_KEY, this.sessionId)
      this.messages = JSON.parse(JSON.stringify(item.messages || []))
      const questions = this.messages.filter(message => message.role === 'user')
      this.lastQuestion = questions.length ? questions[questions.length - 1].content : ''
      this.activeHistoryId = item.id
      this.historyDrawerOpen = false
      this.scrollToBottom()
    },
    startNewQuestion() {
      this.stop()
      this.messages = []
      this.lastQuestion = ''
      this.sessionId = createSessionId()
      sessionStorage.setItem(SESSION_KEY, this.sessionId)
      this.activeHistoryId = this.sessionId
      this.closeDrawers()
      this.scrollToBottom()
      this.$nextTick(() => {
        const input = this.$refs.questionInput
        if (input && input.focus) input.focus()
      })
    },
    async clearHistory() {
      try {
        await this.$confirm('将清空本浏览器保存的全部历史会话，是否继续？', '清空历史会话', { type: 'warning' })
        Object.values(this.summaryTimers).forEach(timer => clearTimeout(timer))
        this.summaryTimers = {}
        const sessions = this.historyItems.slice()
        this.historyItems = []
        this.activeHistoryId = ''
        localStorage.removeItem(this.historyStorageKey())
        localStorage.removeItem(HISTORY_KEY)
        sessionStorage.removeItem(HISTORY_KEY)
        await Promise.allSettled(sessions.map(item => deleteSessionHistory(item.sessionId)))
        this.startNewQuestion()
      } catch (error) {
        // 用户取消操作。
      }
    },
    async renameHistory(item) {
      try {
        const result = await this.$prompt('输入新的会话名称', '重命名会话', {
          inputValue: item.title,
          inputPattern: /\S/,
          inputErrorMessage: '会话名称不能为空',
          inputValidator: value => String(value || '').trim().length <= 30 || '会话名称不能超过 30 个字符'
        })
        await renameSessionHistory(item.sessionId, result.value.trim())
        this.$set(item, 'title', result.value.trim())
        this.$set(item, 'customTitle', true)
        this.persistHistory()
      } catch (error) {
        // 用户取消操作。
      }
    },
    async deleteHistory(item) {
      try {
        await this.$confirm(`确定删除会话“${item.title}”吗？`, '删除会话', { type: 'warning' })
        clearTimeout(this.summaryTimers[item.sessionId])
        this.$delete(this.summaryTimers, item.sessionId)
        this.historyItems = this.historyItems.filter(history => history.sessionId !== item.sessionId)
        await deleteSessionHistory(item.sessionId)
        if (this.activeHistoryId === item.id) this.startNewQuestion()
        this.persistHistory()
      } catch (error) {
        // 用户取消操作。
      }
    },
    toggleHistory(item) {
      this.$set(item, 'expanded', !item.expanded)
    },
    sessionQuestions(item) {
      return (item.messages || []).filter(message => message.role === 'user' && message.content)
        .map(message => message.content)
    },
    buildSummaryConversation(messages) {
      let transcript = ''
      for (const message of messages || []) {
        if (!message.content) continue
        const role = message.role === 'user' ? '用户' : '助手'
        const line = `${role}：${String(message.content).trim().slice(0, 1200)}\n`
        if (transcript.length + line.length > 7600) break
        transcript += line
      }
      return transcript.trim()
    },
    refreshSessionSummary(item) {
      const conversation = this.buildSummaryConversation(item.messages)
      if (!conversation) return
      const version = (this.summaryVersions[item.sessionId] || 0) + 1
      this.summaryVersions[item.sessionId] = version
      this.$set(this.summarizingSessions, item.sessionId, true)
      this.$set(this.summaryErrors, item.sessionId, false)
      generateSessionSummary({ sessionId: item.sessionId, conversation }).then(result => {
        if (this.summaryVersions[item.sessionId] !== version) return
        const current = this.historyItems.find(history => history.sessionId === item.sessionId)
        if (!current) return
        if (!current.customTitle) this.$set(current, 'title', result.title || current.title)
        this.$set(current, 'summary', result.summary || current.summary)
        this.persistHistory()
      }).catch(() => {
        if (this.summaryVersions[item.sessionId] === version) this.$set(this.summaryErrors, item.sessionId, true)
      }).finally(() => {
        if (this.summaryVersions[item.sessionId] === version) {
          this.$set(this.summarizingSessions, item.sessionId, false)
        }
      })
    },
    scheduleSessionSummary(item, delay = SUMMARY_DELAY_MS) {
      clearTimeout(this.summaryTimers[item.sessionId])
      this.summaryTimers[item.sessionId] = setTimeout(() => {
        this.$delete(this.summaryTimers, item.sessionId)
        this.refreshSessionSummary(item)
      }, delay)
    },
    formatHistoryTime(timestamp) {
      const date = new Date(timestamp)
      if (Number.isNaN(date.getTime())) return ''
      const pad = number => String(number).padStart(2, '0')
      return `${date.getMonth() + 1}/${date.getDate()} ${pad(date.getHours())}:${pad(date.getMinutes())}`
    },
    /* ---------- 消息渲染辅助 ---------- */
    answerLines(message) {
      return String(message.content || '').split(/\r?\n/).map(splitAnswerLine)
    },
    contentLines(content) {
      return String(content || '').split(/\r?\n/).map(splitAnswerLine)
    },
    isLastAssistant(message) {
      const last = this.messages[this.messages.length - 1]
      return last && last.id === message.id
    },
    responseActions(message) {
      const types = (message.parts || []).filter(part => part.status === 'done').map(part => part.agentType)
      const actions = []
      if (types.includes('OPERATION_QUERY')) {
        actions.push({ type: 'dashboard', label: '打开智能看板', icon: 'el-icon-data-analysis' })
        actions.push({ type: 'spot-monitor', label: '查看车位监控', icon: 'el-icon-s-grid' })
      }
      if (types.includes('DEVICE_DIAGNOSIS')) actions.push({ type: 'alarm', label: '进入告警处置', icon: 'el-icon-warning-outline' })
      if (types.includes('INSPECTION')) {
        actions.push({ type: 'inspection', label: '生成巡检草稿', icon: 'el-icon-document-add' })
      }
      return actions
    },
    handleResponseAction(action) {
      if (action.type === 'inspection') {
        this.inspectionForm.question = this.lastQuestion
        this.inspectionDialog = true
        return
      }
      if (action.type === 'dashboard' || action.type === 'alarm') {
        const capability = this.resolvedCapabilities.find(item => item.label === '智慧运营中心')
        const target = capability && (capability.target || this.resolveCapabilityPath(capability.paths))
        if (!target) return this.$message.warning('当前账号没有可访问的智慧运营中心页面')
        this.closeDrawers()
        return this.$router.push({ path: target, query: action.type === 'alarm' ? { tab: 'alarm' } : {} }).catch(() => {})
      }
      if (action.type === 'spot-monitor') {
        const target = this.resolveCapabilityPath(['/parking/parkingSpot'])
        if (target) return this.$router.push(target).catch(() => {})
        return this.$message.warning('当前账号没有可访问的车位监控页面')
      }
    },
    /* ---------- 发送与流转 ---------- */
    useSuggestion(value) {
      this.question = value
      this.send()
    },
    handleKeydown(event) {
      if (event.key === 'Enter' && !event.shiftKey) {
        event.preventDefault()
        if (!this.sending) this.send()
      }
    },
    async send() {
      const question = this.question.trim()
      if (!question || this.sending) return
      this.lastQuestion = question
      this.activeHistoryId = this.sessionId
      this.question = ''
      this.sending = true
      this.requestCancelled = false
      this.connected = true
      this.statusMessage = '正在识别意图'
      this.startElapsedTimer()
      this.messages.push({ id: `u-${Date.now()}`, role: 'user', content: question, time: currentTime() })
      const answer = { id: `a-${Date.now()}`, role: 'assistant', content: '', parts: [], time: currentTime(), pending: true }
      this.messages.push(answer)
      this.scrollToBottom()
      this.abortController = typeof AbortController === 'function' ? new AbortController() : null

      try {
        await streamAgent({ question, sessionId: this.sessionId, deepAnalysis: this.deepAnalysis, requestId: `req-${Date.now()}-${Math.random().toString(36).slice(2, 10)}` }, event => {
          const payload = event.data || {}
          if (payload.type === 'status') this.statusMessage = payload.content
          if (payload.agentType) {
            this.$set(answer, 'agentType', payload.agentType)
            const part = this.ensurePart(answer, payload.agentType)
            if (payload.type === 'status') {
              part.status = 'running'
              part.statusMessage = payload.content || ''
            }
            if (payload.type === 'content') {
              part.status = 'running'
              part.content += payload.content || ''
              answer.content += payload.content || ''
            }
            if (payload.type === 'done') {
              part.status = 'done'
              part.statusMessage = ''
              part.durationMs = payload.durationMs
            }
            if (payload.type === 'error') {
              part.status = 'failed'
              part.statusMessage = payload.content || '该阶段执行失败'
              part.durationMs = payload.durationMs
              answer.failed = true
              this.connected = false
            }
          }
          this.scrollToBottom()
        }, this.abortController && this.abortController.signal)
      } catch (error) {
        if (error.name === 'AbortError') return
        if (error.code === 'STREAM_UNSUPPORTED') {
          try {
            const response = await chatAgent({ question, sessionId: this.sessionId, deepAnalysis: this.deepAnalysis })
            answer.content = response.content
            this.$set(answer, 'agentType', response.agentType)
            if (response.agentType) {
              answer.parts = [{ agentType: response.agentType, status: 'done', statusMessage: '', content: response.content || '' }]
            }
          } catch (fallbackError) {
            this.failAnswer(answer, fallbackError)
          }
        } else {
          this.failAnswer(answer, error)
        }
      } finally {
        answer.pending = false
        this.sending = false
        this.statusMessage = ''
        this.abortController = null
        this.stopElapsedTimer()
        if (!answer.failed && !this.requestCancelled && answer.content) this.saveHistory()
        this.scrollToBottom()
      }
    },
    failAnswer(answer, error) {
      this.connected = false
      answer.failed = true
      answer.content = error.message || 'Agent 服务暂时不可用，请稍后重试。'
    },
    stop() {
      this.requestCancelled = true
      if (this.abortController) this.abortController.abort()
      this.sending = false
      this.statusMessage = ''
      this.stopElapsedTimer()
    },
    retryLast() {
      if (!this.lastQuestion || this.sending) return
      this.question = this.lastQuestion
      this.send()
    },
    clearMessages() {
      this.connected = true
      this.startNewQuestion()
    },
    startElapsedTimer() {
      this.stopElapsedTimer()
      this.requestStartedAt = Date.now()
      this.elapsedSeconds = 0
      this.elapsedTimer = setInterval(() => {
        this.elapsedSeconds = Math.floor((Date.now() - this.requestStartedAt) / 1000)
      }, 1000)
    },
    stopElapsedTimer() {
      clearInterval(this.elapsedTimer)
      this.elapsedTimer = null
    },
    resolveCapabilityPath(paths) {
      return paths.find(path => {
        const resolved = this.$router.resolve(path).route
        const lastMatch = resolved.matched[resolved.matched.length - 1]
        return resolved.path === path && lastMatch && lastMatch.path !== '*'
      }) || ''
    },
    navigateCapability(capability) {
      const target = capability.target || this.resolveCapabilityPath(capability.paths)
      if (target) {
        this.closeDrawers()
        return this.$router.push(target).catch(() => {})
      }
      this.$message.warning(`当前账号没有可访问的“${capability.label}”页面`)
    },
    closeDrawers() {
      this.historyDrawerOpen = false
      this.contextDrawerOpen = false
    },
    /* ---------- 巡检工单 ---------- */
    async createDraft() {
      if (!this.inspectionForm.question.trim() || !this.inspectionForm.garageId || !this.inspectionForm.deviceId) {
        this.$message.warning('请填写问题描述、车库 ID 和设备 ID')
        return
      }
      this.inspectionDrafting = true
      try {
        this.inspectionDraft = await createInspectionDraft({ ...this.inspectionForm, question: this.inspectionForm.question.trim() })
        this.inspectionDialog = false
        this.$message.success('草稿已生成，请确认工单内容后提交')
      } catch (error) {
        this.$message.error(error.message || '巡检草稿生成失败')
      } finally {
        this.inspectionDrafting = false
      }
    },
    async confirmDraft() {
      if (!this.inspectionDraft || this.inspectionConfirming) return
      this.inspectionConfirming = true
      try {
        await this.$confirm('确认后将创建巡检工单，是否继续？', '确认创建', { type: 'warning' })
        const result = await confirmInspectionDraft(this.inspectionDraft.confirmationToken)
        this.inspectionDraft = null
        this.createdInspection = result
        this.$message.success(result.message || '巡检工单已创建')
      } catch (error) {
        if (error !== 'cancel') this.$message.error(error.message || '巡检工单创建失败')
      } finally {
        this.inspectionConfirming = false
      }
    },
    async submitAudit() {
      if (!this.createdInspection || !this.createdInspection.orderId || this.inspectionAuditing) return
      try {
        const prompt = await this.$prompt('请输入审批人用户 ID', '发起巡检审批', {
          inputPattern: /^[1-9]\d*$/,
          inputErrorMessage: '审批人 ID 必须是正整数',
          confirmButtonText: '发起审批',
          cancelButtonText: '取消'
        })
        this.inspectionAuditing = true
        const result = await submitInspectionAudit({ orderId: this.createdInspection.orderId, assigneeId: Number(prompt.value) })
        this.$message.success(result.message || '巡检审批已发起')
      } catch (error) {
        if (error !== 'cancel') this.$message.error(error.message || '巡检审批发起失败')
      } finally {
        this.inspectionAuditing = false
      }
    },
    resetInspectionForm() {
      this.inspectionForm.question = ''
      this.inspectionForm.description = ''
      this.inspectionForm.garageId = 1
      this.inspectionForm.deviceId = 1
      this.inspectionForm.inspectionType = '0'
      this.inspectionForm.priority = '1'
    },
    agentLabel(type) {
      const labels = {
        ROUTE: '意图路由',
        OPERATION_QUERY: '运营查询',
        DEVICE_DIAGNOSIS: '设备诊断',
        KNOWLEDGE: '知识检索',
        INSPECTION: '巡检草稿',
        REVIEW: '结果审核'
      }
      return labels[type] || '智能处理'
    },
    ensurePart(answer, agentType) {
      let part = answer.parts.find(item => item.agentType === agentType)
      if (!part) {
        part = { agentType, status: 'queued', statusMessage: '', content: '' }
        answer.parts.push(part)
      }
      return part
    },
    completedParts(message) {
      return (message.parts || []).filter(part => part.status === 'done').length
    },
    progressWidth(message) {
      const parts = message.parts || []
      if (!parts.length) return '0%'
      return `${Math.round(this.completedParts(message) / parts.length * 100)}%`
    },
    stepStatus(status) {
      return { queued: '等待中', running: '执行中', done: '已完成', failed: '异常' }[status] || '处理中'
    },
    formatDuration(durationMs) {
      if (durationMs < 1000) return `${durationMs}ms`
      return `${(durationMs / 1000).toFixed(1)}s`
    },
    stepIcon(status) {
      return { queued: 'el-icon-more', running: 'el-icon-loading', done: 'el-icon-check', failed: 'el-icon-close' }[status] || 'el-icon-more'
    },
    scrollToBottom() {
      this.$nextTick(() => {
        const container = this.$refs.messages
        if (container) container.scrollTop = container.scrollHeight
      })
    }
  }
}
</script>

<style scoped lang="scss">
$primary: #2d6db5;
$primary-dark: #1a4a8a;
$primary-light: #e8f1fc;
$primary-gradient: linear-gradient(135deg, #1a4a8a 0%, #2d6db5 100%);
$text-main: #25355a;
$text-sub: #7a8490;
$border: #e3e9f2;

.agent-workspace {
  position: relative;
  height: 100%;
  min-height: 0;
  display: grid;
  grid-template-columns: 232px minmax(0, 1fr) 280px;
  background: #f2f5fa;
  color: #2b3a55;
  overflow: hidden;
}

/* 背景光斑 */
.ai-bg-decoration {
  position: absolute;
  inset: 0;
  z-index: 0;
  pointer-events: none;
  overflow: hidden;

  .blob {
    position: absolute;
    border-radius: 50%;
    filter: blur(80px);
    opacity: .32;

    &.blob-1 {
      width: 380px;
      height: 380px;
      top: -120px;
      right: -80px;
      background: radial-gradient(circle, #a8c8e8 0%, transparent 70%);
    }

    &.blob-2 {
      width: 330px;
      height: 330px;
      bottom: -90px;
      left: -70px;
      background: radial-gradient(circle, #a5d4e9 0%, transparent 70%);
    }

    &.blob-3 {
      width: 280px;
      height: 280px;
      top: 42%;
      left: 52%;
      background: radial-gradient(circle, #c4b8e0 0%, transparent 70%);
      opacity: .18;
    }
  }
}

/* ================= 左侧历史面板 ================= */
.history-panel {
  position: relative;
  z-index: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
  padding: 18px 14px;
  border-right: 1px solid $border;
  background: linear-gradient(180deg, #fbfcfe 0%, #f4f7fb 100%);
}

.panel-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 0 5px;
  color: $text-main;
  font-size: 14px;
  font-weight: 600;

  small {
    margin-left: 4px;
    color: #8f9baa;
    font-size: 11px;
    font-weight: 500;
  }
}

.panel-heading-actions { display: flex; align-items: center; gap: 2px; }
.panel-close { display: none; }

.icon-button {
  display: grid;
  width: 30px;
  height: 30px;
  place-items: center;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: #87939c;
  cursor: pointer;
  font-size: 15px;
  transition: all .2s ease;

  &:hover:not(:disabled) {
    background: #eef3f8;
    color: #bb4b3e;
    transform: scale(1.05);
  }

  &:disabled {
    cursor: not-allowed;
    opacity: .45;
  }
}

.new-question {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 7px;
  width: 100%;
  height: 40px;
  margin: 16px 0 14px;
  border: 0;
  border-radius: 8px;
  background: $primary-gradient;
  color: #fff;
  cursor: pointer;
  font-size: 13px;
  font-weight: 500;
  box-shadow: 0 4px 12px rgba(45, 109, 181, .22);
  transition: all .25s ease;

  &:hover {
    box-shadow: 0 6px 18px rgba(45, 109, 181, .34);
    transform: translateY(-1px);
  }

  &:active {
    transform: translateY(0);
  }
}

.history-search {
  display: flex;
  align-items: center;
  gap: 7px;
  height: 34px;
  margin-bottom: 12px;
  padding: 0 9px;
  border: 1px solid #dfe6ef;
  border-radius: 7px;
  background: #fff;
  color: #8d99a8;

  &:focus-within { border-color: #9db8d8; box-shadow: 0 0 0 2px rgba(45, 109, 181, .08); }

  input {
    min-width: 0;
    flex: 1;
    border: 0;
    outline: 0;
    background: transparent;
    color: $text-main;
    font-size: 12px;

    &::-webkit-search-cancel-button { display: none; }
  }

  button { padding: 0; border: 0; background: transparent; color: #9aa5b1; cursor: pointer; }
}

.history-list {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 5px;
  min-height: 0;
  overflow-y: auto;
}

.history-group {
  display: grid;
  gap: 5px;

  h3 {
    margin: 8px 7px 3px;
    color: #929eaa;
    font-size: 11px;
    font-weight: 600;
  }
}

.history-session {
  width: 100%;
  overflow: hidden;
  border: 1px solid transparent;
  border-left: 3px solid transparent;
  border-radius: 6px;
  background: transparent;
  color: #46545b;
  transition: all .2s ease;

  &:hover {
    background: rgba(232, 241, 252, .65);
  }

  &.active {
    border-left-color: $primary;
    background: linear-gradient(90deg, rgba(232, 241, 252, .9) 0%, rgba(232, 241, 252, .3) 100%);
    color: $primary-dark;
  }
}

.history-session-row {
  display: flex;
  align-items: stretch;
}

.history-action {
  display: none;
  flex: 0 0 26px;
  border: 0;
  background: transparent;
  color: #8795a5;
  cursor: pointer;

  &:hover { color: $primary; }
  &--danger:hover { color: #c4473b; }
}

.history-session:hover .history-action,
.history-session:focus-within .history-action,
.history-session.active .history-action { display: block; }

.history-session-main {
  flex: 1;
  min-width: 0;
  padding: 10px 4px 10px 10px;
  border: 0;
  background: transparent;
  color: inherit;
  cursor: pointer;
  text-align: left;

  &:focus-visible { outline: 2px solid #8eb8e4; outline-offset: -2px; }
}

.history-expand {
  flex: 0 0 30px;
  border: 0;
  background: transparent;
  color: #8b98a8;
  cursor: pointer;

  &:hover { color: $primary; }
}

.history-title {
  display: block;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
  font-weight: 600;
  line-height: 1.4;
}

.history-meta {
  display: block;
  margin-top: 5px;
  color: #98a3a7;
  font-size: 11px;

  i { margin-left: 4px; color: $primary; }
}

.history-details {
  padding: 0 10px 10px;
  border-top: 1px solid rgba(220, 228, 240, .7);

  p {
    margin: 9px 0 7px;
    color: #697686;
    font-size: 11px;
    line-height: 1.55;
  }

  ol {
    display: grid;
    gap: 5px;
    margin: 0;
    padding-left: 18px;
    color: #7b8795;
    font-size: 11px;
  }

  li { line-height: 1.45; }
}

.summary-error { color: #c98218 !important; }
.summary-retry {
  margin: 9px 0 7px;
  padding: 0;
  border: 0;
  background: transparent;
  color: $primary;
  cursor: pointer;
  font-size: 11px;
}

.history-empty {
  display: flex;
  flex: 1;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 9px;
  color: #9aa6a6;
  font-size: 13px;

  .empty-icon {
    width: 26px;
    height: 26px;
    opacity: .5;
  }
}

/* ================= 中部对话区 ================= */
.conversation {
  position: relative;
  z-index: 1;
  min-width: 0;
  min-height: 0;
  overflow: hidden;
  display: grid;
  grid-template-rows: 72px minmax(0, 1fr) auto;
  background: #fff;
  border-right: 1px solid $border;
}

.conversation-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 0 24px;
  background: rgba(255, 255, 255, .92);
  backdrop-filter: saturate(180%) blur(12px);
  -webkit-backdrop-filter: saturate(180%) blur(12px);
  border-bottom: 1px solid $border;
}

.header-actions, .mobile-panel-actions { display: flex; align-items: center; gap: 8px; }
.mobile-panel-actions { display: none; }
.history-drawer-trigger, .context-drawer-trigger {
  display: none;
  width: 34px;
  height: 34px;
  place-items: center;
  border: 1px solid #dbe3ee;
  border-radius: 7px;
  background: #fff;
  color: #607086;
  cursor: pointer;
  font-size: 16px;
}

.heading-title {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;

  h1, p { margin: 0; }

  h1 {
    font-size: 18px;
    font-weight: 700;
    color: $text-main;
    letter-spacing: 0;
    line-height: 1.25;
  }

  p {
    margin-top: 3px;
    color: $text-sub;
    font-size: 12px;
    line-height: 1.4;
  }
}

.heading-mark {
  display: grid;
  flex: 0 0 auto;
  width: 42px;
  height: 42px;
  place-items: center;
  border: 1px solid rgba(45, 109, 181, .18);
  border-radius: 12px;
  background: linear-gradient(135deg, #e8f1fc 0%, #e3edf8 100%);
  color: $primary;
  box-shadow: 0 4px 12px rgba(45, 109, 181, .10);

  .mark-icon { width: 24px; height: 24px; }
}

.service-state {
  display: flex;
  align-items: center;
  gap: 7px;
  flex: 0 0 auto;
  padding: 5px 14px;
  border: 1px solid #dbe2ec;
  border-radius: 20px;
  background: rgba(255, 255, 255, .7);
  color: #67727e;
  font-size: 12px;

  &.active { border-color: #c9d8cd; color: #567069; }
  &.busy { border-color: #eed9b6; color: #b0701a; }
  &.error { border-color: #f0c4c4; color: #b03a3a; }
}

.state-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #9099a3;
  animation: pulseDot 2s ease-in-out infinite;
}

.service-state.active .state-dot { background: #26a269; box-shadow: 0 0 0 3px rgba(38, 162, 105, .15); }
.service-state.busy .state-dot { background: #d58a16; box-shadow: 0 0 0 3px rgba(213, 138, 22, .15); }
.service-state.error .state-dot { background: #cf4b4b; box-shadow: 0 0 0 3px rgba(207, 75, 75, .15); }

@keyframes pulseDot {
  0%, 100% { box-shadow: 0 0 0 3px rgba(38, 162, 105, .15); }
  50% { box-shadow: 0 0 0 6px rgba(38, 162, 105, .06); }
}

.message-list {
  min-height: 0;
  overflow-y: auto;
  overscroll-behavior: contain;
  padding: 28px max(22px, calc((100% - 760px) / 2));
  scroll-behavior: smooth;
}

/* 空状态 */
.empty-state {
  max-width: 660px;
  margin: 7vh auto 0;
  text-align: center;
  animation: fadeInUp .5s ease;
}

.welcome-icon {
  display: grid;
  width: 58px;
  height: 58px;
  margin: 0 auto;
  place-items: center;
  border: 1px solid rgba(45, 109, 181, .18);
  border-radius: 16px;
  background: linear-gradient(135deg, #e8f1fc 0%, #dce9f8 100%);
  color: $primary;
  box-shadow: 0 8px 24px rgba(45, 109, 181, .12);
  animation: floatIcon 3s ease-in-out infinite;

  .welcome-icon-svg { width: 30px; height: 30px; }
}

.empty-state h2 { margin: 16px 0 8px; font-size: 20px; font-weight: 700; color: $text-main; }
.empty-state > p { margin: 0 0 24px; color: $text-sub; font-size: 13px; }

.suggestion-list {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.suggestion-text {
  min-height: 50px;
  padding: 12px 16px;
  border: 1px solid $border;
  border-radius: 10px;
  background: #fff;
  color: #33415c;
  cursor: pointer;
  font-size: 13px;
  line-height: 1.5;
  text-align: left;
  transition: all .22s ease;

  &:hover {
    border-color: $primary;
    background: $primary-light;
    color: $primary-dark;
    transform: translateY(-1px);
  }
}

/* 消息 */
.message-row {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  max-width: 800px;
  margin: 0 auto 26px;
  animation: fadeInUp .35s ease;

  &.user { justify-content: flex-end; }
}

.message-content { min-width: 0; max-width: min(680px, calc(100% - 56px)); }

.message-meta {
  min-height: 22px;
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 5px;
  color: $text-sub;
  font-size: 12px;

  > span:first-child { color: $text-main; font-weight: 600; }
}

.message-row.user .message-meta { justify-content: flex-end; }

.agent-tag { padding: 2px 8px; border-radius: 10px; background: $primary-light; color: $primary; font-size: 11px; }

.message-bubble {
  padding: 14px 16px;
  border-radius: 10px;
  border: 1px solid #eef2f8;
  background: #f7f9fc;
  box-shadow: 0 1px 2px rgba(15, 30, 61, .04);
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  line-height: 1.75;
  font-size: 14px;

  &.failed { border: 1px solid #f0c4c4; background: #fff6f6; color: #9d3232; }
}

.message-row.user .message-bubble {
  border: 0;
  border-radius: 14px 4px 14px 14px;
  background: linear-gradient(135deg, #eef3ff 0%, #e3ebfb 100%);
  color: #293741;
  box-shadow: 0 2px 10px rgba(45, 109, 181, .08);
}

.response-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 7px;
  margin-top: 8px;

  button {
    min-height: 30px;
    padding: 0 10px;
    border: 1px solid #d5e1ef;
    border-radius: 6px;
    background: #fff;
    color: $primary-dark;
    cursor: pointer;
    font-size: 11px;

    &:hover { border-color: #9db8d8; background: #f2f7fd; }
    i { margin-right: 5px; }
  }
}

.answer-line {
  min-height: 1.75em;
  margin: 0;

  strong { color: $primary-dark; font-weight: 650; }

  .inline-citation {
    display: inline-block;
    margin: 0 2px;
    padding: 0 7px;
    border: 1px solid #c3d4ec;
    border-radius: 4px;
    background: linear-gradient(135deg, #f0f6fd 0%, #e6effb 100%);
    color: $primary-dark;
    font-size: 12px;
    line-height: 1.8;
  }
}

.typing-caret {
  display: inline-block;
  width: 2px;
  height: 15px;
  margin-left: 2px;
  vertical-align: -2px;
  background: $primary;
  animation: caretBlink .9s step-end infinite;
}

@keyframes caretBlink {
  0%, 100% { opacity: 1; }
  50% { opacity: 0; }
}

/* 任务执行卡 */
.task-run { min-width: min(540px, 100%); }
.task-run-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  color: $text-main;
  font-size: 14px;
  font-weight: 700;

  > span:first-child { display: inline-flex; align-items: center; min-width: 0; }
}
.task-run-icon { width: 18px; height: 18px; margin-right: 8px; color: $primary; }
.task-run-count { color: $text-sub; font-size: 11px; font-weight: 500; white-space: nowrap; }

.task-progress { height: 5px; margin: 12px 0 16px; overflow: hidden; border-radius: 3px; background: #e3ecf7; }
.task-progress span { display: block; height: 100%; border-radius: inherit; background: $primary-gradient; transition: width .35s ease; }

.agent-steps { display: grid; gap: 9px; margin: 0; padding: 0; list-style: none; }
.agent-step {
  display: flex;
  align-items: flex-start;
  gap: 11px;
  padding: 12px 14px;
  border: 1px solid #e6ebf3;
  border-radius: 8px;
  background: #fff;
  box-shadow: 0 1px 2px rgba(22, 43, 75, .025);
  transition: border-color .2s, background .2s, box-shadow .2s;
}
.agent-step.running { border-color: #b9cdea; background: #f5f9ff; box-shadow: 0 3px 10px rgba(45, 109, 181, .06); }
.agent-step.done { border-color: #d7e8dd; background: #fcfefc; }
.agent-step.failed { border-color: #f0c4c4; background: #fff9f9; }

.step-icon {
  flex: 0 0 30px;
  width: 30px;
  height: 30px;
  display: grid;
  place-items: center;
  border-radius: 50%;
  color: #87939c;
  background: #edf0f2;
  font-size: 14px;
}
.agent-step.running .step-icon { color: $primary; background: $primary-light; }
.agent-step.done .step-icon { color: #1d7a4d; background: #e4f4ea; }
.agent-step.failed .step-icon { color: #b03a3a; background: #fbe6e6; }

.step-body { min-width: 0; flex: 1; }
.step-heading { display: flex; align-items: center; justify-content: space-between; gap: 10px; min-height: 26px; color: $text-main; font-size: 13px; }
.step-heading > span { flex: 0 0 auto; color: #7c8790; font-size: 11px; font-weight: 500; }
.step-heading em { font-style: normal; color: #9aa4ab; }
.agent-step.running .step-heading > span { color: $primary; }
.step-status { margin: 6px 0 0; color: #75808a; font-size: 12px; line-height: 1.55; }
.step-content { display: grid; gap: 4px; margin-top: 7px; color: #465363; overflow-wrap: anywhere; line-height: 1.7; font-size: 13px; }
.step-content-line { min-height: 1.7em; margin: 0; white-space: pre-wrap; }
.step-content-line strong { color: $primary-dark; font-weight: 700; }
.step-content-line .inline-citation { margin-left: 3px; }
.agent-step:not(.done) .step-content { max-height: 14em; overflow: hidden; }

@media (max-width: 600px) {
  .task-run-header { align-items: flex-start; font-size: 13px; }
  .task-run-count { padding-top: 3px; font-size: 10px; }
  .agent-step { gap: 9px; padding: 10px; }
  .step-icon { flex-basis: 26px; width: 26px; height: 26px; }
  .step-heading { align-items: flex-start; font-size: 12px; }
  .step-heading > span { font-size: 10px; }
  .step-content { font-size: 12px; }
}

/* 头像 */
.avatar {
  flex: 0 0 34px;
  width: 34px;
  height: 34px;
  display: grid;
  place-items: center;
  border-radius: 10px;
  font-size: 14px;
  overflow: hidden;
}
.assistant-avatar { background: $primary-gradient; color: #fff; box-shadow: 0 3px 8px rgba(45, 109, 181, .3); }
.avatar-icon { width: 20px; height: 20px; }
.user-avatar { order: 2; border-radius: 50%; background: linear-gradient(135deg, #dce6ff 0%, #c8d8f5 100%); color: $primary-dark; font-weight: 600; box-shadow: 0 2px 8px rgba(45, 109, 181, .12); }

/* 追问建议 */
.follow-up-section {
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px dashed #e4eaf2;
}

.follow-up-heading {
  margin-bottom: 8px;
  color: #7a8490;
  font-size: 12px;
  font-weight: 600;
}

.follow-up-list {
  display: grid;
  gap: 7px;
}

.follow-up-item {
  display: flex;
  align-items: center;
  gap: 8px;
  min-height: 36px;
  padding: 0 8px 0 12px;
  border: 1px solid $border;
  border-radius: 8px;
  background: #fbfcfe;
  transition: border-color .2s, background .2s;

  &:hover { border-color: #b9cdea; background: #f4f8fd; }
}

.follow-up-text {
  flex: 1;
  min-width: 0;
  padding: 0;
  border: 0;
  background: transparent;
  color: #44505b;
  cursor: pointer;
  font-size: 12px;
  line-height: 1.5;
  text-align: left;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.follow-up-actions {
  display: flex;
  align-items: center;
  gap: 3px;
  flex: 0 0 auto;
}

.follow-up-action {
  display: grid;
  width: 26px;
  height: 26px;
  place-items: center;
  border: 0;
  border-radius: 50%;
  background: rgba(0, 0, 0, .04);
  color: #5a6a8a;
  cursor: pointer;
  font-size: 13px;
  transition: all .2s ease;

  &:hover {
    background: rgba(45, 109, 181, .10);
    color: $primary;
  }
}

/* 重试 */
.retry-button {
  margin-top: 7px;
  padding: 0;
  border: 0;
  background: transparent;
  color: $primary;
  cursor: pointer;
  font-size: 13px;
}

/* 打字点 */
.typing { display: inline-flex; gap: 4px; padding: 5px 2px; }
.typing i { width: 5px; height: 5px; border-radius: 50%; background: #8a94a6; animation: pulse 1.1s infinite; }
.typing i:nth-child(2) { animation-delay: .15s; }
.typing i:nth-child(3) { animation-delay: .3s; }
@keyframes pulse { 0%, 70%, 100% { opacity: .28; } 35% { opacity: 1; } }

/* ================= 输入区 ================= */
.composer {
  padding: 6px max(22px, calc((100% - 760px) / 2)) 18px;
  background: #fff;
  border-top: 1px solid #eef2f8;
}

.run-status {
  height: 26px;
  display: flex;
  align-items: center;
  gap: 6px;
  color: $primary;
  font-size: 12px;

  span { margin-left: auto; color: #8c98a7; font-variant-numeric: tabular-nums; }
}

.question-form {
  overflow: hidden;
  border: 1px solid #dce4f0;
  border-radius: 12px;
  background: rgba(255, 255, 255, .92);
  box-shadow: 0 2px 10px rgba(15, 30, 61, .05);
  transition: border-color .25s ease, box-shadow .25s ease;

  &:focus-within {
    border-color: $primary;
    box-shadow: 0 0 0 3px rgba(45, 109, 181, .10), 0 2px 10px rgba(15, 30, 61, .05);
  }

  ::v-deep .el-textarea__inner {
    min-height: 84px !important;
    padding: 12px 16px 8px;
    border: 0;
    border-radius: 0;
    line-height: 1.6;
    box-shadow: none !important;

    &:focus {
      border: 0;
      box-shadow: none !important;
    }
  }
}

.form-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  min-height: 48px;
  padding: 7px 12px 7px 16px;
  border-top: 1px solid #edf1f8;
  background: rgba(251, 252, 254, .8);
}

.form-options {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 14px;
}

.key-hint {
  color: #a0aab8;
  font-size: 12px;
}

.analysis-toggle {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-height: 30px;
  padding: 0 9px;
  border: 1px solid #dce4f0;
  border-radius: 6px;
  background: #fff;
  color: #647184;
  cursor: pointer;
  font-size: 12px;
  transition: color .18s ease, border-color .18s ease, background .18s ease;

  &:hover:not(:disabled) { border-color: #8eacd0; color: $primary; }
  &.active { border-color: #8eacd0; background: #eef5fc; color: $primary-dark; }
  &:disabled { cursor: not-allowed; opacity: .55; }
}

.submit-area {
  display: flex;
  align-items: center;
  flex: 0 0 auto;
  gap: 10px;
}

.counter {
  color: #9aa4a6;
  font-size: 12px;
  white-space: nowrap;
}

.send-button {
  width: 36px;
  height: 36px;
  padding: 0;
  border: 0;
  background: $primary-gradient;
  color: #fff;
  box-shadow: 0 4px 12px rgba(45, 109, 181, .3);
  transition: transform .2s, box-shadow .2s;

  &:hover, &:focus { background: $primary-gradient; color: #fff; transform: translateY(-1px); box-shadow: 0 6px 16px rgba(45, 109, 181, .4); }
  &.stop { background: linear-gradient(135deg, #c0392b, #e0483e); }
  &.is-disabled { background: #c8ced3; color: #fff; box-shadow: none; }
}

/* ================= 右侧上下文 ================= */
.context-panel {
  position: relative;
  z-index: 1;
  padding: 20px 16px;
  overflow-y: auto;
  background: #f2f5fa;
}

.context-section {
  padding: 16px 16px 18px;
  margin-bottom: 14px;
  background: #fff;
  border: 1px solid $border;
  border-radius: 10px;

  h2 { margin: 0 0 14px; font-size: 14px; font-weight: 700; color: $text-main; }
}

.context-heading {
  padding: 0;

  h2 { margin: 0; }
}

.section-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;

  h2 { margin-bottom: 0; }
}

.inspection-section p { margin: 0; color: #707b86; font-size: 12px; line-height: 1.7; }
.draft-summary { display: flex; align-items: center; justify-content: space-between; gap: 8px; margin-top: 12px; color: #44505b; font-size: 12px; }

.capability-list { display: grid; gap: 6px; margin: 0; padding: 0; list-style: none; }
.capability-list button {
  display: grid;
  grid-template-columns: 30px minmax(0, 1fr) 14px;
  align-items: center;
  gap: 11px;
  width: 100%;
  min-height: 42px;
  padding: 5px 7px;
  border: 1px solid transparent;
  border-radius: 7px;
  background: transparent;
  color: #44505b;
  cursor: pointer;
  font-size: 13px;
  text-align: left;
  transition: border-color .18s ease, background .18s ease, color .18s ease;

  > i { color: #a0aab8; font-size: 12px; }

  strong, small { display: block; }
  strong { font-size: 13px; font-weight: 600; }
  small { margin-top: 2px; color: #8c98a7; font-size: 10px; }

  &:hover:not(:disabled), &:focus-visible:not(:disabled) {
    border-color: #d9e5f3;
    background: #f5f8fc;
    color: $primary-dark;
    outline: 0;
  }

  &:disabled {
    cursor: not-allowed;
    opacity: .5;
  }
}
.cap-icon {
  width: 30px;
  height: 30px;
  border-radius: 8px;
  display: grid;
  place-items: center;
  flex-shrink: 0;

  .svg-icon { width: 17px; height: 17px; }

  &--blue { background: #e8f1fc; color: #2d6db5; }
  &--green { background: #e6f7f0; color: #22a06b; }
  &--orange { background: #fdf3e6; color: #d48806; }
  &--red { background: #fdeeee; color: #e0483e; }
}

.scope-section p, .session-section p { margin: 0; color: #707b86; font-size: 12px; line-height: 1.7; }
.session-section { display: flex; align-items: flex-start; justify-content: space-between; border-bottom: 0; }
.session-section h2 { margin-bottom: 5px; }

.panel-backdrop { display: none; }

/* ================= 动画 ================= */
@keyframes fadeInUp {
  from { opacity: 0; transform: translateY(12px); }
  to { opacity: 1; transform: translateY(0); }
}

@keyframes floatIcon {
  0%, 100% { transform: translateY(0); }
  50% { transform: translateY(-6px); }
}

/* ================= 响应式 ================= */
@media (max-width: 1360px) {
  .agent-workspace { grid-template-columns: 232px minmax(0, 1fr); }
  .context-drawer-trigger { display: grid; }
  .mobile-panel-actions { display: flex; }
  .context-panel {
    position: absolute;
    top: 0;
    right: 0;
    bottom: 0;
    z-index: 21;
    display: block;
    width: min(330px, 88vw);
    border-left: 1px solid $border;
    box-shadow: -12px 0 30px rgba(25, 45, 75, .16);
    transform: translateX(105%);
    transition: transform .25s ease;

    &.mobile-open { transform: translateX(0); }
  }
  .context-panel .panel-close { display: grid; }
  .panel-backdrop {
    position: absolute;
    inset: 0;
    z-index: 20;
    display: block;
    border: 0;
    background: rgba(29, 43, 65, .28);
  }
}

@media (max-width: 920px) {
  .agent-workspace { grid-template-columns: 1fr; }
  .history-drawer-trigger { display: grid; }
  .history-panel {
    position: absolute;
    top: 0;
    bottom: 0;
    left: 0;
    z-index: 21;
    display: flex;
    width: min(300px, 88vw);
    box-shadow: 12px 0 30px rgba(25, 45, 75, .16);
    transform: translateX(-105%);
    transition: transform .25s ease;

    &.mobile-open { transform: translateX(0); }
  }
  .history-panel .panel-close { display: grid; }
  .conversation { border-right: 0; }
}

@media (max-width: 600px) {
  .agent-workspace { height: 100%; min-height: 0; }
  .conversation-header { padding: 0 14px; }
  .conversation-header h1 { font-size: 16px; }
  .heading-mark { width: 36px; height: 36px; }
  .heading-title p { display: none; }
  .message-list { padding: 22px 14px; }
  .composer { padding: 4px 14px 12px; }
  .suggestion-list { grid-template-columns: 1fr; }
  .empty-state { margin-top: 4vh; }
  .empty-state h2 { font-size: 18px; }
  .key-hint { display: none; }
  .service-state { padding: 4px 10px; font-size: 0; }
  .service-state .state-dot { margin-right: 0; }
  .history-drawer-trigger, .context-drawer-trigger { width: 32px; height: 32px; }
}
</style>
