<template>
  <button
    v-if="visible"
    type="button"
    class="user-message-undo-btn"
    data-testid="user-message-undo-btn"
    :disabled="loading"
    @click="onClick"
  >
    <span v-if="loading" class="undo-spinner" aria-hidden="true" />
    <svg
      v-else
      class="undo-icon"
      viewBox="0 0 24 24"
      width="16"
      height="16"
      fill="none"
      stroke="currentColor"
      stroke-width="2"
      stroke-linecap="round"
      stroke-linejoin="round"
      aria-hidden="true"
    >
      <path d="M3 7v6h6" />
      <path d="M21 17a9 9 0 0 0-9-9 9 9 0 0 0-6 2.3L3 13" />
    </svg>
    <span>撤回</span>
  </button>
</template>

<script>
import { UNDO_BUTTON_DEBOUNCE_MS } from '@/constants/messageStatus'

export default {
  name: 'UserMessageUndoButton',
  props: {
    visible: { type: Boolean, default: true },
    loading: { type: Boolean, default: false },
  },
  data() {
    return {
      clickLocked: false,
      lockTimer: null,
    }
  },
  beforeDestroy() {
    if (this.lockTimer) clearTimeout(this.lockTimer)
  },
  methods: {
    onClick() {
      if (this.loading || this.clickLocked) return
      this.clickLocked = true
      this.$emit('click')
      this.lockTimer = setTimeout(() => {
        this.clickLocked = false
        this.lockTimer = null
      }, UNDO_BUTTON_DEBOUNCE_MS)
    },
  },
}
</script>

<style scoped>
.user-message-undo-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 24px;
  padding: 0 8px;
  border: 1px solid #e5e7eb;
  border-radius: 6px;
  background: #fff;
  color: #111827;
  font-size: 12px;
  line-height: 16px;
  cursor: pointer;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.05);
}
.user-message-undo-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}
.undo-icon {
  flex-shrink: 0;
}
.undo-spinner {
  width: 14px;
  height: 14px;
  border: 2px solid #e5e7eb;
  border-top-color: #7c5cfc;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}
@keyframes spin { to { transform: rotate(360deg); } }
</style>
