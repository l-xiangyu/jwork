<template>
  <!--
    文件树选择模式头部 — G-3
    对齐原版 TopicFilesButton/components/SelectModeHeader.tsx
  -->
  <div class="file-tree-select-header" data-testid="file-tree-select-header">
    <span class="select-count" data-testid="file-select-count">
      已选 {{ selectedCount }}/{{ totalCount }}
    </span>
    <div class="select-actions">
      <button
        type="button"
        class="action-btn"
        data-testid="file-select-all-button"
        :disabled="totalCount === 0"
        @click="$emit('select-all')"
      >
        全选
      </button>
      <button
        type="button"
        class="action-btn"
        data-testid="file-select-invert-button"
        :disabled="totalCount === 0"
        @click="$emit('invert-selection')"
      >
        反选
      </button>
      <button
        type="button"
        class="action-btn cancel-btn"
        data-testid="file-select-cancel-button"
        @click="$emit('cancel')"
      >
        取消
      </button>
    </div>
  </div>
</template>

<script>
export default {
  name: 'FileTreeSelectModeHeader',
  props: {
    selectedCount: {
      type: Number,
      default: 0,
    },
    totalCount: {
      type: Number,
      default: 0,
    },
  },
}
</script>

<style scoped>
.file-tree-select-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 32px;
  padding: 0 8px 0 16px;
  flex-shrink: 0;
  gap: 8px;
}

.select-count {
  font-size: 13px;
  font-weight: 500;
  color: #18181b;
  white-space: nowrap;
}

.select-actions {
  display: flex;
  align-items: center;
  gap: 4px;
}

.action-btn {
  border: none;
  border-radius: 6px;
  background: transparent;
  padding: 2px 8px;
  font-size: 12px;
  line-height: 20px;
  color: #3f3f46;
  cursor: pointer;
}

.action-btn:hover:not(:disabled) {
  background: #f4f4f5;
  color: #18181b;
}

.action-btn:disabled {
  opacity: 0.45;
  cursor: default;
}

.cancel-btn {
  color: #71717a;
}
</style>
