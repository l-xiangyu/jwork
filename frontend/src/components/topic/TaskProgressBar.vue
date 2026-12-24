<template>
  <div v-if="tasks && tasks.length" class="task-progress-bar" data-testid="task-progress-bar">
    <div class="task-header" @click="expanded = !expanded">
      <span class="task-title">任务进度</span>
      <span class="task-count">{{ completedCount }}/{{ tasks.length }}</span>
      <svg
        class="task-chevron"
        :class="{ expanded }"
        viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2"
      >
        <path d="M6 9l6 6 6-6"/>
      </svg>
    </div>
    <div v-if="expanded" class="task-list">
      <div
        v-for="task in tasks"
        :key="task.id"
        class="task-row"
        :data-status="task.status"
      >
        <span class="task-icon" :class="'task-icon--' + task.status">
          <svg v-if="task.status === 'finished'" viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2.5">
            <path d="M20 6L9 17l-5-5"/>
          </svg>
          <svg v-else-if="task.status === 'error'" viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2">
            <circle cx="12" cy="12" r="10"/><path d="M15 9l-6 6M9 9l6 6"/>
          </svg>
          <span v-else-if="task.status === 'running'" class="task-spinner"></span>
          <svg v-else viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2">
            <circle cx="12" cy="12" r="10"/><path d="M12 6v6l4 2"/>
          </svg>
        </span>
        <span class="task-label">{{ task.title || task.name || '步骤' }}</span>
      </div>
    </div>
  </div>
</template>

<script>
export default {
  name: 'TaskProgressBar',
  props: {
    tasks: { type: Array, default: () => [] },
  },
  data() {
    return { expanded: true }
  },
  computed: {
    completedCount() {
      return this.tasks.filter((t) => t.status === 'finished').length
    },
  },
}
</script>

<style scoped>
.task-progress-bar {
  border-bottom: 1px solid var(--border-color, #e5e7eb);
  background: rgba(255,255,255,0.8);
  border-radius: 12px 12px 0 0;
}
.task-header {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 10px;
  cursor: pointer;
  user-select: none;
}
.task-title { font-size: 13px; font-weight: 600; flex: 1; }
.task-count { font-size: 10px; color: #9ca3af; }
.task-chevron { transition: transform 0.2s; color: #9ca3af; }
.task-chevron.expanded { transform: rotate(180deg); }
.task-list {
  max-height: 160px;
  overflow-y: auto;
  padding: 0 10px 8px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.task-row {
  display: flex;
  align-items: flex-start;
  gap: 6px;
}
.task-icon {
  flex-shrink: 0;
  width: 16px;
  height: 16px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #9ca3af;
}
.task-icon--finished { color: #22c55e; }
.task-icon--error { color: #ef4444; }
.task-icon--running { color: #7c5cfc; }
.task-spinner {
  width: 12px;
  height: 12px;
  border: 2px solid #e5e7eb;
  border-top-color: #7c5cfc;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}
.task-label {
  font-size: 12px;
  line-height: 1.4;
  color: rgba(0,0,0,0.75);
  flex: 1;
}
@keyframes spin { to { transform: rotate(360deg); } }
</style>
