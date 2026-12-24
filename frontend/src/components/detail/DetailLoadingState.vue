<template>
  <!-- 对齐原版 Detail/Render.tsx Suspense fallback (MagicSpin) -->
  <div
    class="detail-loading-state"
    :class="{ overlay }"
    data-testid="detail-loading"
  >
    <span class="loading-spinner" aria-hidden="true" />
    <span class="loading-text">{{ text }}</span>
  </div>
</template>

<script>
export default {
  name: 'DetailLoadingState',
  props: {
    text: {
      type: String,
      default: '加载文件中…',
    },
    overlay: {
      type: Boolean,
      default: true,
    },
  },
}
</script>

<style scoped>
.detail-loading-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  color: #71717a;
  font-size: 13px;
}

.detail-loading-state.overlay {
  position: absolute;
  inset: 0;
  z-index: 2;
  background: rgba(255, 255, 255, 0.9);
}

.loading-spinner {
  width: 20px;
  height: 20px;
  border: 2px solid #e5e7eb;
  border-top-color: #7c5cfc;
  border-radius: 50%;
  animation: detail-loading-spin 0.8s linear infinite;
}

.loading-text {
  line-height: 20px;
}

@keyframes detail-loading-spin {
  to {
    transform: rotate(360deg);
  }
}
</style>
