<template>
  <span
    class="topic-status-icon"
    :class="iconClass"
    :style="iconStyle"
    :title="statusLabel"
    :data-status="status"
  >
    <!-- running / waiting_for_user → 旋转加载器 -->
    <svg
      v-if="status === 'running' || status === 'waiting_for_user'"
      class="status-loader"
      width="14" height="14" viewBox="0 0 24 24"
      fill="none" stroke="currentColor"
      stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
    >
      <path d="M21 12a9 9 0 1 1-6.219-8.56" />
    </svg>

    <!-- finished → 对勾圆 -->
    <svg
      v-else-if="status === 'finished'"
      class="status-finished"
      width="14" height="14" viewBox="0 0 24 24"
      fill="none" stroke="currentColor"
      stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"
    >
      <circle cx="12" cy="12" r="10" />
      <path d="m9 12 2 2 4-4" />
    </svg>

    <!-- error → 警告三角 -->
    <svg
      v-else-if="status === 'error'"
      class="status-error"
      width="14" height="14" viewBox="0 0 24 24"
      fill="none" stroke="currentColor"
      stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"
    >
      <path d="M10.29 3.86 1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z" />
      <line x1="12" y1="9" x2="12" y2="13" />
      <line x1="12" y1="17" x2="12.01" y2="17" />
    </svg>

    <!-- suspended / waiting / default → 空心圆 -->
    <svg
      v-else
      class="status-default"
      width="14" height="14" viewBox="0 0 24 24"
      fill="none" stroke="currentColor"
      stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"
    >
      <circle cx="12" cy="12" r="10" />
    </svg>
  </span>
</template>

<script>
/**
 * 话题状态图标 — 1:1 对齐原版 MessageHeader/components/StatusIcon.tsx
 *
 * 状态映射：
 *   running / waiting_for_user → 旋转加载器 (Loader)
 *   finished                     → 对勾圆 (CircleCheck)
 *   error                        → 警告三角 (TriangleAlert)
 *   waiting / suspended / default → 空心圆 (Circle)
 *
 * 使用 14px 内联 SVG，不依赖外部图标库。
 */
export default {
  name: 'TopicStatusIcon',
  props: {
    status: {
      type: String,
      default: 'waiting',
      validator: (v) =>
        ['waiting', 'running', 'waiting_for_user', 'finished', 'suspended', 'error'].includes(v),
    },
    size: { type: Number, default: 14 },
  },
  computed: {
    iconClass() {
      return {
        'is-running': this.status === 'running' || this.status === 'waiting_for_user',
        'is-finished': this.status === 'finished',
        'is-error': this.status === 'error',
      }
    },
    iconStyle() {
      return {
        width: this.size + 'px',
        height: this.size + 'px',
      }
    },
    statusLabel() {
      const map = {
        waiting: '等待中',
        running: '运行中',
        waiting_for_user: '等待用户输入',
        finished: '已完成',
        suspended: '暂停',
        error: '错误',
      }
      return map[this.status] || '等待中'
    },
  },
}
</script>

<style scoped>
.topic-status-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  color: var(--text-secondary, #6b7280);
  opacity: 0.9;
}

/* 旋转动画 */
.status-loader {
  animation: status-spin 2s linear infinite;
}
@keyframes status-spin {
  from { transform: rotate(0deg); }
  to   { transform: rotate(360deg); }
}

/* 状态颜色 */
.topic-status-icon.is-finished {
  color: var(--color-success, #22c55e);
}
.topic-status-icon.is-error {
  color: var(--color-danger, #ef4444);
}
.topic-status-icon.is-running {
  color: var(--color-primary, #3b82f6);
}
</style>
