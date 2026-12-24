<template>
  <div
    class="topic-tool-pill"
    :class="{ loading, disabled: !clickable }"
    data-testid="topic-tool-pill"
    @click="onClick"
  >
    <div class="pill-main" :class="{ 'has-suffix': showSuffix }">
      <topic-tool-icon-badge :tool-name="toolName" />
      <span v-if="loading" class="pill-spinner" aria-hidden="true" />
      <span v-else-if="suspended" class="pill-pause" aria-label="已挂起" title="已挂起">⏸</span>
      <span class="pill-action">{{ action }}</span>
      <span v-if="remark" class="pill-remark">{{ remark }}</span>
    </div>
    <button
      v-if="showSuffix"
      type="button"
      class="pill-suffix"
      aria-label="查看过程"
      @click.stop="$emit('suffix-click')"
    >
      ▶
    </button>
  </div>
</template>

<script>
import TopicToolIconBadge from '@/components/topic/message/tools/TopicToolIconBadge'

export default {
  name: 'TopicToolPill',
  components: { TopicToolIconBadge },
  props: {
    toolName: { type: String, default: '' },
    action: { type: String, default: '' },
    remark: { type: String, default: '' },
    loading: { type: Boolean, default: false },
    suspended: { type: Boolean, default: false },
    clickable: { type: Boolean, default: true },
    showSuffix: { type: Boolean, default: false },
  },
  methods: {
    onClick() {
      if (!this.clickable || this.loading) return
      this.$emit('click')
    },
  },
}
</script>

<style scoped>
.topic-tool-pill {
  display: inline-flex;
  max-width: 100%;
  align-items: stretch;
  border: 1px solid #e5e7eb;
  border-radius: 6px;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.04);
  overflow: hidden;
  background: #fff;
}
.pill-main {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-height: 28px;
  padding: 0 8px;
  max-width: 100%;
  cursor: pointer;
}
.pill-main.has-suffix {
  border-top-right-radius: 0;
  border-bottom-right-radius: 0;
}
.topic-tool-pill.disabled .pill-main {
  cursor: default;
}
.pill-action {
  flex: none;
  font-size: 12px;
  font-weight: 500;
  color: #111827;
  white-space: nowrap;
}
.pill-remark {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 12px;
  color: #9ca3af;
}
.pill-spinner {
  width: 12px;
  height: 12px;
  border: 2px solid #e5e7eb;
  border-top-color: #7c5cfc;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
  flex-shrink: 0;
}
.pill-pause {
  font-size: 11px;
  color: #9ca3af;
  flex-shrink: 0;
}
.pill-suffix {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  border: none;
  border-left: 1px solid #e5e7eb;
  background: #fff;
  color: #6b7280;
  font-size: 11px;
  cursor: pointer;
}
.pill-suffix:hover {
  background: #f3f4f6;
}
@keyframes spin { to { transform: rotate(360deg); } }
</style>
