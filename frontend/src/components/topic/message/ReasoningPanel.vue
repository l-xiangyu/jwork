<template>
  <div class="reasoning-panel" data-testid="reasoning-panel">
    <div class="reasoning-card" :class="{ expanded: open, loading }">
      <button type="button" class="reasoning-header" @click="$emit('toggle')">
        <span class="reasoning-dot" :class="{ pulse: loading }" aria-hidden="true" />
        <span class="reasoning-title">{{ title }}</span>
        <span class="reasoning-toggle">
          <span v-if="loading" class="spinner" />
          <span v-else class="chevron" :class="{ open }">›</span>
        </span>
      </button>
      <div v-if="open" class="reasoning-body">
        <slot />
      </div>
    </div>
  </div>
</template>

<script>
export default {
  name: 'ReasoningPanel',
  props: {
    open: { type: Boolean, default: true },
    title: { type: String, default: '思考中…' },
    loading: { type: Boolean, default: false },
  },
}
</script>

<style scoped>
.reasoning-panel {
  margin-bottom: 10px;
}
.reasoning-card {
  border: 1px solid #e8eaed;
  border-radius: 12px;
  overflow: hidden;
  background: #fafbfc;
}
.reasoning-card.loading {
  border-color: #e2e8f0;
}
.reasoning-header {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  padding: 8px 12px;
  border: none;
  background: transparent;
  cursor: pointer;
  text-align: left;
}
.reasoning-header:hover {
  background: rgba(15, 23, 42, 0.02);
}
.reasoning-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #94a3b8;
  flex-shrink: 0;
}
.reasoning-dot.pulse {
  background: #64748b;
  box-shadow: 0 0 0 0 rgba(100, 116, 139, 0.45);
  animation: pulse-dot 1.2s ease-out infinite;
}
.reasoning-title {
  font-size: 12px;
  font-weight: 500;
  color: #64748b;
  flex: 1;
  letter-spacing: 0.01em;
}
.reasoning-toggle {
  width: 20px;
  height: 20px;
  display: flex;
  align-items: center;
  justify-content: center;
}
.chevron {
  display: inline-block;
  transform: rotate(90deg);
  transition: transform 0.2s;
  color: #94a3b8;
  font-size: 16px;
}
.chevron.open {
  transform: rotate(-90deg);
}
.spinner {
  width: 12px;
  height: 12px;
  border: 1.5px solid #e2e8f0;
  border-top-color: #64748b;
  border-radius: 50%;
  animation: spin 0.75s linear infinite;
}
.reasoning-body {
  max-height: min(42vh, 420px);
  overflow: auto;
  padding: 4px 12px 12px;
  border-top: 1px solid #eef0f3;
  font-size: 13px;
  line-height: 1.65;
  color: #64748b;
}
.reasoning-body >>> .assistant-markdown-body,
.reasoning-body ::v-deep .assistant-markdown-body {
  font-size: 13px !important;
  color: #64748b !important;
  line-height: 1.65 !important;
}
@keyframes spin {
  to { transform: rotate(360deg); }
}
@keyframes pulse-dot {
  0% { box-shadow: 0 0 0 0 rgba(100, 116, 139, 0.4); }
  70% { box-shadow: 0 0 0 6px rgba(100, 116, 139, 0); }
  100% { box-shadow: 0 0 0 0 rgba(100, 116, 139, 0); }
}
</style>
