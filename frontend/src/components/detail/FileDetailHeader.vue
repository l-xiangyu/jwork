<template>
  <div class="file-detail-header-wrap">
    <div class="file-detail-header" data-testid="detail-header">
      <div class="header-left">
        <div class="nav-group" data-testid="detail-header-nav">
          <button
            type="button"
            class="nav-btn"
            title="上一个文件"
            data-testid="detail-header-prev"
            :disabled="!canNavigatePrev"
            @click="$emit('prev')"
          >
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2">
              <polyline points="15 18 9 12 15 6" />
            </svg>
          </button>
          <button
            type="button"
            class="nav-btn"
            title="下一个文件"
            data-testid="detail-header-next"
            :disabled="!canNavigateNext"
            @click="$emit('next')"
          >
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2">
              <polyline points="9 18 15 12 9 6" />
            </svg>
          </button>
        </div>
        <span class="file-name" :title="fileName" data-testid="detail-header-filename">{{ fileName }}</span>
      </div>

      <div class="header-actions" data-testid="detail-header-actions">
        <view-mode-switcher
          v-if="showViewMode"
          :view-mode="viewMode"
          @change="$emit('view-mode-change', $event)"
        />
        <span v-if="showViewMode" class="action-divider" />

        <button
          v-if="showAction('refresh')"
          type="button"
          class="action-btn"
          title="刷新"
          data-testid="detail-header-action-refresh"
          @click="$emit('refresh')"
        >
          <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.5">
            <path d="M21 12a9 9 0 1 1-3-6.7" />
            <polyline points="21 3 21 9 15 9" />
          </svg>
          <span class="action-text">刷新</span>
        </button>

        <button
          v-if="showAction('download')"
          type="button"
          class="action-btn"
          title="下载"
          data-testid="detail-header-action-download"
          @click="$emit('download')"
        >
          <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.5">
            <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4" />
            <polyline points="7 10 12 15 17 10" />
            <line x1="12" y1="15" x2="12" y2="3" />
          </svg>
          <span class="action-text">下载</span>
        </button>

        <button
          v-if="showAction('copy')"
          type="button"
          class="action-btn"
          title="复制"
          data-testid="detail-header-action-copy"
          @click="$emit('copy')"
        >
          <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.5">
            <rect x="9" y="9" width="13" height="13" rx="2" />
            <path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1" />
          </svg>
          <span class="action-text">复制</span>
        </button>

        <button
          v-if="showAction('share')"
          type="button"
          class="action-btn"
          title="分享"
          data-testid="detail-header-action-share"
          @click="$emit('share')"
        >
          <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.5">
            <circle cx="18" cy="5" r="3" />
            <circle cx="6" cy="12" r="3" />
            <circle cx="18" cy="19" r="3" />
            <line x1="8.59" y1="13.51" x2="15.42" y2="17.49" />
            <line x1="15.41" y1="6.51" x2="8.59" y2="10.49" />
          </svg>
          <span class="action-text">分享</span>
        </button>

        <button
          v-if="showAction('favorite')"
          type="button"
          class="action-btn"
          :class="{ favorited: isFavorited }"
          title="收藏"
          data-testid="detail-header-action-favorite"
          @click="$emit('favorite')"
        >
          <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.5">
            <polygon points="12 2 15.09 8.26 22 9.27 17 14.14 18.18 21.02 12 17.77 5.82 21.02 7 14.14 2 9.27 8.91 8.26 12 2" />
          </svg>
          <span class="action-text">收藏</span>
        </button>

        <button
          v-if="showAction('fullscreen')"
          type="button"
          class="action-btn"
          :title="isFullscreen ? '退出全屏' : '全屏'"
          data-testid="detail-header-action-fullscreen"
          @click="$emit('fullscreen')"
        >
          <svg v-if="!isFullscreen" viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.5">
            <path d="M8 3H5a2 2 0 0 0-2 2v3m18 0V5a2 2 0 0 0-2-2h-3m0 18h3a2 2 0 0 0 2-2v-3M3 16v3a2 2 0 0 0 2 2h3" />
          </svg>
          <svg v-else viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.5">
            <path d="M8 3v3a2 2 0 0 1-2 2H3m18 0h-3a2 2 0 0 1-2-2V3m0 18v-3a2 2 0 0 1 2-2h3M3 16h3a2 2 0 0 1 2 2v3" />
          </svg>
          <span class="action-text">{{ isFullscreen ? '退出全屏' : '全屏' }}</span>
        </button>

        <button
          v-if="showAction('close')"
          type="button"
          class="action-btn"
          title="关闭"
          data-testid="detail-header-action-close"
          @click="$emit('close')"
        >
          <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.5">
            <line x1="18" y1="6" x2="6" y2="18" />
            <line x1="6" y1="6" x2="18" y2="18" />
          </svg>
          <span class="action-text">关闭</span>
        </button>
      </div>
    </div>

    <history-version-banner
      :file-versions-list="fileVersionsList"
      :file-version="fileVersion"
      :is-newest-file-version="isNewestFileVersion"
      :allow-edit="allowEdit"
      @return-latest="$emit('return-latest')"
      @rollback="$emit('rollback', $event)"
    />
  </div>
