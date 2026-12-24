<template>
  <div class="topic-message-panel" :class="{ collapsed: collapsed }">
    <button
      v-if="collapsed"
      type="button"
      class="expand-strip"
      title="展开对话"
      @click="toggleCollapse"
    >
      <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2"><path d="M15 18l-6-6 6-6"/></svg>
    </button>

    <template v-else>
      <div class="panel-header">
        <div class="header-left">
          <span class="topic-title">{{ topicTitle }}</span>
        </div>
        <div class="header-actions">
          <button
            v-if="detailVisible"
            type="button"
            class="icon-btn"
            title="收起预览"
            @click="$emit('toggle-detail')"
          >
            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="18" height="18" rx="2"/><path d="M9 3v18"/></svg>
          </button>
          <button type="button" class="icon-btn" title="收起对话" @click="toggleCollapse">
            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 18l6-6-6-6"/></svg>
          </button>
        </div>
      </div>

      <div class="message-list" ref="messageList">
        <div class="message-inner">
          <chat-message
            v-for="(msg, i) in messages"
            :key="i"
            :message="msg"
            :is-streaming="loading && i === messages.length - 1 && msg.role === 'assistant'"
          />
          <div v-if="loading" class="loading-indicator">
            <div class="loading-dots">
              <span></span><span></span><span></span>
            </div>
            <span class="loading-text">{{ activityText || 'AI 正在思考...' }}</span>
            <div v-if="recentLogs.length" class="react-log-panel">
              <div v-for="(line, i) in recentLogs" :key="i" class="react-log-line">{{ line }}</div>
            </div>
          </div>
        </div>
      </div>

      <div class="chat-composer">
        <agent-strip
          :agents="agents"
          :current="currentSkill"
          @select="$emit('select-agent', $event)"
          @create-employee="$emit('create-employee')"
        />
        <chat-input
          :disabled="loading"
          :internet-search="internetSearch"
          :mcp-count="mcpCount"
          :placeholder="placeholder"
          @send="$emit('send', $event)"
          @upload="$emit('upload')"
          @model-select="$emit('model-select')"
          @mcp-select="$emit('mcp-select')"
          @update:internetSearch="$emit('update:internetSearch', $event)"
        />
      </div>
    </template>
  </div>
</template>

<script>
import AgentStrip from '@/components/AgentStrip'
import ChatInput from '@/components/ChatInput'
import ChatMessage from '@/components/ChatMessage'

export default {
  name: 'TopicMessagePanel',
  components: { AgentStrip, ChatInput, ChatMessage },
  props: {
    collapsed: { type: Boolean, default: false },
    toggleCollapse: { type: Function, default: () => {} },
    topicTitle: { type: String, default: '未命名话题' },
    messages: { type: Array, default: () => [] },
    loading: { type: Boolean, default: false },
    activityText: { type: String, default: '' },
    reactLogs: { type: Array, default: () => [] },
    agents: { type: Array, default: () => [] },
    currentSkill: { type: String, default: '' },
    placeholder: { type: String, default: '' },
    internetSearch: { type: Boolean, default: false },
    mcpCount: { type: Number, default: 0 },
    detailVisible: { type: Boolean, default: false },
  },
  computed: {
    recentLogs() {
      return this.reactLogs.slice(-4)
    },
  },
  created() {
    this._scrollTimer = null
  },
  watch: {
    'messages.length'() { this.scheduleScroll() },
    loading(val) { if (val) this.scheduleScroll() },
    activityText() { this.scheduleScroll() },
  },
  methods: {
    scheduleScroll() {
      if (this._scrollTimer) return
      this._scrollTimer = setTimeout(() => {
        this._scrollTimer = null
        this.scrollToBottom()
      }, 120)
    },
    scrollToBottom() {
      const el = this.$refs.messageList
      if (el) el.scrollTop = el.scrollHeight
    },
  },
}
</script>

<style scoped>
.topic-message-panel {
  height: 100%;
  display: flex;
  flex-direction: column;
  min-height: 0;
}
.topic-message-panel.collapsed {
  align-items: center;
  justify-content: center;
}
.expand-strip {
  width: 100%;
  height: 100%;
  border: none;
  background: #fafafa;
  color: #888;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 10;
  position: relative;
}
.expand-strip:hover { background: #f0f0f5; color: #333; }
.panel-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 16px;
  border-bottom: 1px solid #f0f0f0;
  flex-shrink: 0;
}
.topic-title {
  font-size: 14px;
  font-weight: 500;
  color: #333;
}
.header-actions {
  display: flex;
  gap: 4px;
}
.icon-btn {
  width: 30px;
  height: 30px;
  border: none;
  border-radius: 6px;
  background: transparent;
  color: #888;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
}
.icon-btn:hover { background: #f5f5f7; color: #333; }
.message-list {
  flex: 1;
  overflow-y: auto;
  padding: 16px 0;
  min-height: 0;
}
.message-inner {
  max-width: 100%;
  padding: 0 16px;
}
.chat-composer {
  flex-shrink: 0;
  padding: 0 16px 16px;
}
.loading-indicator {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  padding: 16px 0;
  gap: 10px;
  color: #999;
  font-size: 14px;
}
.loading-text { color: #666; font-size: 13px; }
.react-log-panel {
  width: 100%;
  padding: 10px 12px;
  background: #f8f8fa;
  border: 1px solid #ececf0;
  border-radius: 8px;
}
.react-log-line {
  font-size: 12px;
  line-height: 1.6;
  color: #888;
  font-family: monospace;
  word-break: break-all;
}
.loading-dots { display: flex; gap: 6px; }
.loading-dots span {
  width: 8px; height: 8px; border-radius: 50%;
  background: #7c5cfc;
  animation: bounce 1.4s ease-in-out infinite;
}
.loading-dots span:nth-child(2) { animation-delay: 0.16s; }
.loading-dots span:nth-child(3) { animation-delay: 0.32s; }
@keyframes bounce {
  0%, 80%, 100% { transform: scale(0); }
  40% { transform: scale(1); }
}
</style>
