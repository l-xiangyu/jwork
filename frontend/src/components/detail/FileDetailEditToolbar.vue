<template>
  <div
    v-if="visibleActions.length > 0"
    class="file-detail-edit-toolbar"
    data-testid="detail-edit-toolbar"
  >
    <div class="toolbar-inner">
      <!-- 编辑 / 保存 -->
      <template v-if="showAction('edit')">
        <button
          type="button"
          class="toolbar-btn outline"
          data-testid="edit-toolbar-edit"
          @click="$emit('edit')"
        >
          <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.5">
            <path d="M12 20h9" />
            <path d="M16.5 3.5a2.12 2.12 0 0 1 3 3L7 19l-4 1 1-4Z" />
          </svg>
          <span>编辑</span>
        </button>
      </template>

      <template v-if="showAction('save')">
        <button
          type="button"
          class="toolbar-btn primary"
          data-testid="edit-toolbar-save"
          :disabled="isSaving"
          @click="$emit('save')"
        >
          <span v-if="isSaving" class="spin" />
          <svg v-else viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.5">
            <path d="M19 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11l5 5v11a2 2 0 0 1-2 2z" />
            <polyline points="17 21 17 13 7 13 7 21" />
            <polyline points="7 3 7 8 15 8" />
          </svg>
          <span>{{ isSaving ? '保存中…' : '保存' }}</span>
        </button>
        <button
          v-if="showAction('saveAndExit')"
          type="button"
          class="toolbar-btn outline"
          data-testid="edit-toolbar-save-exit"
          :disabled="isSaving"
          @click="$emit('save-and-exit')"
        >
          <span>保存并退出</span>
        </button>
        <button
          type="button"
          class="toolbar-btn outline"
          data-testid="edit-toolbar-cancel"
          :disabled="isSaving"
          @click="$emit('cancel')"
        >
          <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.5">
            <line x1="18" y1="6" x2="6" y2="18" />
            <line x1="6" y1="6" x2="18" y2="18" />
          </svg>
          <span>取消</span>
        </button>
      </template>

      <span v-if="showDividerAfterEdit" class="toolbar-divider" />

      <!-- AI 编辑 -->
      <div v-if="showAction('aiEdit')" class="ai-edit-wrap" data-testid="edit-toolbar-ai-edit">
        <button
          type="button"
          class="toolbar-btn ai"
          @click="aiMenuOpen = !aiMenuOpen"
        >
          <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.5">
            <path d="M12 3l1.5 4.5L18 9l-4.5 1.5L12 15l-1.5-4.5L6 9l4.5-1.5L12 3z" />
            <path d="M5 19l1 3 1-3 3-1-3-1-1-3-1 3-3 1z" />
          </svg>
          <span>AI 编辑</span>
          <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2">
            <polyline points="6 9 12 15 18 9" />
          </svg>
        </button>
        <div v-if="aiMenuOpen" class="ai-menu" data-testid="edit-toolbar-ai-menu">
          <button
            v-for="item in aiMenuItems"
            :key="item.key"
            type="button"
            class="ai-menu-item"
            :data-testid="'edit-toolbar-ai-' + item.key"
            @click="onAiEditItem(item)"
          >
            <span class="ai-menu-label">{{ item.label }}</span>
            <span class="ai-menu-desc">{{ item.description }}</span>
          </button>
        </div>
      </div>

      <!-- 导出 -->
      <div v-if="showAction('export')" class="export-wrap" data-testid="edit-toolbar-export">
        <button
          type="button"
          class="toolbar-btn outline"
          :disabled="isExporting"
          @click="exportMenuOpen = !exportMenuOpen"
        >
          <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.5">
            <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4" />
            <polyline points="7 10 12 15 17 10" />
            <line x1="12" y1="15" x2="12" y2="3" />
          </svg>
          <span>{{ isExporting ? '导出中…' : '导出' }}</span>
        </button>
        <div v-if="exportMenuOpen" class="export-menu" data-testid="edit-toolbar-export-menu">
          <button
            v-for="item in exportMenuItems"
            :key="item.key"
            type="button"
            class="export-menu-item"
            :data-testid="'edit-toolbar-export-' + item.key"
            @click="onExportItem(item.key)"
          >
            <span v-if="item.key === 'source'" class="slice-icon" aria-hidden="true" />
            <span>{{ item.label }}</span>
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<script>
import {
  resolveEditToolbarActions,
  buildAiEditMenuItems,
  buildExportMenuItems,
} from '@/utils/fileDetailEditToolbar'

