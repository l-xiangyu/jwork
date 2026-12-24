<template>
  <div v-if="queue.length" class="message-queue-panel" data-testid="message-queue-panel">
    <div class="queue-header">
      <span class="queue-title">消息队列</span>
      <span class="queue-count">{{ queueStats.total }} 条</span>
      <button type="button" class="queue-toggle" @click="expanded = !expanded">
        <svg
          :class="{ expanded }"
          viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"
        >
          <path d="M6 9l6 6 6-6"/>
        </svg>
      </button>
    </div>
    <div v-if="expanded" class="queue-list">
      <div
        v-for="item in queue"
        :key="item.id"
        class="queue-item"
        :class="{ editing: editingId === item.id }"
        data-testid="queue-item"
      >
        <div class="queue-item-body">
          <span v-if="editingId === item.id" class="queue-editing-tag">编辑中</span>
          <span class="queue-hourglass">⏳</span>
          <span class="queue-text">{{ item.text }}</span>
        </div>
        <div class="queue-actions">
          <template v-if="editingId === item.id">
            <button type="button" class="queue-action-btn queue-exit-edit" @click="$emit('cancel-edit')">
              退出编辑
            </button>
          </template>
          <template v-else>
            <button
              type="button"
              class="queue-action-btn"
              title="移除"
              :disabled="item.isDeletingLoading"
              @click="$emit('remove', item.id)"
            >
              <span v-if="item.isDeletingLoading" class="queue-mini-spinner"></span>
              <span v-else>🗑</span>
            </button>
            <button
              type="button"
              class="queue-action-btn"
              title="编辑"
              :disabled="item.isSendingLoading"
              @click="$emit('start-edit', item.id)"
            >
              ✎
            </button>
            <button
              type="button"
              class="queue-action-btn"
              title="立即发送"
              :disabled="item.isSendingLoading"
              @click="$emit('send-now', item.id)"
            >
              <span v-if="item.isSendingLoading" class="queue-mini-spinner"></span>
              <span v-else>↑</span>
            </button>
          </template>
        </div>
      </div>
    </div>
  </div>
</template>

<script>
import { getQueueStats } from '@/utils/messageQueue'

export default {
  name: 'MessageQueuePanel',
  props: {
    queue: { type: Array, default: () => [] },
    editingId: { type: String, default: '' },
  },
  data() {
    return { expanded: true }
  },
  computed: {
    queueStats() {
      return getQueueStats(this.queue)
    },
  },
}
</script>

<style scoped>
.message-queue-panel {
  border-radius: 12px;
  background: rgba(255,255,255,0.8);
  overflow: hidden;
}
.queue-header {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 10px;
}
.queue-title { font-size: 13px; font-weight: 600; flex: 1; }
.queue-count { font-size: 10px; color: #9ca3af; }
.queue-toggle {
  border: none;
  background: transparent;
  cursor: pointer;
  color: #9ca3af;
  display: flex;
  padding: 0;
}
.queue-toggle svg { transition: transform 0.2s; }
.queue-toggle svg.expanded { transform: rotate(180deg); }
.queue-list {
  max-height: 200px;
  overflow-y: auto;
  padding: 0 10px 10px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.queue-item {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 8px;
  padding: 4px;
  border-radius: 4px;
}
.queue-item.editing {
  padding-left: 8px;
  border-left: 3px solid #f97316;
}
.queue-item-body {
  display: flex;
  align-items: flex-start;
  gap: 4px;
  min-width: 0;
  flex: 1;
}
.queue-editing-tag {
  font-size: 10px;
  padding: 1px 4px;
  border-radius: 4px;
  background: #fff7ed;
  color: #f97316;
  flex-shrink: 0;
}
.queue-hourglass { font-size: 12px; flex-shrink: 0; opacity: 0.5; }
.queue-text {
  font-size: 12px;
  line-height: 1.4;
  color: rgba(0,0,0,0.75);
  overflow: hidden;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}
.queue-actions {
  display: flex;
  gap: 2px;
  flex-shrink: 0;
}
.queue-action-btn {
  width: 20px;
  height: 20px;
  border: none;
  border-radius: 4px;
  background: transparent;
  cursor: pointer;
  font-size: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #6b7280;
}
.queue-action-btn:hover { background: #f3f4f6; }
.queue-action-btn:disabled { opacity: 0.5; cursor: not-allowed; }
.queue-exit-edit {
  width: auto;
  padding: 2px 6px;
  font-size: 10px;
}
.queue-mini-spinner {
  width: 10px;
  height: 10px;
  border: 2px solid #e5e7eb;
  border-top-color: #7c5cfc;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}
@keyframes spin { to { transform: rotate(360deg); } }
</style>
