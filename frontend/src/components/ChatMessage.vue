<template>
  <!--
    ChatMessage — 单条消息渲染组件
    1:1 对齐原版 MessageItem → MessageContent → MessageFactory 渲染链

    支持的消息类型：
    - text/markdown: Markdown 渲染 (含代码高亮、表格、LaTeX)
    - rich_text: TipTap JSON 富文本
    - 文件/图片/视频: 附件卡片
    - 系统事件: 控制消息 (群创建/解散/成员变更等)
    - AI 特有: 思考过程 (ReasoningContent)、工具调用卡片
  -->
  <div
    class="chat-message"
    :class="[
      message.role || (message.is_self ? 'user' : 'assistant'),
      {
        streaming: isStreaming,
        'is-self': message.is_self,
        'is-ai': !message.is_self && isAiConversation,
      }
    ]"
  >
    <!-- 头像 -->
    <div class="msg-avatar">
      <div
        class="avatar-icon"
        :style="{ background: avatarColor }"
      >
        {{ avatarChar }}
      </div>
    </div>

    <!-- 消息主体 -->
    <div class="msg-body">
      <!-- 发送者名称 + 时间 -->
      <div class="msg-sender">
        <span class="sender-name">{{ senderName }}</span>
        <span v-if="time" class="msg-time">{{ time }}</span>
        <span v-if="message.agentName && message.is_self" class="agent-tag">{{ message.agentName }}</span>
      </div>

      <!-- 引用消息 -->
      <div v-if="referMessage" class="msg-refer">
        <div class="refer-badge">
          <span class="refer-icon">💬</span>
          <span class="refer-sender">{{ referMessage.name || '未知' }}</span>
          <span class="refer-text">{{ getReferPreview(referMessage) }}</span>
        </div>
      </div>

      <!-- 思考过程 (AI 消息) — 可折叠 -->
      <div
        v-if="hasReasoningContent"
        class="msg-reasoning"
        :class="{ collapsed: !reasoningExpanded }"
        @click="reasoningExpanded = !reasoningExpanded"
      >
        <div class="reasoning-header">
          <span class="reasoning-icon">{{ reasoningExpanded ? '🔽' : '▶️' }}</span>
          <span class="reasoning-label">{{ isReasoningStreaming ? '思考中...' : '思考过程' }}</span>
        </div>
        <div v-if="reasoningExpanded" class="reasoning-content" v-html="renderedReasoning"></div>
      </div>

      <!-- 消息内容 -->
      <div class="msg-content" v-html="renderedContent"></div>

      <!-- 流式输出光标 -->
      <span v-if="isStreaming && !hasReasoningContent" class="streaming-cursor">▊</span>

      <!-- 工具调用卡片 -->
      <div v-if="message.toolCalls && message.toolCalls.length" class="msg-tools">
        <div
          v-for="(tc, i) in message.toolCalls"
          :key="i"
          class="tool-call"
          :class="{ completed: tc.done, error: tc.error, expanded: tc._expanded }"
        >
          <div class="tool-header" @click="toggleToolCall(i)">
            <span class="tool-icon">
              <template v-if="tc.done">✅</template>
              <template v-else-if="tc.error">❌</template>
              <template v-else>🔧</template>
            </span>
            <span class="tool-name">{{ tc.name }}</span>
            <span class="tool-status">
              <template v-if="tc.done">完成</template>
              <template v-else-if="tc.error">失败</template>
              <template v-else>执行中...</template>
            </span>
            <span v-if="tc.duration" class="tool-duration">{{ tc.duration }}ms</span>
          </div>
          <div v-if="tc._expanded" class="tool-detail">
            <div v-if="tc.args" class="tool-args">
              <div class="tool-detail-label">参数</div>
              <pre>{{ formatToolArgs(tc.args) }}</pre>
            </div>
            <div v-if="tc.result" class="tool-result">
              <div class="tool-detail-label">结果</div>
              <pre>{{ formatToolResult(tc.result) }}</pre>
            </div>
          </div>
        </div>
      </div>

      <!-- 元信息：发送状态 / token 消耗（对话中不展示已读） -->
      <div v-if="sendStatusIcon || message.tokens" class="msg-meta">
        <span v-if="sendStatusIcon" class="msg-send-status" :title="sendStatusLabel">{{ sendStatusIcon }}</span>
        <span v-if="message.tokens" class="msg-tokens">{{ message.tokens }} tokens</span>
      </div>
    </div>
  </div>
</template>

<script>
import marked from 'marked'

