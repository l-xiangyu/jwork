<template>
  <div
    class="topic-tool-card"
    :class="[variant, { loading, expanded }]"
    data-testid="topic-tool-card"
  >
    <button type="button" class="tool-card-header" @click="toggleExpand">
      <span class="tool-status-icon">
        <span v-if="loading" class="spinner" />
        <span v-else-if="status === 'suspended'" class="status-suspended" title="已挂起">⏸</span>
        <span v-else-if="status === 'finished' || status === 'completed'">✓</span>
        <span v-else-if="status === 'error'">✕</span>
        <span v-else>⚙</span>
      </span>
      <span class="tool-action">{{ action || name }}</span>
      <span v-if="suffix" class="tool-suffix">{{ suffix }}</span>
      <span v-if="hasDetail" class="tool-chevron" :class="{ open: expanded }">›</span>
    </button>

    <div v-if="expanded && hasDetail" class="tool-card-detail">
      <slot name="detail">
        <pre v-if="remark" class="tool-remark">{{ remark }}</pre>
      </slot>
    </div>
  </div>
</template>

<script>
export default {
  name: 'TopicToolCard',
  props: {
    name: { type: String, default: '' },
    action: { type: String, default: '' },
    remark: { type: String, default: '' },
    status: { type: String, default: '' },
    loading: { type: Boolean, default: false },
    variant: { type: String, default: 'default' },
    defaultExpanded: { type: Boolean, default: false },
    suffix: { type: String, default: '' },
    hasDetail: { type: Boolean, default: true },
  },
  data() {
    return {
      expanded: this.defaultExpanded,
    }
  },
  watch: {
    /**
     * 流式 loading 时强制展开，保证用户看见预览区（write 正文 / 通用参数）。
     * @param {boolean} val
     */
    loading(val) {
      if (val) this.expanded = true
    },
    /**
     * 父组件要求默认展开时同步。
     * @param {boolean} val
     */
    defaultExpanded(val) {
      if (val) this.expanded = true
    },
  },
  methods: {
    /** 点击标题栏切换展开/收起 */
    toggleExpand() {
      if (!this.hasDetail) return
      this.expanded = !this.expanded
    },
  },
}
</script>

<style scoped>
.topic-tool-card {
  margin: 6px 0;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  overflow: hidden;
  background: #fafafa;
}
.tool-card-header {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  padding: 8px 10px;
  border: none;
  background: transparent;
  cursor: pointer;
  text-align: left;
  font-size: 12px;
  color: #374151;
}
.tool-status-icon { width: 18px; text-align: center; flex-shrink: 0; }
.status-suspended { color: #9ca3af; font-size: 12px; }
.tool-action { flex: 1; font-weight: 500; }
.tool-suffix {
  font-size: 11px;
  color: #6b7280;
  background: #f3f4f6;
  padding: 2px 6px;
  border-radius: 4px;
  max-width: 120px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.tool-chevron {
  color: #9ca3af;
  transform: rotate(90deg);
  transition: transform 0.2s;
}
.tool-chevron.open { transform: rotate(-90deg); }
.tool-card-detail {
  border-top: 1px solid #ececf0;
  padding: 8px 10px;
  background: #fff;
  /* 不在外层再滚；预览区（如 write 的 code-preview）自己滚，避免双滚动条 */
}
.tool-remark {
  margin: 0;
  font-size: 11px;
  line-height: 1.5;
  white-space: pre-wrap;
  word-break: break-word;
  font-family: 'SF Mono', Menlo, monospace;
  color: #4b5563;
}
.spinner {
  display: inline-block;
  width: 12px; height: 12px;
  border: 2px solid #e5e7eb;
  border-top-color: #7c5cfc;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}
.topic-tool-card.thinking { border-color: #e9d5ff; background: #faf5ff; }
.topic-tool-card.write_file { border-color: #c7d2fe; background: #f5f7ff; }
.topic-tool-card.web_search { border-color: #bfdbfe; background: #f0f7ff; }
.topic-tool-card.terminal { border-color: #d8b4fe; background: #faf5ff; }
.topic-tool-card.mcp { border-color: #d1d5db; background: #f9fafb; }
@keyframes spin { to { transform: rotate(360deg); } }
</style>
