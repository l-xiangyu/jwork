<template>
  <div class="chat-input-card" :class="{ focused: isFocused }">
    <textarea
      ref="inputEl"
      v-model="text"
      class="chat-textarea"
      :placeholder="placeholder"
      :disabled="disabled"
      rows="1"
      @keydown.enter.exact="sendMessage"
      @focus="isFocused = true"
      @blur="isFocused = false"
      @input="autoResize"
    ></textarea>
    <div class="input-footer">
      <div class="footer-left">
        <button class="action-btn" :class="{ active: internetSearch }" type="button" title="联网搜索" @click="$emit('update:internetSearch', !internetSearch)">
          <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><path d="M2 12h20M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z"/></svg>
        </button>
        <button class="action-btn" type="button" title="MCP 插件" @click="$emit('mcp-select')">
          <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="6" width="20" height="12" rx="2"/><path d="M12 12h.01M8 12h.01M16 12h.01"/></svg>
          <span v-if="mcpCount > 0" class="badge">{{ mcpCount }}</span>
        </button>
        <button class="action-btn" type="button" title="上传文件" @click="$emit('upload')">
          <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="17 8 12 3 7 8"/><line x1="12" y1="3" x2="12" y2="15"/></svg>
        </button>
      </div>
      <button
        class="send-btn"
        type="button"
        :disabled="disabled || !text.trim()"
        title="发送"
        @click="sendMessage"
      >
        <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 19V5"/><path d="M5 12l7-7 7 7"/></svg>
      </button>
    </div>
  </div>
</template>

<script>
export default {
  name: 'ChatInput',
  props: {
    placeholder: { type: String, default: '输入消息...' },
    disabled: { type: Boolean, default: false },
    internetSearch: { type: Boolean, default: false },
    mcpCount: { type: Number, default: 0 },
  },
  emits: ['send', 'upload', 'model-select', 'mcp-select', 'update:internetSearch'],
  data() {
    return { text: '', isFocused: false }
  },
  methods: {
    sendMessage() {
      const msg = this.text.trim()
      if (!msg || this.disabled) return
      this.$emit('send', msg)
      this.text = ''
      this.$nextTick(() => this.autoResize())
    },
    autoResize() {
      const el = this.$refs.inputEl
      if (!el) return
      el.style.height = 'auto'
      el.style.height = Math.min(el.scrollHeight, 160) + 'px'
    },
    focus() { this.$refs.inputEl && this.$refs.inputEl.focus() }
  }
}
</script>

<style scoped>
.chat-input-card {
  border: 1px solid #e0e0e0;
  border-radius: 12px;
  background: #fff;
  padding: 10px 14px;
  transition: border-color .2s, box-shadow .2s;
}
.chat-input-card.focused {
  border-color: #7c5cfc;
  box-shadow: 0 0 0 3px rgba(124,92,252,.1);
}
.chat-textarea {
  width: 100%;
  border: none;
  outline: none;
  resize: none;
  font-size: 15px;
  font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', sans-serif;
  line-height: 1.5;
  color: #333;
  background: transparent;
  padding: 4px 0;
  min-height: 26px;
  max-height: 160px;
  box-sizing: border-box;
}
.chat-textarea::placeholder { color: #bbb; }
.chat-textarea:disabled { opacity: .5; }
.input-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 4px;
}
.footer-left { display: flex; gap: 4px; }
.action-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px; height: 32px;
  border: none;
  border-radius: 8px;
  background: transparent;
  cursor: pointer;
  color: #888;
  transition: all .15s;
  position: relative;
}
.action-btn:hover { background: #f5f5f5; color: #555; }
.action-btn.active { background: #ede9fe; color: #7c5cfc; }
.badge {
  position: absolute; top: 2px; right: 2px;
  min-width: 14px; height: 14px;
  border-radius: 7px;
  background: #7c5cfc; color: #fff;
  font-size: 9px; font-weight: 600;
  display: flex; align-items: center; justify-content: center;
  padding: 0 3px;
}
.send-btn {
  width: 36px; height: 36px;
  border: none; border-radius: 8px;
  background: #7c5cfc;
  color: #fff;
  cursor: pointer;
  display: flex; align-items: center; justify-content: center;
  transition: all .15s;
}
.send-btn:hover { background: #6b4ce0; }
.send-btn:disabled { background: #e0e0e0; color: #bbb; cursor: not-allowed; }
</style>