</template>

<script>
import ViewModeSwitcher from './ViewModeSwitcher.vue'
import HistoryVersionBanner from './HistoryVersionBanner.vue'
import { resolveVisibleActions, supportsViewModeToggle } from '@/utils/fileDetailHeader'

export default {
  name: 'FileDetailHeader',
  components: { ViewModeSwitcher, HistoryVersionBanner },
  props: {
    fileName: { type: String, default: '' },
    previewType: { type: String, default: 'empty' },
    viewMode: { type: String, default: 'desktop' },
    isFullscreen: { type: Boolean, default: false },
    isFavorited: { type: Boolean, default: false },
    canNavigatePrev: { type: Boolean, default: false },
    canNavigateNext: { type: Boolean, default: false },
    isEditMode: { type: Boolean, default: false },
    allowEdit: { type: Boolean, default: true },
    isNewestFileVersion: { type: Boolean, default: true },
    fileVersion: { type: [Number, String], default: null },
    fileVersionsList: { type: Array, default: () => [] },
  },
  computed: {
    visibleActions() {
      return resolveVisibleActions(this.previewType, {
        isEditMode: this.isEditMode,
        isNewestFileVersion: this.isNewestFileVersion,
        allowEdit: this.allowEdit,
      })
    },
    showViewMode() {
      return this.visibleActions.includes('viewMode') && supportsViewModeToggle(this.previewType, this.isEditMode)
    },
  },
  methods: {
    showAction(key) {
      return this.visibleActions.includes(key)
    },
  },
}
</script>

<style scoped>
.file-detail-header-wrap {
  flex-shrink: 0;
}
.file-detail-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  height: 44px;
  padding: 0 10px;
  border-bottom: 1px solid #e8e8ec;
  background: #fff;
}
.header-left {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  flex: 1;
}
.nav-group {
  display: flex;
  align-items: center;
  gap: 2px;
  flex-shrink: 0;
}
.nav-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  border: none;
  border-radius: 6px;
  background: transparent;
  color: #666;
  cursor: pointer;
}
.nav-btn:hover:not(:disabled) {
  background: #f5f5f7;
  color: #333;
}
.nav-btn:disabled {
  opacity: 0.35;
  cursor: not-allowed;
}
.file-name {
  font-size: 14px;
  font-weight: 500;
  color: #1a1a2e;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.header-actions {
  display: flex;
  align-items: center;
  gap: 2px;
  flex-shrink: 0;
}
.action-divider {
  width: 1px;
  height: 16px;
  margin: 0 4px;
  background: #e5e7eb;
}
.action-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 28px;
  padding: 0 6px;
  border: none;
  border-radius: 6px;
  background: transparent;
  color: #555;
  font-size: 12px;
  cursor: pointer;
}
.action-btn:hover {
  background: #f5f5f7;
  color: #333;
}
.action-btn.favorited {
  color: #f59e0b;
}
.action-text {
  display: none;
}
@media (min-width: 900px) {
  .action-text {
    display: inline;
  }
}
</style>
