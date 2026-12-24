<template>
  <!-- 对齐原版 TopicFilesButton/components/EmptyState.tsx -->
  <div class="file-tree-empty" data-testid="file-tree-empty">
    <div class="empty-header">
      <div class="empty-icon" aria-hidden="true">
        <svg viewBox="0 0 24 24" width="24" height="24" fill="none" stroke="currentColor" stroke-width="1.5">
          <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z" />
          <path d="M14 2v6h6" />
          <path d="M9 13h6" />
          <path d="M9 17h4" />
        </svg>
      </div>
      <p class="empty-title">暂无项目文件</p>
      <p v-if="allowEdit" class="empty-description">
        可上传本地文件，或由 AI 生成（如 PPT）后自动出现在此处
      </p>
    </div>
    <div v-if="allowEdit" class="empty-actions">
      <file-menu-dropdown
        :on-add-file="onAddFile"
      >
        <button type="button" class="action-btn primary" data-testid="file-empty-create-button">
          添加文件
        </button>
      </file-menu-dropdown>
      <button
        type="button"
        class="action-btn outline"
        data-testid="file-empty-upload-button"
        @click="$emit('upload')"
      >
        上传文件
      </button>
    </div>
  </div>
</template>

<script>
import FileMenuDropdown from './FileMenuDropdown.vue'

export default {
  name: 'FileTreeEmptyState',
  components: {
    FileMenuDropdown,
  },
  props: {
    allowEdit: {
      type: Boolean,
      default: true,
    },
    onAddFile: {
      type: Function,
      default: null,
    },
  },
}
</script>

<style scoped>
.file-tree-empty {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  margin: 8px;
  padding: 24px;
  border: 1px dashed #e4e4e7;
  border-radius: 12px;
  text-align: center;
  overflow: auto;
}

.empty-header {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
}

.empty-icon {
  width: 48px;
  height: 48px;
  border: 1px solid #e4e4e7;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #18181b;
  background: transparent;
}

.empty-title {
  margin: 0;
  font-size: 16px;
  font-weight: 600;
  line-height: 24px;
  color: #18181b;
}

.empty-description {
  margin: 0;
  max-width: 240px;
  font-size: 13px;
  line-height: 20px;
  color: #71717a;
}

.empty-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: center;
  gap: 12px;
  margin-top: 20px;
}

.action-btn {
  border-radius: 8px;
  padding: 8px 16px;
  font-size: 13px;
  line-height: 20px;
  cursor: pointer;
}

.action-btn.primary {
  border: 1px solid #18181b;
  background: #18181b;
  color: #fff;
}

.action-btn.primary:hover {
  background: #27272a;
}

.action-btn.outline {
  border: 1px solid #e4e4e7;
  background: #fff;
  color: #18181b;
}

.action-btn.outline:hover {
  background: #f4f4f5;
}
</style>