export default {
  name: 'FileDetailEditToolbar',
  props: {
    previewType: { type: String, default: 'text' },
    fileName: { type: String, default: '' },
    filePath: { type: String, default: '' },
    isEditMode: { type: Boolean, default: false },
    isSaving: { type: Boolean, default: false },
    isExporting: { type: Boolean, default: false },
    allowEdit: { type: Boolean, default: true },
    isNewestFileVersion: { type: Boolean, default: true },
  },
  data() {
    return {
      aiMenuOpen: false,
      exportMenuOpen: false,
    }
  },
  computed: {
    visibleActions() {
      return resolveEditToolbarActions(this.previewType, {
        isEditMode: this.isEditMode,
        allowEdit: this.allowEdit,
        isNewestFileVersion: this.isNewestFileVersion,
      })
    },
    aiMenuItems() {
      return buildAiEditMenuItems({
        fileName: this.fileName,
        filePath: this.filePath,
      })
    },
    exportMenuItems() {
      return buildExportMenuItems(this.previewType)
    },
    showDividerAfterEdit() {
      return (
        (this.showAction('edit') || this.showAction('save')) &&
        (this.showAction('aiEdit') || this.showAction('export'))
      )
    },
  },
  watch: {
    isEditMode() {
      this.aiMenuOpen = false
      this.exportMenuOpen = false
    },
    previewType() {
      this.aiMenuOpen = false
      this.exportMenuOpen = false
    },
  },
  mounted() {
    this._docClick = (e) => {
      if (!this.$el.contains(e.target)) {
        this.aiMenuOpen = false
        this.exportMenuOpen = false
      }
    }
    document.addEventListener('click', this._docClick)
  },
  beforeDestroy() {
    document.removeEventListener('click', this._docClick)
  },
  methods: {
    showAction(key) {
      return this.visibleActions.includes(key)
    },
    onAiEditItem(item) {
      this.aiMenuOpen = false
      this.$emit('ai-edit', { key: item.key, prompt: item.prompt })
    },
    onExportItem(key) {
      this.exportMenuOpen = false
      this.$emit('export', { format: key })
    },
  },
}
</script>

<style scoped>
.file-detail-edit-toolbar {
  flex-shrink: 0;
  border-bottom: 1px solid #e8e8ec;
  background: #fafafa;
}
.toolbar-inner {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  flex-wrap: nowrap;
  gap: 4px;
  min-height: 40px;
  padding: 4px 10px;
  overflow-x: auto;
}
.toolbar-divider {
  width: 1px;
  height: 16px;
  margin: 0 4px;
  background: #e5e7eb;
  flex-shrink: 0;
}
.toolbar-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 28px;
  padding: 0 10px;
  border-radius: 8px;
  border: 1px solid transparent;
  font-size: 12px;
  cursor: pointer;
  white-space: nowrap;
  flex-shrink: 0;
}
.toolbar-btn.outline {
  background: #fff;
  border-color: #e5e7eb;
  color: #333;
}
.toolbar-btn.outline:hover:not(:disabled) {
  background: #f5f5f7;
}
.toolbar-btn.primary {
  background: #7c5cfc;
  color: #fff;
  border-color: #7c5cfc;
}
.toolbar-btn.primary:hover:not(:disabled) {
  background: #6b4ce0;
}
.toolbar-btn.ai {
  background: linear-gradient(135deg, #261f46, #241ad6, #a517fd);
  color: #fff;
  border: none;
}
.toolbar-btn.ai:hover {
  opacity: 0.92;
}
.toolbar-btn:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}
.spin {
  width: 14px;
  height: 14px;
  border: 2px solid rgba(255, 255, 255, 0.35);
  border-top-color: #fff;
  border-radius: 50%;
  animation: spin 0.7s linear infinite;
}
@keyframes spin {
  to { transform: rotate(360deg); }
}
.ai-edit-wrap,
.export-wrap {
  position: relative;
}
.ai-menu,
.export-menu {
  position: absolute;
  top: calc(100% + 4px);
  right: 0;
  z-index: 50;
  min-width: 220px;
  padding: 4px;
  background: #fff;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  box-shadow: 0 8px 24px rgba(0, 0, 0, 0.1);
}
.ai-menu-item,
.export-menu-item {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 2px;
  width: 100%;
  padding: 8px 10px;
  border: none;
  border-radius: 6px;
  background: transparent;
  text-align: left;
  cursor: pointer;
}
.ai-menu-item:hover,
.export-menu-item:hover {
  background: #f5f5f7;
}
.ai-menu-label {
  font-size: 13px;
  font-weight: 500;
  color: #1a1a2e;
}
.ai-menu-desc {
  font-size: 11px;
  color: #888;
}
.export-menu-item {
  flex-direction: row;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  color: #333;
}
.slice-icon {
  width: 16px;
  height: 16px;
  flex-shrink: 0;
  background: #fa5c26;
  border-radius: 2px;
  position: relative;
}
.slice-icon::after {
  content: '';
  position: absolute;
  inset: 4px 3px;
  border: 1.5px solid #fff;
  border-radius: 1px;
}
</style>
