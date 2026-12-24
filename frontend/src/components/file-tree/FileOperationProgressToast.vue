<template>
  <!-- 对齐原版 MagicProgressToast — 移动/复制/导出进度 -->
  <transition name="progress-fade">
    <div
      v-if="visible"
      class="file-operation-progress"
      data-testid="file-operation-progress"
      role="status"
      aria-live="polite"
    >
      <p class="progress-text">{{ text }}</p>
      <div class="progress-track">
        <div class="progress-bar" :style="{ width: progress + '%' }" />
      </div>
      <span v-if="showPercentage" class="progress-percent">{{ Math.round(progress) }}%</span>
    </div>
  </transition>
</template>

<script>
export default {
  name: 'FileOperationProgressToast',
  props: {
    visible: { type: Boolean, default: false },
    progress: { type: Number, default: 0 },
    text: { type: String, default: '处理中…' },
    showPercentage: { type: Boolean, default: true },
  },
}
</script>

<style scoped>
.file-operation-progress {
  position: fixed;
  top: 16px;
  left: 50%;
  transform: translateX(-50%);
  z-index: 99999;
  width: 280px;
  padding: 12px 16px;
  background: #fff;
  border: 1px solid #e8e8ec;
  border-radius: 10px;
  box-shadow: 0 4px 14px rgba(0, 0, 0, 0.1);
}
.progress-text {
  margin: 0 0 8px;
  font-size: 13px;
  color: #18181b;
}
.progress-track {
  height: 4px;
  background: #f4f4f5;
  border-radius: 999px;
  overflow: hidden;
}
.progress-bar {
  height: 100%;
  background: #3b82f6;
  border-radius: 999px;
  transition: width 0.2s ease;
}
.progress-percent {
  display: block;
  margin-top: 6px;
  font-size: 11px;
  color: #71717a;
  text-align: right;
}
.progress-fade-enter-active,
.progress-fade-leave-active {
  transition: opacity 0.2s ease, transform 0.2s ease;
}
.progress-fade-enter,
.progress-fade-leave-to {
  opacity: 0;
  transform: translateX(-50%) translateY(-8px);
}
</style>
