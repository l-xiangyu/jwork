<template>
  <div
    class="file-detail-viewer"
    :class="{ 'is-fullscreen': isFullscreen }"
    data-testid="file-detail-viewer"
  >
    <file-detail-tab-bar
      v-if="showTabBar"
      :tabs="tabs"
      :active-tab-id="activeTabId"
      @select="onSelectTab"
      @close="onCloseTab"
      @close-all="onCloseAll"
      @context-action="onContextAction"
    />

    <div class="file-detail-content">
      <template v-if="activeTab">
        <file-detail-header
          :file-name="headerFileName"
          :preview-type="headerPreviewType"
          :view-mode="viewMode"
          :is-fullscreen="isFullscreen"
          :is-favorited="isFavorited"
          :can-navigate-prev="canNavigatePrev"
          :can-navigate-next="canNavigateNext"
          :is-newest-file-version="isNewestFileVersion"
          :file-version="fileVersion"
          :file-versions-list="fileVersionsList"
          :allow-edit="allowEdit"
          :is-edit-mode="isEditMode"
          @prev="onNavigatePrev"
          @next="onNavigateNext"
          @view-mode-change="onViewModeChange"
          @refresh="onRefresh"
          @download="onDownload"
          @copy="onCopy"
          @share="onShare"
          @favorite="onFavorite"
          @fullscreen="toggleFullscreen"
          @close="onCloseTab(activeTabId)"
          @return-latest="onReturnLatest"
          @rollback="onRollback"
        />
        <file-detail-edit-toolbar
          v-if="showEditToolbar"
          :preview-type="headerPreviewType"
          :file-name="headerFileName"
          :file-path="activeFilePath"
          :is-edit-mode="isEditMode"
          :is-saving="isSaving"
          :is-exporting="isExporting"
          :allow-edit="allowEdit"
          :is-newest-file-version="isNewestFileVersion"
          @edit="onStartEdit"
          @save="onSaveEdit(false)"
          @save-and-exit="onSaveEdit(true)"
          @cancel="onCancelEdit"
          @ai-edit="onAiEdit"
          @export="onExport"
        />
        <topic-detail-panel
          ref="detailPanel"
          :key="activeTab.id + '-' + activeTab.refreshKey"
          :file="activeTab.file"
          :view-mode="viewMode"
          :is-edit-mode="isEditMode"
          @content-change="onContentChange"
          @cancel-edit="onCancelEdit"
        />
      </template>
      <detail-empty-state v-else />
    </div>

    <file-share-dialog
      :visible.sync="shareDialogVisible"
      :files="shareFiles"
      :loading="shareLoading"
      @submit="onShareSubmit"
    />
    <file-share-success-dialog
      :visible.sync="shareSuccessVisible"
      :share-data="shareSuccessData"
      @close="shareSuccessData = null"
    />
  </div>
</template>

<script>
import FileDetailTabBar from './FileDetailTabBar.vue'
import FileDetailHeader from './FileDetailHeader.vue'
import FileDetailEditToolbar from './FileDetailEditToolbar.vue'
import DetailEmptyState from './DetailEmptyState.vue'
import TopicDetailPanel from '@/components/topic/TopicDetailPanel.vue'
import FileShareDialog from '@/components/file-tree/FileShareDialog.vue'
import FileShareSuccessDialog from '@/components/file-tree/FileShareSuccessDialog.vue'
import { resolveFilePreview } from '@/utils/filePreview'
import { submitFileShare } from '@/services/file/FileShareService'
import { saveWorkspaceFileContent } from '@/services/file/FileSaveService'
import { supportsEditToolbar } from '@/utils/fileDetailEditToolbar'
import {
  openFileTab,
  closeFileTab,
  switchToTab,
  closeOtherTabs,
  closeTabsToRight,
  refreshTab,
  refreshAllTabs,
  getActiveTab,
  hasDirtyTabs,
  resolveTabTitle,
} from '@/utils/fileDetailTabs'
import {
  flattenFileTree,
  getAdjacentFiles,
  resolveFileKey,
} from '@/utils/fileDetailHeader'

const FAVORITE_STORAGE_KEY = 'magicai_file_favorites'

