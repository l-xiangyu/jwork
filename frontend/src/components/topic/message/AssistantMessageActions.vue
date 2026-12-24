<template>
  <div v-if="showActions" class="assistant-message-actions" data-testid="assistant-message-actions">
    <div class="actions-meta">
      <span class="finished-badge" data-testid="assistant-finished-badge">已完成</span>
      <span
        v-if="modelLabel"
        class="model-label"
        data-testid="assistant-model-label"
      >{{ modelLabel }}</span>
    </div>

    <div class="actions-right">
      <div v-if="showMoreMenu" class="more-menu-wrap">
        <button
          type="button"
          class="action-btn action-btn-icon"
          data-testid="assistant-more-menu-btn"
          @click="toggleMenu"
        >
          <svg viewBox="0 0 24 24" width="14" height="14" fill="currentColor" aria-hidden="true">
            <circle cx="5" cy="12" r="2"/><circle cx="12" cy="12" r="2"/><circle cx="19" cy="12" r="2"/>
          </svg>
        </button>
      </div>
    </div>
  </div>
</template>

<script>
export default {
  name: 'AssistantMessageActions',
  props: {
    showActions: { type: Boolean, default: false },
    copyLoading: { type: Boolean, default: false },
    consumptionPoints: { type: Number, default: 0 },
    models: { type: Array, default: () => [] },
    modelLabel: { type: String, default: '' },
    allowConversationCopy: { type: Boolean, default: true },
  },
  data() {
    return { menuOpen: false }
  },
  computed: {
    showMoreMenu() {
      return this.consumptionPoints > 0
    },
    formattedPoints() {
      const n = Number(this.consumptionPoints) || 0
      return n.toLocaleString('zh-CN')
    },
  },
  mounted() {
    document.addEventListener('click', this.onDocumentClick)
  },
  beforeDestroy() {
    document.removeEventListener('click', this.onDocumentClick)
  },
  methods: {
    toggleMenu() {
      this.menuOpen = !this.menuOpen
    },
    closeMenu() {
      this.menuOpen = false
    },
    onDocumentClick(event) {
      if (!this.$el.contains(event.target)) {
        this.closeMenu()
      }
    },
  },
}
</script>

<style scoped>
.assistant-message-actions {
  display: flex;
  flex-direction: column;
  align-items: stretch;
  gap: 6px;
  margin-top: 6px;
}
.actions-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.finished-badge {
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 8px;
  border-radius: 999px;
  background: #ecfdf5;
  color: #047857;
  font-size: 11px;
  line-height: 16px;
  font-weight: 500;
}
.model-label {
  font-size: 12px;
  line-height: 16px;
  color: #6b7280;
}
.actions-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 4px;
}
.actions-left,
.actions-right {
  display: flex;
  align-items: center;
  gap: 4px;
}
.action-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 24px;
  padding: 0 8px;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  background: #fff;
  color: #374151;
  font-size: 12px;
  line-height: 16px;
  cursor: pointer;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.04);
}
.action-btn:hover:not(:disabled) { background: #f9fafb; }
.action-btn:disabled { opacity: 0.6; cursor: not-allowed; }
.action-btn-icon {
  width: 24px;
  padding: 0;
  justify-content: center;
}
.action-spinner {
  width: 12px;
  height: 12px;
  border: 2px solid #e5e7eb;
  border-top-color: #7c5cfc;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}
.more-menu-wrap { position: relative; }
.more-menu-panel {
  position: absolute;
  right: 0;
  top: calc(100% + 4px);
  z-index: 20;
  min-width: 180px;
  padding: 8px 10px;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  background: #fff;
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.08);
  font-size: 10px;
  color: #374151;
}
.more-menu-row + .more-menu-row { margin-top: 6px; }
.models-row {
  display: flex;
  align-items: center;
  gap: 4px;
  flex-wrap: wrap;
}
.model-chip {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 18px;
  height: 18px;
  border-radius: 4px;
  overflow: hidden;
}
.model-icon { width: 100%; height: 100%; object-fit: cover; }
.model-fallback {
  font-size: 10px;
  font-weight: 600;
  color: #7c5cfc;
}
@keyframes spin { to { transform: rotate(360deg); } }
</style>
