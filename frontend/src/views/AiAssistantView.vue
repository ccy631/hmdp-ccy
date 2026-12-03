<template>
  <div class="ai-page">
    <div class="top-nav">
      <div style="width: 34px" />
      <div class="top-nav-title">智能生活客服</div>
      <button class="top-nav-btn" title="新会话" @click="resetSession">
        <el-icon><Refresh /></el-icon>
      </button>
    </div>

    <div ref="msgListRef" class="chat-body">
      <div class="ai-intro surface-card">
        <div class="intro-badge">AI Assistant</div>
        <div class="intro-title">本地生活智能助手</div>
        <div class="intro-desc">
          对接 <code>GET /api/ai/chat</code>，可帮您查询门店地址/均价/评分，或办理到店预约。
        </div>
        <div class="quick-chips">
          <button
            v-for="q in quickPrompts"
            :key="q"
            class="quick-chip"
            @click="sendQuick(q)"
          >
            {{ q }}
          </button>
        </div>
      </div>

      <div
        v-for="(m, idx) in messages"
        :key="idx"
        class="msg-row"
        :class="m.role"
      >
        <div class="msg-bubble" :class="{ error: m.isError }">
          {{ m.text }}
        </div>
      </div>

      <div v-if="sending" class="msg-row assistant">
        <div class="msg-bubble typing">
          <el-icon class="is-loading"><Loading /></el-icon>
          <span>正在思考回复...</span>
        </div>
      </div>
    </div>

    <div class="chat-input-bar">
      <input
        v-model="inputText"
        type="text"
        placeholder="问点什么，例如：查询103茶餐厅地址..."
        :disabled="sending"
        @keyup.enter="handleSend"
      />
      <el-button
        type="primary"
        round
        size="small"
        :loading="sending"
        :disabled="!inputText.trim() || sending"
        @click="handleSend"
      >
        发送
      </el-button>
    </div>
  </div>
</template>

<script setup>
import { nextTick, ref } from 'vue'
import { chatWithAssistant } from '@/api/ai'

const sessionId = ref(`hmdp-${Date.now()}`)
const inputText = ref('')
const sending = ref(false)
const msgListRef = ref(null)

const quickPrompts = [
  '查询103茶餐厅的地址和均价',
  '帮我查一下海底捞火锅的信息',
  '我想预约明天晚上19:00到103茶餐厅，电话13800138000'
]

const messages = ref([
  {
    role: 'assistant',
    text: '你好！我是黑马点评智能客服，可以帮你查询店铺信息或预约到店，请问有什么可以帮您？'
  }
])

function scrollToBottom() {
  nextTick(() => {
    if (msgListRef.value) {
      msgListRef.value.scrollTop = msgListRef.value.scrollHeight
    }
  })
}

function sendQuick(text) {
  inputText.value = text
  handleSend()
}

async function handleSend() {
  const text = inputText.value.trim()
  if (!text || sending.value) return

  messages.value.push({ role: 'user', text })
  inputText.value = ''
  sending.value = true
  scrollToBottom()

  try {
    const res = await chatWithAssistant(sessionId.value, text)
    messages.value.push({
      role: 'assistant',
      text: res?.data || '收到请求，但暂无文本返回。'
    })
  } catch (err) {
    messages.value.push({
      role: 'assistant',
      text: err?.message || 'AI 服务暂不可用，请检查后端及 API Key 配置。',
      isError: true
    })
  } finally {
    sending.value = false
    scrollToBottom()
  }
}

function resetSession() {
  sessionId.value = `hmdp-${Date.now()}`
  messages.value = [
    {
      role: 'assistant',
      text: '已开启新对话，请问有什么可以帮您？'
    }
  ]
}
</script>

<style scoped>
.ai-page {
  display: flex;
  flex-direction: column;
  height: calc(100vh - 62px);
}

.chat-body {
  flex: 1;
  overflow-y: auto;
  padding: 14px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.ai-intro {
  padding: 14px;
}

.intro-badge {
  display: inline-block;
  font-size: 10px;
  font-weight: 700;
  color: var(--brand);
  background: var(--brand-soft);
  padding: 2px 8px;
  border-radius: 6px;
  margin-bottom: 6px;
}

.intro-title {
  font-size: 15px;
  font-weight: 700;
}

.intro-desc {
  font-size: 12px;
  color: var(--text-sub);
  margin: 4px 0 10px;
}

.intro-desc code {
  background: #f3f5fa;
  padding: 1px 5px;
  border-radius: 4px;
}

.quick-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.quick-chip {
  border: 1px solid var(--border-light);
  background: #f9fafc;
  color: var(--text-sub);
  font-size: 11px;
  padding: 5px 10px;
  border-radius: 999px;
  cursor: pointer;
  text-align: left;
}

.msg-row {
  display: flex;
}

.msg-row.user {
  justify-content: flex-end;
}

.msg-row.assistant {
  justify-content: flex-start;
}

.msg-bubble {
  max-width: 82%;
  padding: 10px 13px;
  border-radius: 14px;
  font-size: 13px;
  line-height: 1.55;
  white-space: pre-wrap;
  word-break: break-word;
}

.msg-row.user .msg-bubble {
  background: var(--brand-gradient);
  color: #fff;
  border-bottom-right-radius: 4px;
}

.msg-row.assistant .msg-bubble {
  background: #fff;
  color: var(--text-main);
  box-shadow: var(--shadow-card);
  border-bottom-left-radius: 4px;
}

.msg-bubble.error {
  color: var(--danger);
  background: #fef2f2;
}

.msg-bubble.typing {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: var(--text-sub);
}

.chat-input-bar {
  padding: 10px 12px;
  background: #fff;
  border-top: 1px solid var(--border-light);
  display: flex;
  align-items: center;
  gap: 8px;
}

.chat-input-bar input {
  flex: 1;
  border: none;
  outline: none;
  background: #f4f6fa;
  border-radius: 999px;
  padding: 9px 14px;
  font-size: 13px;
}
</style>