export default {
  name: 'FileDetailViewer',
  components: {
    FileDetailTabBar,
    FileDetailHeader,
    FileDetailEditToolbar,
    DetailEmptyState,
    TopicDetailPanel,
    FileShareDialog,
    FileShareSuccessDialog,
  },
  props: {
    file: { type: Object, default: null },
    fileList: { type: Array, default: () => [] },
    workspaceId: { type: String, default: '' },
    projectId: { type: String, default: '' },
    allowEdit: { type: Boolean, default: true },
  },
  data() {
    return {
      isFullscreen: false,
      tabs: [],
      viewMode: 'desktop',
      favoritePaths: new Set(),
      shareDialogVisible: false,
      shareSuccessVisible: false,
      shareLoading: false,
      shareSuccessData: null,
      shareTargetFile: null,
      fileVersion: null,
      fileVersionsList: [],
      isNewestFileVersion: true,
      isEditMode: false,
      isSaving: false,
      isExporting: false,
    }
  },
  computed: {
    activeTab() {
      return getActiveTab(this.tabs)
    },
    activeTabId() {
      return this.activeTab ? this.activeTab.id : ''
    },
    showTabBar() {
      return this.tabs.length > 0 && !this.isFullscreen
    },
    hasTabs() {
      return this.tabs.length > 0
    },
    navigationList() {
      const fromTree = flattenFileTree(this.fileList)
      if (fromTree.length > 0) return fromTree
      return this.tabs.map((t) => t.file).filter(Boolean)
    },
    navigationState() {
      if (!this.activeTab) {
        return { prev: null, next: null, index: -1, total: 0 }
      }
      return getAdjacentFiles(this.navigationList, this.activeTab.file)
    },
    canNavigatePrev() {
      return !!this.navigationState.prev
    },
    canNavigateNext() {
      return !!this.navigationState.next
    },
    headerFileName() {
      if (!this.activeTab) return ''
      return resolveTabTitle(this.activeTab.file) || this.activeTab.title || ''
    },
    headerPreviewType() {
      if (!this.activeTab) return 'empty'
      return resolveFilePreview(this.activeTab.file).type
    },
    isFavorited() {
      const key = this.activeTab ? resolveFileKey(this.activeTab.file) : ''
      return key ? this.favoritePaths.has(key) : false
    },
    shareFiles() {
      return this.shareTargetFile ? [this.shareTargetFile] : []
    },
    showEditToolbar() {
      return supportsEditToolbar(this.headerPreviewType, {
        allowEdit: this.allowEdit,
        isNewestFileVersion: this.isNewestFileVersion,
      })
    },
    activeFilePath() {
      if (!this.activeTab || !this.activeTab.file) return ''
      const f = this.activeTab.file
      return f.path || f.relative_file_path || ''
    },
    /** 当前文件节点 id（保存/下载用） */
    activeFileId() {
      if (!this.activeTab || !this.activeTab.file) return ''
      const f = this.activeTab.file
      return f.id || f.file_id || ''
    },
  },
  watch: {
    file: {
      immediate: true,
      handler(f) {
        if (f) this.openFile(f)
      },
    },
    tabs: {
      handler(list) {
        if (list.length === 0) {
          if (this.isFullscreen) this.setFullscreen(false)
          this.$emit('close')
        }
      },
    },
    hasTabs: {
      immediate: true,
      handler(val) {
        this.$emit('tabs-change', val)
      },
    },
    activeTabId(id) {
      const tab = this.tabs.find((t) => t.id === id)
      this.$emit('active-file-change', tab ? tab.file : null)
      this.isEditMode = false
      this.viewMode = 'desktop'
      this.resetVersionState()
    },
  },
  mounted() {
    this.loadFavorites()
    this._keydownHandler = (e) => this.onKeydown(e)
    document.addEventListener('keydown', this._keydownHandler)
  },
  beforeDestroy() {
    document.removeEventListener('keydown', this._keydownHandler)
    this.saveFavorites()
  },
  methods: {
    openFile(file) {
      if (!file) return
      this.tabs = openFileTab(this.tabs, file)
    },
    onSelectTab(tabId) {
      this.tabs = switchToTab(this.tabs, tabId)
    },
    async confirmIfDirty() {
      if (!hasDirtyTabs(this.tabs)) return true
      if (typeof window !== 'undefined' && window.confirm) {
        return window.confirm('有未保存的修改，确定关闭吗？')
      }
      return true
    },
    async onCloseTab(tabId) {
      const canClose = await this.confirmIfDirtyForTab(tabId)
      if (!canClose) return
      this.tabs = closeFileTab(this.tabs, tabId)
    },
    async confirmIfDirtyForTab(tabId) {
      const tab = this.tabs.find((t) => t.id === tabId)
      if (!tab || !tab.dirty) return true
      if (typeof window !== 'undefined' && window.confirm) {
        return window.confirm('有未保存的修改，确定关闭吗？')
      }
      return true
    },
    async onCloseAll() {
      const canClose = await this.confirmIfDirty()
      if (!canClose) return
      this.tabs = []
    },
    async onContextAction({ action, tabId }) {
      if (action === 'refresh') {
        if (this.activeTabId !== tabId) {
          this.tabs = switchToTab(this.tabs, tabId)
        }
        this.tabs = refreshTab(this.tabs, tabId)
        return
      }
      if (action === 'close') {
        await this.onCloseTab(tabId)
        return
      }
      if (action === 'close-others') {
        const canClose = await this.confirmIfDirtyExcept(tabId)
        if (!canClose) return
        this.tabs = closeOtherTabs(this.tabs, tabId)
        return
      }
      if (action === 'close-right') {
        const canClose = await this.confirmIfDirtyToRight(tabId)
        if (!canClose) return
        this.tabs = closeTabsToRight(this.tabs, tabId)
        return
      }
      if (action === 'close-all') {
        await this.onCloseAll()
      }
    },
    async confirmIfDirtyExcept(keepTabId) {
      const dirty = this.tabs.filter((t) => t.dirty && t.id !== keepTabId)
      if (dirty.length === 0) return true
      if (typeof window !== 'undefined' && window.confirm) {
        return window.confirm('有未保存的修改，确定关闭吗？')
      }
      return true
    },
    async confirmIfDirtyToRight(tabId) {
      const index = this.tabs.findIndex((t) => t.id === tabId)
      const dirty = this.tabs.slice(index + 1).filter((t) => t.dirty)
      if (dirty.length === 0) return true
      if (typeof window !== 'undefined' && window.confirm) {
        return window.confirm('有未保存的修改，确定关闭吗？')
      }
      return true
    },
    clearAllTabs() {
      return this.onCloseAll()
    },
    markTabDirty(tabId, dirty = true) {
      this.tabs = this.tabs.map((t) => (t.id === tabId ? { ...t, dirty } : t))
    },
    onNavigatePrev() {
      const { prev } = this.navigationState
      if (prev) this.openFile(prev)
    },
    onNavigateNext() {
      const { next } = this.navigationState
      if (next) this.openFile(next)
    },
    onRefresh() {
      if (!this.activeTabId) return
      this.tabs = refreshTab(this.tabs, this.activeTabId)
    },
    /** 对话结束 / 文件树刷新后：重载所有已打开预览 */
    refreshOpenTabs() {
      if (!this.tabs.length) return
      this.tabs = refreshAllTabs(this.tabs)
    },
    onDownload() {
      const panel = this.$refs.detailPanel
      if (panel && panel.triggerDownload) {
        panel.triggerDownload()
      }
    },
    async onCopy() {
      const panel = this.$refs.detailPanel
      if (!panel || !panel.getCopyText) return
      const text = await panel.getCopyText()
      if (!text) {
        this.$message && this.$message.warning('无可复制内容')
        return
      }
      try {
        await navigator.clipboard.writeText(text)
        this.$message && this.$message.success('已复制')
      } catch (e) {
        this.$message && this.$message.error('复制失败')
      }
    },
    onShare() {
      if (!this.activeTab) return
      this.shareTargetFile = this.activeTab.file
      this.shareDialogVisible = true
    },
    async onShareSubmit(payload) {
      if (!this.shareTargetFile) return
      if (!this.workspaceId || !this.projectId) {
        this.$message && this.$message.warning('缺少工作区或项目信息，无法分享')
        return
      }
      this.shareLoading = true
      try {
        const data = await submitFileShare({
          workspace: this.workspaceId,
          projectFolder: this.projectId,
          shareType: payload.shareType,
          password: payload.password,
          filePaths: payload.filePaths,
        })
        this.shareDialogVisible = false
        this.shareSuccessData = data
        this.shareSuccessVisible = true
      } catch (e) {
        const msg = (e && e.message) || '分享失败'
        this.$message && this.$message.error(msg)
      } finally {
        this.shareLoading = false
      }
    },
    onFavorite() {
      const key = this.activeTab ? resolveFileKey(this.activeTab.file) : ''
      if (!key) return
      if (this.favoritePaths.has(key)) {
        this.favoritePaths.delete(key)
        this.$message && this.$message.success('已取消收藏')
      } else {
        this.favoritePaths.add(key)
        this.$message && this.$message.success('已收藏')
      }
      this.favoritePaths = new Set(this.favoritePaths)
      this.saveFavorites()
    },
    onReturnLatest() {
      this.resetVersionState()
      this.onRefresh()
    },
    onRollback(version) {
      this.$message && this.$message.info(`回滚到版本 v${version}（待后端 API 接入）`)
    },
    resetVersionState() {
      this.fileVersion = null
      this.isNewestFileVersion = true
      this.fileVersionsList = []
    },
    loadFavorites() {
      try {
        const raw = localStorage.getItem(FAVORITE_STORAGE_KEY)
        const list = raw ? JSON.parse(raw) : []
        this.favoritePaths = new Set(Array.isArray(list) ? list : [])
      } catch (e) {
        this.favoritePaths = new Set()
      }
    },
    saveFavorites() {
      try {
        localStorage.setItem(FAVORITE_STORAGE_KEY, JSON.stringify([...this.favoritePaths]))
      } catch (e) { /* ignore */ }
    },
    onKeydown(e) {
      if (e.key === 'Escape' && this.isFullscreen) {
        e.preventDefault()
        this.setFullscreen(false)
        return
      }
      if (!this.activeTab || this.isFullscreen) return
      const tag = (e.target && e.target.tagName) || ''
      if (tag === 'INPUT' || tag === 'TEXTAREA' || (e.target && e.target.isContentEditable)) {
        if (this.isEditMode && (e.metaKey || e.ctrlKey) && e.key === 's') {
          e.preventDefault()
          if (e.shiftKey) {
            this.onSaveEdit(true)
          } else {
            this.onSaveEdit(false)
          }
        }
        return
      }

      if (e.key === '[' && !e.metaKey && !e.ctrlKey && !e.altKey) {
        e.preventDefault()
        this.onNavigatePrev()
      } else if (e.key === ']' && !e.metaKey && !e.ctrlKey && !e.altKey) {
        e.preventDefault()
        this.onNavigateNext()
      }
    },
    toggleFullscreen() {
      this.setFullscreen(!this.isFullscreen)
    },
    setFullscreen(val) {
      const next = !!val
      if (this.isFullscreen === next) return
      this.isFullscreen = next
      this.$emit('fullscreen-change', next)
    },
    onViewModeChange(mode) {
      if (this.isEditMode) this.onCancelEdit()
      this.viewMode = mode
    },
    onStartEdit() {
      if (!this.showEditToolbar) return
      this.isEditMode = true
    },
    onCancelEdit() {
      this.isEditMode = false
      if (this.activeTabId) {
        this.markTabDirty(this.activeTabId, false)
      }
    },
    onContentChange({ dirty }) {
      if (this.activeTabId) {
        this.markTabDirty(this.activeTabId, !!dirty)
      }
    },
    async onSaveEdit(exitAfter = false) {
      const panel = this.$refs.detailPanel
      if (!panel || this.isSaving) return
      const fileId = this.activeFileId
      if (!fileId) {
        this.$message && this.$message.warning('无法保存：缺少文件 id')
        return
      }
      const content = panel.getEditContent ? panel.getEditContent() : ''
      this.isSaving = true
      try {
        await saveWorkspaceFileContent(fileId, content)
        if (panel.markSaved) panel.markSaved(content)
        if (this.activeTabId) this.markTabDirty(this.activeTabId, false)
        this.$message && this.$message.success('保存成功')
        if (exitAfter) {
          this.isEditMode = false
        }
      } catch (e) {
        const msg = (e && e.message) || '保存失败'
        this.$message && this.$message.error(msg)
      } finally {
        this.isSaving = false
      }
    },
    onAiEdit({ prompt }) {
      this.$emit('ai-edit-request', {
        file: this.activeTab ? this.activeTab.file : null,
        prompt,
      })
      this.$message && this.$message.info('已将 AI 编辑指令发送到对话区')
    },
    async onExport({ format }) {
      const panel = this.$refs.detailPanel
      if (format === 'source') {
        if (panel && panel.triggerDownload) panel.triggerDownload()
        return
      }
      if (format === 'pptx') {
        if (panel && panel.triggerDownload) panel.triggerDownload()
        return
      }
      if (format === 'pdf-slice' || format === 'pdf-full') {
        this.$message && this.$message.info(
          format === 'pdf-slice' ? 'PDF 分页导出（待接入 pdf-export）' : 'PDF 整页导出（待接入 pdf-export）',
        )
        return
      }
    },
  },
}
</script>

<style scoped>
.file-detail-viewer {
  height: 100%;
  display: flex;
  flex-direction: column;
  min-height: 0;
}
.file-detail-viewer.is-fullscreen {
  position: fixed;
  inset: 0;
  z-index: 9999;
  width: 100vw;
  height: 100vh;
  background: #fff;
  border-radius: 0;
}
.file-detail-content {
  flex: 1;
  min-height: 0;
  overflow: hidden;
  display: flex;
  flex-direction: column;
}
</style>
