<template>
  <!--
    文件树正常模式头部 — G-1
    对齐原版 TopicFilesButton/components/NormalModeHeader.tsx
  -->
  <div class="file-tree-normal-header" data-testid="file-tree-normal-header">
    <p class="header-title">{{ title }}</p>
    <div class="header-actions">
      <button
        v-if="allowEdit"
        type="button"
        class="icon-btn"
        title="搜索"
        data-testid="file-header-search-button"
        aria-label="搜索"
        @click="$emit('search')"
      >
        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2">
          <circle cx="11" cy="11" r="8" />
          <line x1="21" y1="21" x2="16.65" y2="16.65" />
        </svg>
      </button>

      <file-menu-dropdown
        v-if="allowEdit"
        :on-add-file="onAddFile"
      >
        <button
          type="button"
          class="icon-btn"
          title="添加文件"
          data-testid="file-header-add-file-button"
          aria-label="添加文件"
        >
          <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2">
            <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z" />
            <polyline points="14 2 14 8 20 8" />
            <line x1="12" y1="18" x2="12" y2="12" />
            <line x1="9" y1="15" x2="15" y2="15" />
          </svg>
        </button>
      </file-menu-dropdown>

      <button
        v-if="allowEdit"
        type="button"
        class="icon-btn"
        title="添加文件夹"
        data-testid="file-header-add-folder-button"
        aria-label="添加文件夹"
        @click="$emit('add-folder')"
      >
        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2">
          <path d="M22 19a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h5l2 3h9a2 2 0 0 1 2 2z" />
          <line x1="12" y1="11" x2="12" y2="17" />
          <line x1="9" y1="14" x2="15" y2="14" />
        </svg>
      </button>

      <upload-menu-dropdown
        v-if="allowEdit"
        :on-upload-file="onUploadFile"
        :on-upload-folder="onUploadFolder"
      >
        <button
          type="button"
          class="icon-btn"
          title="上传"
          data-testid="file-header-upload-button"
          aria-label="上传"
        >
          <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2">
            <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4" />
            <polyline points="17 8 12 3 7 8" />
            <line x1="12" y1="3" x2="12" y2="15" />
          </svg>
        </button>
      </upload-menu-dropdown>

      <button
        type="button"
        class="icon-btn"
        title="刷新"
        data-testid="file-header-refresh-button"
        aria-label="刷新"
        :disabled="refreshLoading"
        @click="$emit('refresh')"
      >
        <svg
          viewBox="0 0 24 24"
          width="16"
          height="16"
          fill="none"
          stroke="currentColor"
          stroke-width="2"
          :class="{ spinning: refreshLoading }"
        >
          <path d="M23 4v6h-6M1 20v-6h6" />
          <path d="M3.51 9a9 9 0 0 1 14.85-3.36L23 10M1 14l4.64 4.36A9 9 0 0 0 20.49 15" />
        </svg>
      </button>

      <button
        v-if="allowEdit"
        type="button"
        class="icon-btn"
        title="选择文件"
        data-testid="file-header-select-mode-button"
        aria-label="选择文件"
        @click="$emit('enter-select-mode')"
      >
        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2">
          <rect x="3" y="3" width="18" height="18" rx="2" />
          <path d="m9 12 2 2 4-4" />
        </svg>
      </button>
    </div>
  </div>
</template>

<script>
import FileMenuDropdown from './FileMenuDropdown.vue'
import UploadMenuDropdown from './UploadMenuDropdown.vue'

export default {
  name: 'FileTreeNormalModeHeader',
  components: {
    FileMenuDropdown,
    UploadMenuDropdown,
  },
  props: {
    title: {
      type: String,
      default: '项目文件',
    },
    allowEdit: {
      type: Boolean,
      default: true,
    },
    refreshLoading: {
      type: Boolean,
      default: false,
    },
    onAddFile: {
      type: Function,
      default: null,
    },
    onUploadFile: {
      type: Function,
      default: null,
    },
    onUploadFolder: {
      type: Function,
      default: null,
    },
  },
}
</script>

<style scoped>
.file-tree-normal-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 32px;
  padding: 0 8px 0 16px;
  flex-shrink: 0;
}

.header-title {
  margin: 0;
  font-size: 14px;
  font-weight: 600;
  line-height: 16px;
  color: #18181b;
  white-space: nowrap;
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 4px;
}

.icon-btn {
  width: 24px;
  height: 24px;
  border: none;
  border-radius: 6px;
  background: transparent;
  color: #18181b;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 0;
}

.icon-btn:hover:not(:disabled) {
  background: #f4f4f5;
}

.icon-btn:disabled {
  cursor: default;
  opacity: 0.7;
}

.spinning {
  animation: spin 0.8s linear infinite;
}

@keyframes spin {
  from { transform: rotate(0deg); }
  to { transform: rotate(360deg); }
}
</style>