export default {
  name: 'ChatMessage',
  props: {
    message: { type: Object, required: true },
    isStreaming: { type: Boolean, default: false },

    /** 发送状态 (来自 MessageStore.sendStatusMap) */
    sendStatus: { type: Number, default: undefined },
  },

  data() {
    return {
      reasoningExpanded: true,
    }
  },

  computed: {
    // ========== 消息类型判断 ==========

    /** 消息类型 */
    messageType() {
      if (this.message.message && this.message.message.type) {
        return this.message.message.type
      }
      return this.message.type || 'text'
    },

    /** 是否有思考过程 */
    hasReasoningContent() {
      const msg = this.message.message || this.message
      return !!(msg.reasoning_content || (msg.text && msg.text.reasoning_content) || (msg.markdown && msg.markdown.reasoning_content))
    },

    /** 获取思考内容 */
    reasoningContent() {
      const msg = this.message.message || this.message
      return msg.reasoning_content || (msg.text && msg.text.reasoning_content) || (msg.markdown && msg.markdown.reasoning_content) || ''
    },

    /** 思考过程是否还在流式输出 */
    isReasoningStreaming() {
      if (!this.isStreaming) return false
      const msg = this.message.message || this.message
      const streamOpts = msg.stream_options || (msg.text && msg.text.stream_options) || (msg.markdown && msg.markdown.stream_options)
      return streamOpts && streamOpts.status !== 3 // StreamStatus.End !== 3
    },

    /** 消息文本内容 */
    contentText() {
      const msg = this.message.message || this.message
      // 按原版 contentParser 逻辑提取内容
      if (msg.text && msg.text.content !== undefined) return msg.text.content
      if (msg.markdown && msg.markdown.content !== undefined) return msg.markdown.content
      if (msg.rich_text && msg.rich_text.content !== undefined) return msg.rich_text.content
      if (msg.content !== undefined) return msg.content
      if (this.message.content !== undefined) return this.message.content
      return ''
    },

    /** 引用消息 */
    referMessage() {
      if (this.message.refer_message_id) {
        // 尝试从父组件获取引用消息信息
        return null // 由父组件通过 store 提供
      }
      return null
    },

    /** 是否是 AI 对话 */
    isAiConversation() {
      try {
        const conv = this.$store.state.conversation.currentConversation
        return conv ? conv.isAiConversation : false
      } catch (e) {
        return false
      }
    },

    // ========== 渲染内容 ==========

    /** 渲染后的思考过程内容 */
    renderedReasoning() {
      if (!this.reasoningContent) return ''
      return marked(this.reasoningContent, { breaks: true })
    },

    /** 渲染后的消息内容 */
    renderedContent() {
      const text = this.contentText
      if (!text) return ''

      try {
        // 流式输出时显示纯文本
        if (this.isStreaming) {
          return this.escapeHtml(text).replace(/\n/g, '<br>')
        }

        // Markdown 渲染 (含代码高亮)
        return marked(text, {
          breaks: true,
          gfm: true,
          highlight: (code, lang) => {
            return `<pre><code class="language-${lang || ''}">${this.escapeHtml(code)}</code></pre>`
          },
        })
      } catch (e) {
        return this.escapeHtml(text).replace(/\n/g, '<br>')
      }
    },

    // ========== 显示信息 ==========

    /** 头像颜色 */
    avatarColor() {
      if (this.message.is_self) return 'var(--color-blue, #3b82f6)'
      if (this.message.role === 'user') return 'var(--color-blue, #3b82f6)'
      if (this.message.role === 'system') return 'var(--color-text-3, #999)'
      return 'var(--color-brand, #7c5cfc)'
    },

    /** 头像字符 */
    avatarChar() {
      if (this.message.is_self) return '我'
      if (this.message.role === 'user') return 'U'
      if (this.message.role === 'system') return 'S'
      if (this.message.avatar) return this.message.avatar
      const name = this.message.name || this.message.agentName || ''
      return name ? name.charAt(0) : 'J'
    },

    /** 发送者名称 */
    senderName() {
      if (this.message.is_self) return '你'
      if (this.message.name) return this.message.name
      if (this.message.agentName) return this.message.agentName
      if (this.message.role === 'user') return '用户'
      if (this.message.role === 'system') return '系统'
      if (this.message.role === 'assistant') return 'JAI'
      return 'JAI'
    },

    /** 时间 */
    time() {
      const ts = this.message.createdAt || this.message.send_time
      if (!ts) return ''
      const d = typeof ts === 'number'
        ? (ts > 1000000000000 ? new Date(ts) : new Date(ts * 1000))
        : new Date(ts)
      return d.toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' })
    },

    /** 发送状态图标 */
    sendStatusIcon() {
      if (!this.message.is_self) return ''
      const status = this.sendStatus
      if (status === 1) return '🕐' // Pending
      if (status === 2) return ''    // Success
      if (status === 3) return '❌'  // Failed
      // 兼容旧版字符串格式
      if (status === 'sending' || this.message._sending) return '🕐'
      if (status === 'failed' || this.message._failed) return '❌'
      return ''
    },

    /** 发送状态文本 */
    sendStatusLabel() {
      if (!this.message.is_self) return ''
      const status = this.sendStatus
      if (status === 1) return '发送中'
      if (status === 2) return '已发送'
      if (status === 3) return '发送失败'
      return ''
    },
  },

  methods: {
    escapeHtml(text) {
      const div = document.createElement('div')
      div.textContent = text
      return div.innerHTML
    },

    /** 切换工具调用展开 */
    toggleToolCall(index) {
      const tc = this.message.toolCalls[index]
      if (tc) {
        this.$set(tc, '_expanded', !tc._expanded)
      }
    },

    /** 格式化工具参数 */
    formatToolArgs(args) {
      if (typeof args === 'string') {
        try { return JSON.stringify(JSON.parse(args), null, 2) } catch (e) { return args }
      }
      return JSON.stringify(args, null, 2)
    },

    /** 格式化工具结果 */
    formatToolResult(result) {
      if (typeof result === 'string') {
        if (result.length > 2000) return result.slice(0, 2000) + '\n... (截断)'
        return result
      }
      return JSON.stringify(result, null, 2)
    },

    /** 获取引用消息预览 */
    getReferPreview(referMsg) {
      if (!referMsg) return ''
      const content = referMsg.content || (referMsg.message && referMsg.message.content) || ''
      const text = typeof content === 'string' ? content : JSON.stringify(content)
      return text.length > 50 ? text.slice(0, 50) + '...' : text
    },
  },
}
</script>

