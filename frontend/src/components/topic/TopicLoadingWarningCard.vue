<template>
  <div class="loading-warning-card" data-testid="topic-loading-warning-card">
    <div class="loading-warning-header">
      <span class="loading-warning-icon" aria-hidden="true">✦</span>
      <span class="loading-warning-title">温馨提示</span>
    </div>
    <div class="loading-warning-content">
      <slot>
        <topic-loading-timeout-tips />
      </slot>
    </div>
    <div class="loading-warning-actions">
      <button
        type="button"
        class="loading-warning-btn"
        data-testid="topic-loading-retry-btn"
        :disabled="retryDisabled || retryLoading"
        @click="$emit('retry')"
      >
        {{ retryLoading ? '处理中…' : '重试' }}
      </button>
      <button
        type="button"
        class="loading-warning-btn"
        data-testid="topic-loading-restart-btn"
        :disabled="restartDisabled || restartLoading"
        @click="$emit('restart')"
      >
        {{ restartLoading ? '处理中…' : '重新开始' }}
      </button>
    </div>
  </div>
</template>

<script>
import TopicLoadingTimeoutTips from '@/components/topic/TopicLoadingTimeoutTips'

export default {
  name: 'TopicLoadingWarningCard',
  components: { TopicLoadingTimeoutTips },
  props: {
    restartDisabled: { type: Boolean, default: false },
    retryDisabled: { type: Boolean, default: false },
    restartLoading: { type: Boolean, default: false },
    retryLoading: { type: Boolean, default: false },
  },
}
</script>

<style scoped>
.loading-warning-card {
  background: #f9fafb;
  border-radius: 8px;
  padding: 8px;
  margin: 10px 0 10px 24px;
  display: flex;
  flex-direction: column;
  gap: 10px;
  max-width: 36rem;
}
.loading-warning-header {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  background: #fff;
  border-radius: 8px;
  padding: 6px 10px 6px 6px;
  box-shadow: 0 0 1px rgba(0, 0, 0, 0.3), 0 4px 14px rgba(255, 0, 4, 0.1);
  width: fit-content;
}
.loading-warning-icon {
  width: 20px;
  height: 20px;
  border-radius: 4px;
  background: linear-gradient(to right, #ffb347, #ffcc33);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 11px;
  color: #fff;
}
.loading-warning-title {
  font-size: 12px;
  color: #374151;
}
.loading-warning-content {
  flex: 1;
}
.loading-warning-actions {
  display: flex;
  align-items: stretch;
  gap: 10px;
}
.loading-warning-btn {
  flex: 1;
  height: 32px;
  border-radius: 8px;
  border: 1px solid #e5e7eb;
  background: #fff;
  color: #374151;
  font-size: 14px;
  cursor: pointer;
}
.loading-warning-btn:hover:not(:disabled) {
  background: #f9fafb;
}
.loading-warning-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}
</style>
