<template>
  <el-card style="height: calc(100vh - 120px)">
    <template #header>
      <div style="display: flex; align-items: center; justify-content: space-between">
        <span>智能助手 <el-tag size="small" style="margin-left: 8px">AI Agent</el-tag></span>
        <div>
          <el-select v-model="sessionId" placeholder="选择会话" clearable style="width: 240px" @change="loadMessages">
            <el-option v-for="s in sessions" :key="s.id" :label="s.title" :value="s.id" />
          </el-select>
          <el-button style="margin-left: 8px" size="small" @click="newSession">新会话</el-button>
        </div>
      </div>
    </template>
    <div ref="chatRef" class="chat-area">
      <div v-for="(m, i) in messages" :key="i" class="chat-item" :class="m.role">
        <el-avatar :size="32" :style="m.role === 'user' ? 'background:#409EFF' : 'background:#67c23a'">
          {{ m.role === 'user' ? '我' : 'AI' }}
        </el-avatar>
        <div class="bubble">{{ m.content }}</div>
      </div>
      <div v-if="streaming" class="chat-item assistant">
        <el-avatar :size="32" style="background:#67c23a">AI</el-avatar>
        <div class="bubble">
          {{ streamText || '思考中...' }}
          <div v-if="toolTrace" class="tool-trace">🛠 {{ toolTrace }}</div>
        </div>
      </div>
    </div>
    <div style="display: flex; gap: 8px; margin-top: 10px">
      <el-input v-model="input" placeholder="试试: 帮我查一下待处理的工单 / VPN 连接不上怎么办 / 帮我建个工单"
                @keyup.enter="send" :disabled="streaming" />
      <el-button type="primary" :loading="streaming" @click="send">发送</el-button>
    </div>
  </el-card>
</template>

<script setup lang="ts">
import { nextTick, onMounted, ref } from 'vue'
import { agentApi } from '../api'

const sessions = ref<any[]>([])
const messages = ref<any[]>([])
const sessionId = ref('')
const input = ref('')
const streaming = ref(false)
const streamText = ref('')
const toolTrace = ref('')
const chatRef = ref<HTMLElement>()

const loadSessions = async () => {
  sessions.value = (await agentApi.sessions()).data || []
}

const loadMessages = async () => {
  if (!sessionId.value) return
  messages.value = (await agentApi.messages(sessionId.value)).data || []
  scrollBottom()
}

const newSession = () => {
  sessionId.value = ''
  messages.value = []
}

const scrollBottom = async () => {
  await nextTick()
  if (chatRef.value) chatRef.value.scrollTop = chatRef.value.scrollHeight
}

const send = async () => {
  const text = input.value.trim()
  if (!text || streaming.value) return
  input.value = ''
  messages.value.push({ role: 'user', content: text })
  streaming.value = true
  streamText.value = ''
  toolTrace.value = ''
  scrollBottom()

  const resp = await agentApi.chat({ sessionId: sessionId.value || null, message: text })
  if (!resp.ok || !resp.body) {
    streaming.value = false
    return
  }
  const reader = resp.body.getReader()
  const decoder = new TextDecoder()
  let buffer = ''
  let assistant = ''

  while (true) {
    const { done, value } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true })
    // SSE 事件解析: event: xxx\ndata: {...}\n\n
    let idx: number
    while ((idx = buffer.indexOf('\n\n')) >= 0) {
      const frame = buffer.slice(0, idx)
      buffer = buffer.slice(idx + 2)
      const eventMatch = frame.match(/^event:\s*(.+)$/m)
      const dataMatch = frame.match(/^data:\s*(.+)$/m)
      if (!eventMatch || !dataMatch) continue
      const type = eventMatch[1].trim()
      let data: any
      try {
        data = JSON.parse(dataMatch[1])
      } catch {
        continue
      }
      if (type === 'meta' && data.sessionId && !sessionId.value) {
        sessionId.value = data.sessionId
        loadSessions()
      } else if (type === 'tool_call') {
        toolTrace.value = `调用工具 ${data.name}...`
      } else if (type === 'tool_result') {
        toolTrace.value = `工具 ${data.name} 执行完成`
      } else if (type === 'answer') {
        assistant += data.delta || ''
        streamText.value = assistant
        scrollBottom()
      } else if (type === 'done') {
        streaming.value = false
        messages.value.push({ role: 'assistant', content: assistant })
        streamText.value = ''
        toolTrace.value = ''
        scrollBottom()
      }
    }
  }
  if (streaming.value) {
    streaming.value = false
    if (assistant) messages.value.push({ role: 'assistant', content: assistant })
    streamText.value = ''
  }
}

onMounted(loadSessions)
</script>

<style scoped>
.chat-area {
  height: calc(100% - 70px); overflow-y: auto; padding: 6px 4px;
}
</style>