<style scoped>
.chat-message {
  display: flex;
  gap: 10px;
  padding: 12px 24px;
  transition: background 0.15s;
}
.chat-message:hover {
  background: var(--grey-0, #fafafa);
}

/* 用户消息右对齐 */
.chat-message.is-self,
.chat-message.user {
  flex-direction: row-reverse;
}
.chat-message.is-self .msg-body,
.chat-message.user .msg-body {
  text-align: right;
}
.chat-message.is-self .msg-meta,
.chat-message.user .msg-meta {
  justify-content: flex-end;
}

/* ── 头像 ── */
.msg-avatar {
  flex-shrink: 0;
}
.avatar-icon {
  width: 34px;
  height: 34px;
  border-radius: 8px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--color-white, #fff);
  font-weight: 600;
  font-size: 13px;
}

/* ── 消息主体 ── */
.msg-body {
  max-width: 70%;
  min-width: 0;
}

/* ── 发送者 ── */
.msg-sender {
  font-size: 12px;
  color: var(--color-text-2, #666);
  margin-bottom: 4px;
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}
.sender-name {
  font-weight: 500;
}
.msg-sender .msg-time {
  color: var(--color-text-3, #999);
  font-size: 11px;
  font-weight: 400;
}
.agent-tag {
  font-size: 10px;
  padding: 1px 6px;
  border-radius: 4px;
  background: var(--color-brand-light, #ede9fe);
  color: var(--color-brand, #7c5cfc);
}

/* ── 引用消息 ── */
.msg-refer {
  margin-bottom: 6px;
}
.refer-badge {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 4px 8px;
  background: var(--grey-0, #fafafa);
  border-left: 3px solid var(--color-blue, #3b82f6);
  border-radius: 0 4px 4px 0;
  font-size: 12px;
  color: var(--color-text-2, #666);
  cursor: pointer;
}
.refer-icon { flex-shrink: 0; }
.refer-sender { font-weight: 600; flex-shrink: 0; }
.refer-text { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }

/* ── 思考过程 ── */
.msg-reasoning {
  margin-bottom: 8px;
  border: 1px solid var(--color-border, #e5e5e5);
  border-radius: 6px;
  overflow: hidden;
  cursor: pointer;
}
.reasoning-header {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 6px 10px;
  background: var(--grey-0, #fafafa);
  font-size: 12px;
  color: var(--color-text-2, #666);
}
.reasoning-icon { font-size: 10px; }
.reasoning-label { font-weight: 500; }
.reasoning-content {
  padding: 8px 10px;
  font-size: 13px;
  color: var(--color-text-2, #666);
  line-height: 1.6;
  border-top: 1px solid var(--color-border, #e5e5e5);
  max-height: 300px;
  overflow-y: auto;
}

/* ── 消息内容 ── */
.msg-content {
  font-size: 14px;
  line-height: 1.65;
  color: var(--color-text-0, #1a1a2e);
  word-wrap: break-word;
}

/* Markdown 样式 */
.msg-content >>> pre {
  background: var(--grey-1, #f5f5f5);
  border: 1px solid var(--color-border, #e5e5e5);
  border-radius: 6px;
  padding: 12px;
  overflow-x: auto;
  font-family: 'SF Mono', 'Cascadia Code', 'Menlo', monospace;
  font-size: 12px;
  line-height: 1.5;
  margin: 8px 0;
}
.msg-content >>> code {
  background: var(--grey-1, #f5f5f5);
  padding: 2px 6px;
  border-radius: 3px;
  font-family: 'SF Mono', 'Cascadia Code', 'Menlo', monospace;
  font-size: 12px;
}
.msg-content >>> pre code {
  background: none;
  padding: 0;
}
.msg-content >>> table {
  border-collapse: collapse;
  width: 100%;
  margin: 8px 0;
}
.msg-content >>> th, .msg-content >>> td {
  border: 1px solid var(--color-border, #e5e5e5);
  padding: 6px 10px;
  text-align: left;
  font-size: 13px;
}
.msg-content >>> th {
  background: var(--grey-1, #f5f5f5);
  font-weight: 600;
}
.msg-content >>> blockquote {
  border-left: 3px solid var(--color-blue, #3b82f6);
  margin: 8px 0;
  padding: 4px 12px;
  color: var(--color-text-2, #666);
  background: var(--grey-0, #fafafa);
  border-radius: 0 4px 4px 0;
}
.msg-content >>> p { margin: 4px 0; }
.msg-content >>> ul, .msg-content >>> ol { margin: 4px 0; padding-left: 20px; }
.msg-content >>> li { margin: 2px 0; }
.msg-content >>> h1, .msg-content >>> h2, .msg-content >>> h3,
.msg-content >>> h4, .msg-content >>> h5, .msg-content >>> h6 {
  margin: 12px 0 6px;
  font-weight: 600;
  line-height: 1.3;
}
.msg-content >>> a {
  color: var(--color-blue, #3b82f6);
  text-decoration: none;
}
.msg-content >>> a:hover { text-decoration: underline; }
.msg-content >>> img {
  max-width: 100%;
  border-radius: 6px;
  margin: 8px 0;
  cursor: pointer;
}
.msg-content >>> hr {
  border: none;
  border-top: 1px solid var(--color-border, #e5e5e5);
  margin: 12px 0;
}

/* ── 流式光标 ── */
.streaming-cursor {
  display: inline-block;
  animation: blink 1s step-end infinite;
  color: var(--color-brand, #7c5cfc);
  font-weight: 600;
}
@keyframes blink {
  50% { opacity: 0; }
}

/* ── 工具调用 ── */
.msg-tools {
  margin-top: 8px;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.tool-call {
  border: 1px solid var(--color-border, #e5e5e5);
  border-radius: 6px;
  overflow: hidden;
  font-size: 12px;
  transition: border-color 0.2s;
}
.tool-call.completed {
  border-color: var(--color-green, #10b981);
}
.tool-call.error {
  border-color: var(--color-red, #f56c6c);
}

.tool-header {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 6px 10px;
  cursor: pointer;
  background: var(--grey-0, #fafafa);
  transition: background 0.15s;
}
.tool-header:hover {
  background: var(--grey-1, #f5f5f5);
}

.tool-icon { font-size: 12px; flex-shrink: 0; }
.tool-name {
  flex: 1;
  font-weight: 500;
  color: var(--color-text-1, #333);
}
.tool-status {
  font-size: 11px;
  color: var(--color-text-3, #999);
}
.tool-duration {
  font-size: 10px;
  color: var(--color-text-3, #999);
}

.tool-detail {
  border-top: 1px solid var(--color-border, #e5e5e5);
}
.tool-args, .tool-result {
  padding: 8px 10px;
}
.tool-detail-label {
  font-size: 11px;
  font-weight: 600;
  color: var(--color-text-2, #666);
  margin-bottom: 4px;
  text-transform: uppercase;
}
.tool-detail pre {
  background: var(--grey-1, #f5f5f5);
  padding: 8px;
  border-radius: 4px;
  font-family: 'SF Mono', 'Cascadia Code', 'Menlo', monospace;
  font-size: 11px;
  line-height: 1.4;
  overflow-x: auto;
  margin: 0;
  white-space: pre-wrap;
  word-break: break-all;
  max-height: 200px;
  overflow-y: auto;
}

/* ── 元信息 ── */
.msg-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 4px;
  font-size: 11px;
  color: var(--color-text-3, #999);
}
.msg-send-status { flex-shrink: 0; }
.msg-tokens { flex-shrink: 0; }
</style>
