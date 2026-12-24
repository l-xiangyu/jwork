<template>
  <div class="file-tree">
    <file-tree-normal-mode-header
      v-if="headerMode === 'normal'"
      :refresh-loading="refreshLoading"
      :allow-edit="allowEdit"
      :on-add-file="handleAddFile"
      :on-upload-file="triggerUpload"
      :on-upload-folder="triggerUploadFolder"
      @refresh="handleRefresh"
      @search="enterSearchMode"
      @add-folder="handleAddFolder"
      @enter-select-mode="enterSelectMode"
    />

    <file-tree-search-mode-header
      v-else-if="headerMode === 'search'"
      :value="searchQuery"
      @input="onSearchInput"
      @close="exitSearchMode"
    />

    <file-tree-select-mode-header
      v-else-if="headerMode === 'select'"
      :selected-count="selectedFileCount"
      :total-count="totalFileCount"
      @select-all="handleSelectAll"
      @invert-selection="handleInvertSelection"
      @cancel="exitSelectMode"
    />

    <file-tree-loading-state v-if="showContentLoading" />

    <file-tree-empty-state
      v-else-if="!hasVisibleFiles && headerMode !== 'search'"
      :allow-edit="allowEdit"
      :on-add-file="handleAddFile"
      @upload="triggerUpload"
    />

    <div v-else-if="!hasVisibleFiles && headerMode === 'search'" class="tree-search-empty">
      <p>无匹配文件</p>
    </div>

    <div v-else-if="headerMode === 'search'" class="tree-scroll">
      <file-tree-node-list
        :nodes="filteredSearchNodes"
        :selected-path="selectedPath"
        :search-query="searchQuery"
        :expanded-paths="expandedFolders"
        :force-expanded-paths="searchExpandedPaths"
        :show-more-actions="allowEdit"
        :locate-path="locateFlashPath"
        :editing-path="editingPath"
        :inline-edit-value="inlineEditValue"
        :inline-edit-error="inlineEditError"
        :inline-edit-loading="inlineEditLoading"
        @select-file="handleNodeSelect"
        @toggle-folder="toggleFolder"
        @more-action="openContextMenuFromEvent"
        @context-menu="openContextMenuFromEvent"
        @inline-edit-input="inlineEditValue = $event"
        @inline-edit-submit="confirmInlineEdit"
        @inline-edit-cancel="cancelInlineEdit"
      />
    </div>

    <div v-else-if="headerMode === 'select'" class="tree-scroll">
      <file-tree-node-list
        select-mode
        :nodes="fullTreeRoots"
        :selected-path="selectedPath"
        :expanded-paths="expandedFolders"
        :selected-paths-map="selectedFilePaths"
        :show-more-actions="false"
        @toggle-folder="toggleFolder"
        @toggle-selection="handleToggleSelection"
      />
    </div>

    <div
      v-else
      class="tree-scroll"
      :class="{ 'drag-over-root': dragOverRoot }"
      data-testid="file-tree-normal-body"
      @dragenter.prevent="onTreeAreaDragEnter"
      @dragleave="onTreeAreaDragLeave"
      @dragover.prevent="onTreeAreaDragOver"
      @drop.prevent="onTreeAreaDrop"
    >
      <file-tree-node-list
        :nodes="displayTreeRoots"
        :selected-path="selectedPath"
        :expanded-paths="expandedFolders"
        :show-more-actions="allowEdit"
        :locate-path="locateFlashPath"
        :editing-path="editingPath"
        :inline-edit-value="inlineEditValue"
        :inline-edit-error="inlineEditError"
        :inline-edit-loading="inlineEditLoading"
        :drag-enabled="allowEdit && headerMode === 'normal'"
        :dragging-paths="draggingPaths"
        :drop-target-path="dropTargetPath"
        :root-dir="fileDir"
        @select-file="handleNodeSelect"
        @toggle-folder="toggleFolder"
        @more-action="openContextMenuFromEvent"
        @context-menu="openContextMenuFromEvent"
        @inline-edit-input="inlineEditValue = $event"
        @inline-edit-submit="confirmInlineEdit"
        @inline-edit-cancel="cancelInlineEdit"
        @drag-start="handleDragStart"
        @drag-end="handleDragEnd"
        @drag-enter-target="handleDragEnterTarget"
        @drag-leave-target="handleDragLeaveTarget"
        @drag-over-target="handleDragOverTarget"
        @drop-target="handleDropTarget"
        @pointer-drag-start="handlePointerDragStart"
        @pointer-drag-enter-target="handlePointerDragEnterTarget"
      />
      <div v-if="externalDragOver" class="external-drag-overlay" data-testid="external-drag-overlay">
        释放以上传文件
      </div>
    </div>

    <file-tree-batch-action-bar
      v-if="showBatchActionBar"
      :disabled="selectedFileCount === 0"
      @action="handleBatchAction"
    />

    <file-context-menu-panel
      :visible="contextMenu.open"
      :x="contextMenu.x"
      :y="contextMenu.y"
      :items="contextMenuItems"
      @select="onContextMenuSelect"
      @close="closeContextMenu"
    />

    <input
      ref="fileInput"
      type="file"
      class="hidden-input"
      multiple
      :accept="uploadAccept"
      @change="onFileSelected"
    />
    <input
      ref="folderInput"
      type="file"
      class="hidden-input"
      webkitdirectory
      multiple
      @change="onFolderSelected"
    />

    <file-upload-modal
      :visible.sync="uploadModalVisible"
      :files="pendingUploadFiles"
      :is-folder="pendingUploadIsFolder"
      :base-dir="fileDir"
      :data-id="workspaceDataId"
      :initial-parent-id="pendingUploadParentId"
      :resolve-duplicate="promptDuplicate"
      @success="onUploadModalSuccess"
    />

    <import-from-other-project-modal
      :visible.sync="importModalVisible"
      :current-project-id="conversationId"
      :target-dir="fileDir"
      :workspace-id="workspaceId"
      @success="onImportSuccess"
    />

    <duplicate-file-modal
      :visible.sync="duplicateModal.visible"
      :file-name="duplicateModal.fileName"
      :total-duplicates="duplicateModal.totalDuplicates"
      @replace="onDuplicateReplace"
      @keep-both="onDuplicateKeepBoth"
      @cancel="onDuplicateCancel"
    />

    <select-directory-modal
      ref="selectDirModal"
      :visible.sync="selectDirModalVisible"
      :operation-type="selectDirOperationType"
      :data-id="workspaceDataId"
      :source-ids="pendingOperationIds"
      :source-folder-ids="pendingOperationFolderIds"
      @submit="onSelectDirectorySubmit"
    />

    <file-share-dialog
      :visible.sync="fileShareDialogVisible"
      :files="shareTargetFiles"
      :loading="shareLoading"
      @submit="onFileShareSubmit"
    />

    <file-share-success-dialog
      :visible.sync="fileShareSuccessVisible"
      :share-data="shareSuccessData"
    />

    <file-operation-progress-toast
      :visible="operationProgress.visible"
      :progress="operationProgress.progress"
      :text="operationProgress.text"
    />
  </div>
</template>

<script>
import FileTreeNormalModeHeader from '@/components/file-tree/FileTreeNormalModeHeader.vue'
import FileTreeSearchModeHeader from '@/components/file-tree/FileTreeSearchModeHeader.vue'
import FileTreeSelectModeHeader from '@/components/file-tree/FileTreeSelectModeHeader.vue'
import FileTreeLoadingState from '@/components/file-tree/FileTreeLoadingState.vue'
import FileTreeEmptyState from '@/components/file-tree/FileTreeEmptyState.vue'
import FileTreeBatchActionBar from '@/components/file-tree/FileTreeBatchActionBar.vue'
import FileTreeNodeList from '@/components/file-tree/FileTreeNodeList.vue'
import FileContextMenuPanel from '@/components/file-tree/FileContextMenuPanel.vue'
import FileUploadModal from '@/components/file-tree/FileUploadModal.vue'
import ImportFromOtherProjectModal from '@/components/file-tree/ImportFromOtherProjectModal.vue'
import DuplicateFileModal from '@/components/file-tree/DuplicateFileModal.vue'
import SelectDirectoryModal from '@/components/file-tree/SelectDirectoryModal.vue'
import FileShareDialog from '@/components/file-tree/FileShareDialog.vue'
import FileShareSuccessDialog from '@/components/file-tree/FileShareSuccessDialog.vue'
import FileOperationProgressToast from '@/components/file-tree/FileOperationProgressToast.vue'
import { buildFileContextMenuItems } from '@/utils/fileContextMenuItems'
import {
  handleFileContextMenuAction,
  confirmAndDeleteBatch,
} from '@/services/file/FileContextMenuService'
import {
  moveFilesWithProgress,
  copyFilesWithProgress,
} from '@/services/file/FileOperationService'
import { moveFilesToDirectory } from '@/services/file/FileMoveService'
import { submitFileShare } from '@/services/file/FileShareService'
import { fetchWorkspaceFileTree, workspaceFileUrl } from '@/services/file/WorkspaceFileApi'
import {
  fetchUploadAllowedSuffixes,
  buildAcceptFromSuffixes,
  validateUploadFiles,
  formatUploadRejectMessage,
} from '@/services/file/UploadSuffixApi'
import {
  mergeFilesIntoTree,
  filterFileTree,
} from '@/utils/fileTreeSearch'
import {
  collectAllFiles,
  countSelectedFiles,
  getSelectedFileNodes,
  invertFileSelection,
  selectAllFiles,
  toggleNodeSelection,
} from '@/utils/fileTreeSelection'
import { getAncestorFolderPaths } from '@/utils/fileTreeIcons'
import {
  validateFilename,
  checkDuplicateFileName,
  getNodeParentPath,
  getSiblingNodes,
  buildChildPath,
} from '@/utils/fileTreeInlineEdit'
import {
  PRESET_FILE_EXTENSION_MAP,
  PRESET_FILE_INITIAL_CONTENT,
  DEFAULT_NEW_FILE_NAME,
  DEFAULT_NEW_FOLDER_NAME,
} from '@/constants/presetFileTemplates'
import {
  renameWorkspaceFile,
  createWorkspaceFolder,
  createWorkspaceFile,
} from '@/services/file/FileInlineEditService'
import {
  handleExternalFileDrop,
  handleInternalFileDrop,
} from '@/services/file/FileDragService'
import {
  AUTO_EXPAND_DELAY_MS,
  canMoveToTarget,
  getFileMoveDragData,
  isExternalFileDrag,
  resolveDropTargetNode,
  resolveTargetDirectory,
  setFileMoveDragData,
} from '@/utils/fileTreeDrag'

export default {
  name: 'ChatFileTree',
  components: {
    FileTreeNormalModeHeader,
    FileTreeSearchModeHeader,
    FileTreeSelectModeHeader,
    FileTreeLoadingState,
    FileTreeEmptyState,
    FileTreeBatchActionBar,
    FileTreeNodeList,
    FileContextMenuPanel,
    FileUploadModal,
    ImportFromOtherProjectModal,
    DuplicateFileModal,
    SelectDirectoryModal,
    FileShareDialog,
    FileShareSuccessDialog,
    FileOperationProgressToast,
  },
  props: {
    conversationId: { type: String, default: '' },
    workspaceId: { type: String, default: 'default' },
    /** 项目文件夹名（workspace 文件系统的项目目录名），
     *  与 conversationId 可能不同（后者是 UUID/proj_xxx），
     *  未传则回退到 conversationId */
    projectFolder: { type: String, default: '' },
    extraFiles: { type: Array, default: () => [] },
    allowEdit: { type: Boolean, default: true },
    locatePath: { type: String, default: '' },
  },
  data() {
    return {
      loading: false,
      refreshLoading: false,
      serverFiles: [],
      treeRoots: [],
      selectedPath: '',
      headerMode: 'normal',
      searchQuery: '',
      searchExpandedPaths: [],
      expandedFolders: {},
      selectedFilePaths: {},
      locateFlashPath: '',
      locateFlashTimer: null,
      contextMenu: {
        open: false,
        x: 0,
        y: 0,
        node: null,
      },
      pendingUploadTarget: null,
      uploadModalVisible: false,
      pendingUploadFiles: [],
      pendingUploadIsFolder: false,
      uploadAllowedSuffixes: [],
      importModalVisible: false,
      editingPath: '',
      inlineEditMode: null,
      inlineEditValue: '',
      inlineEditError: '',
      inlineEditLoading: false,
      inlineEditParentPath: '',
      inlineEditFileType: '',
      virtualNode: null,
      draggingPaths: [],
      draggingNodes: [],
      dropTargetPath: '',
      dragOverRoot: false,
      externalDragOver: false,
      dragCounters: {},
      autoExpandTimer: null,
      autoExpandFolderPath: '',
      pointerDragActive: false,
      pointerDropTargetNode: null,
      pendingPointerDrag: null,
      rangeAnchorPath: '',
      duplicateModal: {
        visible: false,
        fileName: '',
        totalDuplicates: 1,
        resolver: null,
      },
      pendingOperationNodes: [],
      selectDirModalVisible: false,
      selectDirOperationType: 'move',
      fileShareDialogVisible: false,
      fileShareSuccessVisible: false,
      shareLoading: false,
      shareSuccessData: null,
      shareTargetFiles: [],
      operationProgress: {
        visible: false,
        progress: 0,
        text: '',
      },
    }
  },
  computed: {
    /** 项目文件 dataId（不校验项目表） */
    workspaceDataId() {
      return this.projectFolder || this.conversationId || ''
    },
    /**
     * 逻辑根路径（空串表示项目根）。仅用于 UI 树 path 拼接，不再拼磁盘 path。
     */
    projectPath() {
      return ''
    },
    fileDir() {
      return this.projectPath
    },
    /** 上传弹窗初始父目录 id */
    pendingUploadParentId() {
      const t = this.pendingUploadTarget
      if (t && t.dir && t.id) return t.id
      return ''
    },
    uploadAccept() {
      return buildAcceptFromSuffixes(this.uploadAllowedSuffixes)
    },
    displayFiles() {
      return collectAllFiles(this.fullTreeRoots)
    },
    fullTreeRoots() {
      return mergeFilesIntoTree(this.treeRoots, this.extraFiles)
    },
    displayTreeRoots() {
      if (!this.virtualNode) return this.fullTreeRoots
      return this.insertVirtualNode(this.fullTreeRoots, this.virtualNode)
    },
    filteredSearchResult() {
      return filterFileTree(this.fullTreeRoots, this.searchQuery)
    },
    filteredSearchNodes() {
      return this.filteredSearchResult.nodes
    },
    hasVisibleFiles() {
      if (this.headerMode === 'search') {
        return this.filteredSearchNodes.length > 0
      }
      return this.displayTreeRoots.length > 0
    },
    allSelectableFiles() {
      return collectAllFiles(this.fullTreeRoots)
    },
    selectedFileCount() {
      return countSelectedFiles(this.fullTreeRoots, this.selectedFilePaths)
    },
    totalFileCount() {
      return this.allSelectableFiles.length
    },
    contextMenuItems() {
      if (!this.contextMenu.node) return []
      return buildFileContextMenuItems(this.contextMenu.node, {
        allowEdit: this.allowEdit,
        onAddFile: true,
        isSelectMode: this.headerMode === 'select',
        hideShare: true,
      })
    },
    showContentLoading() {
      return (this.loading || this.refreshLoading) && !this.hasVisibleFiles
    },
    showBatchActionBar() {
      if (this.showContentLoading || !this.hasVisibleFiles) return false
      if (this.headerMode === 'select') return true
      return this.headerMode === 'normal' && this.selectedFileCount > 1
    },
    pendingOperationIds() {
      return (this.pendingOperationNodes || []).map((n) => n && n.id).filter(Boolean)
    },
    pendingOperationFolderIds() {
      return (this.pendingOperationNodes || [])
        .filter((n) => n && n.dir && n.id)
        .map((n) => n.id)
    },
  },
  watch: {
    conversationId: {
      immediate: true,
      handler(newId, oldId) {
        if (newId !== oldId) {
          this.treeRoots = []
          this.serverFiles = []
          if (newId) {
            this.loading = true
          }
        }
        this.loadFiles()
      },
    },
    extraFiles: {
      deep: true,
      handler() {},
    },
    filteredSearchResult: {
      handler(result) {
        this.searchExpandedPaths = result.expandedPaths || []
      },
      immediate: true,
    },
    locatePath: {
      immediate: true,
      handler(path) {
        this.applyLocatePath(path)
      },
    },
  },
  beforeDestroy() {
    if (this.locateFlashTimer) clearTimeout(this.locateFlashTimer)
    this.clearAutoExpandTimer()
    this.teardownPointerDrag()
    this.resetDragState()
  },
  methods: {
    async loadFiles() {
      if (!this.workspaceDataId) return
      if (!this.hasVisibleFiles) {
        this.loading = true
      }
      try {
        const roots = await fetchWorkspaceFileTree(this.workspaceDataId)
        this.treeRoots = roots
        this.serverFiles = roots.map((n) => ({
          name: n.name,
          dir: n.dir,
          size: n.size || 0,
          id: n.id,
        }))
      } catch (e) {
        console.error(e)
        this.serverFiles = []
        this.treeRoots = []
      }
      this.loading = false
      this.refreshLoading = false
    },
    async handleRefresh() {
      if (this.refreshLoading) return
      this.refreshLoading = true
      await this.loadFiles()
      this.$emit('files-changed')
    },
    enterSearchMode() {
      this.headerMode = 'search'
      this.searchQuery = ''
      this.searchExpandedPaths = []
      this.$emit('header-mode-change', 'search')
    },
    exitSearchMode() {
      this.headerMode = 'normal'
      this.searchQuery = ''
      this.searchExpandedPaths = []
      this.$emit('header-mode-change', 'normal')
    },
    onSearchInput(value) {
      this.searchQuery = value
    },
    clearTransientSelection() {
      this.selectedFilePaths = {}
      this.rangeAnchorPath = ''
    },
    enterSelectMode() {
      this.headerMode = 'select'
      this.clearTransientSelection()
      this.$emit('header-mode-change', 'select')
    },
    exitSelectMode() {
      this.headerMode = 'normal'
      this.clearTransientSelection()
      this.$emit('header-mode-change', 'normal')
    },
    handleSelectAll() {
      this.selectedFilePaths = selectAllFiles(this.fullTreeRoots)
    },
    handleInvertSelection() {
      this.selectedFilePaths = invertFileSelection(this.fullTreeRoots, this.selectedFilePaths)
    },
    handleToggleSelection({ node, select }) {
      this.selectedFilePaths = toggleNodeSelection(node, this.selectedFilePaths, select)
      this.rangeAnchorPath = node && node.path ? node.path : this.rangeAnchorPath
    },
    getSelectablePathList() {
      return this.allSelectableFiles.map((file) => file.path)
    },
    applyRangeSelection(targetPath) {
      const pathList = this.getSelectablePathList()
      const anchorPath = this.rangeAnchorPath || targetPath
      const start = pathList.indexOf(anchorPath)
      const end = pathList.indexOf(targetPath)
      if (start < 0 || end < 0) {
        this.selectedFilePaths = toggleNodeSelection(
          { path: targetPath, dir: false },
          this.selectedFilePaths,
          true,
        )
        this.rangeAnchorPath = targetPath
        return
      }
      const [from, to] = start < end ? [start, end] : [end, start]
      const next = { ...this.selectedFilePaths }
      for (let i = from; i <= to; i += 1) {
        next[pathList[i]] = true
      }
      this.selectedFilePaths = next
      this.rangeAnchorPath = anchorPath
    },
    handleModifierSelection(file, event) {
      const targetPath = file && file.path
      if (!targetPath) return
      if (event.shiftKey) {
        this.applyRangeSelection(targetPath)
        return
      }
      if (event.metaKey || event.ctrlKey) {
        const selected = Boolean(this.selectedFilePaths[targetPath])
        this.selectedFilePaths = toggleNodeSelection(file, this.selectedFilePaths, !selected)
        this.rangeAnchorPath = targetPath
      }
    },
    handleNodeSelect(payload) {
      const file = payload && payload.node ? payload.node : payload
      const event = payload && payload.event
      if (!file || file.dir) return
      const isModifierMultiSelect = Boolean(
        event
          && this.headerMode === 'normal'
          && (event.shiftKey || event.metaKey || event.ctrlKey),
      )
      if (isModifierMultiSelect) {
        this.handleModifierSelection(file, event)
        return
      }
      this.clearTransientSelection()
      this.selectFile(file)
    },
    async handleBatchAction(action) {
      const files = getSelectedFileNodes(this.fullTreeRoots, this.selectedFilePaths)
      if (!files.length) return
      this.$emit('batch-action', { action, files })

      switch (action) {
        case 'download':
          files.forEach((f) => {
            if (!f.id) return
            const a = document.createElement('a')
            a.href = workspaceFileUrl(f.id, { download: true })
            a.download = f.name
            a.style.display = 'none'
            document.body.appendChild(a)
            a.click()
            document.body.removeChild(a)
          })
          this.$message.success(`已开始下载 ${files.length} 个文件`)
          break
        case 'move':
          this.openFileMoveModal(files)
          break
        case 'copy':
          this.openFileCopyModal(files)
          break
        case 'delete':
          await confirmAndDeleteBatch(this, files)
          break
        case 'share':
          this.openFileShareModal(files)
          break
        case 'exportPdf':
          this.$emit('batch-export-pdf', files)
          this.$message.info(`已选择 ${files.length} 个文件，导出 PDF 将在导出流程中完成`)
          break
        case 'exportPpt':
          this.$emit('batch-export-ppt', files)
          this.$message.info(`已选择 ${files.length} 个文件，导出 PPT 将在导出流程中完成`)
          break
        default:
          break
      }
    },
    toggleFolder(path) {
      this.$set(this.expandedFolders, path, !this.expandedFolders[path])
    },
    applyLocatePath(path) {
      if (!path) {
        this.locateFlashPath = ''
        return
      }
      getAncestorFolderPaths(path).forEach((folderPath) => {
        this.$set(this.expandedFolders, folderPath, true)
      })
      this.locateFlashPath = path
      if (this.locateFlashTimer) clearTimeout(this.locateFlashTimer)
      this.locateFlashTimer = setTimeout(() => {
        this.locateFlashPath = ''
      }, 1600)
    },
    handleMoreAction(node) {
      this.$emit('more-action', node)
    },
    openContextMenuFromEvent({ node, event }) {
      if (!this.allowEdit || this.headerMode === 'select') return
      const x = event.clientX
      const y = event.clientY
      this.contextMenu = { open: true, x, y, node }
    },
    closeContextMenu() {
      this.contextMenu = { open: false, x: 0, y: 0, node: null }
    },
    async onContextMenuSelect(payload) {
      const node = this.contextMenu.node
      if (!node) return
      await handleFileContextMenuAction(this, node, payload)
    },
    handleAddFile(type, parentNode) {
      if (this.editingPath) return
      this.startCreateFile(type, parentNode)
    },
    handleAddDesign(parentNode) {
      this.handleAddFile('design', parentNode)
    },
    handleAddFolder(parentNode) {
      if (this.editingPath) return
      this.startCreateFolder(parentNode)
    },
    handleImportFromOtherProject() {
      this.importModalVisible = true
      this.$emit('import-from-other-project')
    },
    promptDuplicate({ fileName, totalDuplicates }) {
      return new Promise((resolve) => {
        this.duplicateModal = {
          visible: true,
          fileName: fileName || '',
          totalDuplicates: totalDuplicates || 1,
          resolver: resolve,
        }
      })
    },
    onDuplicateReplace({ applyToAll }) {
      if (this.duplicateModal.resolver) {
        this.duplicateModal.resolver({ action: 'replace', applyToAll: Boolean(applyToAll) })
        this.duplicateModal.resolver = null
      }
      this.duplicateModal.visible = false
    },
    onDuplicateKeepBoth({ applyToAll }) {
      if (this.duplicateModal.resolver) {
        this.duplicateModal.resolver({ action: 'keepBoth', applyToAll: Boolean(applyToAll) })
        this.duplicateModal.resolver = null
      }
      this.duplicateModal.visible = false
    },
    onDuplicateCancel() {
      if (this.duplicateModal.resolver) {
        this.duplicateModal.resolver({ action: 'cancel', applyToAll: false })
        this.duplicateModal.resolver = null
      }
      this.duplicateModal.visible = false
    },
    openFileMoveModal(nodes) {
      const list = (nodes || []).filter((n) => n && n.id)
      if (!list.length) {
        this.$message.warning('缺少文件 id，无法移动')
        return
      }
      this.pendingOperationNodes = list
      this.selectDirOperationType = 'move'
      this.selectDirModalVisible = true
    },
    openFileCopyModal(nodes) {
      const list = (nodes || []).filter((n) => n && n.id)
      if (!list.length) {
        this.$message.warning('缺少文件 id，无法复制')
        return
      }
      this.pendingOperationNodes = list
      this.selectDirOperationType = 'copy'
      this.selectDirModalVisible = true
    },
    openFileShareModal(nodes) {
      const files = (nodes || []).filter((n) => n && !n.dir)
      if (!files.length) {
        this.$message.warning('请选择要分享的文件')
        return
      }
      this.shareTargetFiles = files
      this.fileShareDialogVisible = true
    },
    async runWithProgress(text, runner) {
      this.operationProgress = { visible: true, progress: 0, text }
      try {
        await runner((progress) => {
          this.operationProgress = {
            visible: true,
            progress,
            text,
          }
        })
      } finally {
        this.operationProgress = { visible: false, progress: 100, text: '' }
      }
    },
    async onSelectDirectorySubmit({ targetParentId, operationType }) {
      const modal = this.$refs.selectDirModal
      if (modal) modal.setSubmitting(true)
      const isMove = (operationType || this.selectDirOperationType) !== 'copy'
      const progressText = isMove ? '正在移动文件…' : '正在复制文件…'
      const cancelMsg = isMove ? '已取消移动' : '已取消复制'
      try {
        await this.runWithProgress(progressText, async (onProgress) => {
          const runner = isMove ? moveFilesWithProgress : copyFilesWithProgress
          await runner({
            sourceIds: this.pendingOperationIds,
            targetParentId: targetParentId || null,
            onProgress,
          })
        })
        this.$message.success(isMove ? '移动完成' : '复制完成')
        this.selectDirModalVisible = false
        this.pendingOperationNodes = []
        await this.loadFiles()
        this.$emit('files-changed')
      } catch (e) {
        if (e.message !== cancelMsg) {
          this.$message.error(e.message || (isMove ? '移动失败' : '复制失败'))
        }
      }
      if (modal) modal.setSubmitting(false)
    },
    async onFileShareSubmit(payload) {
      this.shareLoading = true
      try {
        const data = await submitFileShare({
          workspace: this.workspaceId,
          projectFolder: this.projectFolder || this.conversationId,
          shareType: payload.shareType,
          password: payload.password,
          filePaths: payload.filePaths,
        })
        this.shareSuccessData = data
        this.fileShareDialogVisible = false
        this.fileShareSuccessVisible = true
      } catch (e) {
        this.$message.error(e.message || '创建分享失败')
      }
      this.shareLoading = false
    },
    triggerUpload() {
      this.ensureUploadAccept().finally(() => {
        this.$refs.fileInput.click()
      })
    },
    triggerUploadFolder() {
      this.$refs.folderInput.click()
    },
    async ensureUploadAccept() {
      try {
        this.uploadAllowedSuffixes = await fetchUploadAllowedSuffixes()
      } catch (e) {
        // accept 失败不阻断；后端仍会校验
        console.warn(e)
      }
    },
    async filterAllowedUploadFiles(fileList) {
      const files = Array.from(fileList || [])
      if (!files.length) return []
      const check = await validateUploadFiles(files)
      if (!check.ok) {
        this.$message.error(formatUploadRejectMessage(check))
        return []
      }
      this.uploadAllowedSuffixes = check.allowed
      return files
    },
    async onFileSelected(e) {
      const files = await this.filterAllowedUploadFiles(e.target.files)
      e.target.value = ''
      if (!files.length) return
      this.pendingUploadFiles = files
      this.pendingUploadIsFolder = false
      this.uploadModalVisible = true
    },
    async onFolderSelected(e) {
      const files = await this.filterAllowedUploadFiles(e.target.files)
      e.target.value = ''
      if (!files.length) return
      this.pendingUploadFiles = files
      this.pendingUploadIsFolder = true
      this.uploadModalVisible = true
    },
    async onUploadModalSuccess() {
      await this.loadFiles()
      this.$emit('files-changed')
      this.pendingUploadFiles = []
      this.pendingUploadIsFolder = false
    },
    async onImportSuccess() {
      await this.loadFiles()
      this.$emit('files-changed')
    },
    selectFile(file) {
      if (this.editingPath) return
      this.selectedPath = file.path
      this.$emit('select-file', file)
      const fileName = file.name || (file.path ? file.path.split('/').pop() : '文件')
      const ext = fileName.includes('.') ? fileName.split('.').pop().toLowerCase() : ''
      if (file.id || file.path) {
        this.$store.dispatch('filePreview/openPreview', {
          file_id: file.id || file.path,
          file_name: fileName,
          file_extension: ext,
          path: file.path,
          id: file.id,
          file_size: file.size || file.sizes || 0,
        })
      }
    },
    startRename(node) {
      if (!this.allowEdit || !node || this.editingPath) return
      this.closeContextMenu()
      this.virtualNode = null
      this.inlineEditMode = 'rename'
      this.editingPath = node.path
      this.inlineEditValue = node.name || ''
      this.inlineEditError = ''
      this.inlineEditParentPath = getNodeParentPath(node)
      this.inlineEditFileType = ''
    },
    startCreateFile(fileType, parentNode) {
      if (!this.allowEdit || this.editingPath) return
      this.closeContextMenu()
      const parentPath = parentNode && parentNode.dir
        ? parentNode.path
        : this.fileDir
      if (parentNode && parentNode.dir) {
        this.$set(this.expandedFolders, parentPath, true)
      }
      const ext = PRESET_FILE_EXTENSION_MAP[fileType] || ''
      const defaultName = ext ? `${DEFAULT_NEW_FILE_NAME}.${ext}` : DEFAULT_NEW_FILE_NAME
      const virtualPath = `__virtual_file__${Date.now()}`
      this.virtualNode = {
        name: defaultName,
        path: virtualPath,
        dir: false,
        isVirtual: true,
        virtualType: fileType,
        parentPath,
      }
      this.inlineEditMode = 'createFile'
      this.editingPath = virtualPath
      this.inlineEditValue = defaultName
      this.inlineEditError = ''
      this.inlineEditParentPath = parentPath
      this.inlineEditFileType = fileType
    },
    startCreateFolder(parentNode) {
      if (!this.allowEdit || this.editingPath) return
      this.closeContextMenu()
      const parentPath = parentNode && parentNode.dir
        ? parentNode.path
        : this.fileDir
      if (parentNode && parentNode.dir) {
        this.$set(this.expandedFolders, parentPath, true)
      }
      const virtualPath = `__virtual_folder__${Date.now()}`
      this.virtualNode = {
        name: DEFAULT_NEW_FOLDER_NAME,
        path: virtualPath,
        dir: true,
        isVirtual: true,
        children: [],
        parentPath,
      }
      this.inlineEditMode = 'createFolder'
      this.editingPath = virtualPath
      this.inlineEditValue = DEFAULT_NEW_FOLDER_NAME
      this.inlineEditError = ''
      this.inlineEditParentPath = parentPath
      this.inlineEditFileType = ''
    },
    cancelInlineEdit() {
      this.editingPath = ''
      this.inlineEditMode = null
      this.inlineEditValue = ''
      this.inlineEditError = ''
      this.inlineEditParentPath = ''
      this.inlineEditFileType = ''
      this.virtualNode = null
      this.inlineEditLoading = false
    },
    async confirmInlineEdit() {
      if (!this.editingPath || this.inlineEditLoading) return
      const trimmed = String(this.inlineEditValue || '').trim()
      if (!trimmed) {
        this.cancelInlineEdit()
        return
      }

      const mode = this.inlineEditMode
      const existingNode = this.findNodeByPath(this.editingPath)
      const isFolder = mode === 'createFolder' || (mode === 'rename' && existingNode && existingNode.dir)
      const validation = validateFilename(trimmed, isFolder)
      if (!validation.isValid) {
        this.inlineEditError = validation.errorMessage || '名称格式不正确'
        return
      }

      const siblings = getSiblingNodes(
        this.fullTreeRoots,
        this.resolveSiblingParentPath(this.inlineEditParentPath),
      )
      const excludePath = mode === 'rename' ? this.editingPath : undefined
      if (checkDuplicateFileName(trimmed, siblings, excludePath)) {
        this.inlineEditError = '名称已存在，请使用其他名称'
        return
      }

      if (mode === 'rename') {
        const node = this.findNodeByPath(this.editingPath)
        if (!node || node.name === trimmed) {
          this.cancelInlineEdit()
          return
        }
        this.inlineEditLoading = true
        try {
          await renameWorkspaceFile(node.id, trimmed)
          this.$message.success('重命名成功')
          if (this.selectedPath === node.path) {
            this.selectedPath = buildChildPath(this.inlineEditParentPath, trimmed)
          }
          this.cancelInlineEdit()
          await this.loadFiles()
          this.$emit('files-changed')
        } catch (e) {
          this.inlineEditError = e.message || '重命名失败'
        } finally {
          this.inlineEditLoading = false
        }
        return
      }

      if (mode === 'createFolder') {
        const parentNode = this.inlineEditParentPath
          ? this.findNodeByPath(this.inlineEditParentPath)
          : null
        const parentId = parentNode && parentNode.id ? parentNode.id : null
        this.inlineEditLoading = true
        try {
          const created = await createWorkspaceFolder(this.workspaceDataId, parentId, trimmed)
          this.$message.success('文件夹创建成功')
          this.cancelInlineEdit()
          await this.loadFiles()
          if (created && created.id) {
            // 重新加载后按名称展开：逻辑 path
            const logical = buildChildPath(this.inlineEditParentPath || '', trimmed)
            this.$set(this.expandedFolders, logical, true)
          }
          this.$emit('files-changed')
        } catch (e) {
          this.inlineEditError = e.message || '创建文件夹失败'
        } finally {
          this.inlineEditLoading = false
        }
        return
      }

      if (mode === 'createFile') {
        const fileType = this.inlineEditFileType || 'txt'
        const content = PRESET_FILE_INITIAL_CONTENT[fileType] || ' '
        const parentNode = this.inlineEditParentPath
          ? this.findNodeByPath(this.inlineEditParentPath)
          : null
        const parentId = parentNode && parentNode.id ? parentNode.id : null
        this.inlineEditLoading = true
        try {
          await createWorkspaceFile(this.workspaceDataId, parentId, trimmed, content)
          this.$message.success('文件创建成功')
          this.cancelInlineEdit()
          await this.loadFiles()
          this.selectedPath = buildChildPath(this.inlineEditParentPath || '', trimmed)
          this.$emit('files-changed')
        } catch (e) {
          this.inlineEditError = e.message || '创建文件失败'
        } finally {
          this.inlineEditLoading = false
        }
      }
    },
    findNodeByPath(path, nodes = this.fullTreeRoots) {
      for (const node of nodes || []) {
        if (node.path === path) return node
        if (node.children) {
          const found = this.findNodeByPath(path, node.children)
          if (found) return found
        }
      }
      return null
    },
    insertVirtualNode(roots, virtualNode) {
      const clone = (nodes) => nodes.map((n) => ({
        ...n,
        children: n.children ? clone(n.children) : undefined,
      }))
      const tree = clone(roots || [])
      const virtual = { ...virtualNode }

      if (!virtual.parentPath || virtual.parentPath === this.fileDir) {
        if (virtual.dir) return [virtual, ...tree]
        const folders = tree.filter((n) => n.dir)
        const files = tree.filter((n) => !n.dir)
        return [...folders, virtual, ...files]
      }

      const insertInto = (nodes) => nodes.map((node) => {
        if (node.path === virtual.parentPath && node.dir) {
          const children = node.children ? [...node.children] : []
          if (virtual.dir) {
            return { ...node, children: [virtual, ...children] }
          }
          const folders = children.filter((n) => n.dir)
          const files = children.filter((n) => !n.dir)
          return { ...node, children: [...folders, virtual, ...files] }
        }
        if (node.children) {
          return { ...node, children: insertInto(node.children) }
        }
        return node
      })

      return insertInto(tree)
    },
    resolveSiblingParentPath(parentPath) {
      if (!parentPath || parentPath === this.fileDir) return ''
      return parentPath
    },
    resetDragState() {
      this.draggingPaths = []
      this.draggingNodes = []
      this.dropTargetPath = ''
      this.dragOverRoot = false
      this.externalDragOver = false
      this.dragCounters = {}
      this.pointerDragActive = false
      this.pointerDropTargetNode = null
      this.clearAutoExpandTimer()
      document.body.classList.remove('dragging-files')
    },
    handlePointerDragStart({ node, event }) {
      if (!this.allowEdit || this.headerMode !== 'normal' || !node || !node.path) return
      this.pendingPointerDrag = {
        node,
        startX: event.clientX,
        startY: event.clientY,
      }
      document.addEventListener('mouseup', this.onPointerDragMouseUp, true)
      document.addEventListener('mousemove', this.onPointerDragMouseMove, true)
      document.addEventListener('keydown', this.onPointerDragKeyDown, true)
    },
    onPointerDragMouseMove(event) {
      if (this.pointerDragActive || !this.pendingPointerDrag) return
      const dx = Math.abs(event.clientX - this.pendingPointerDrag.startX)
      const dy = Math.abs(event.clientY - this.pendingPointerDrag.startY)
      if (dx < 4 && dy < 4) return
      const node = this.pendingPointerDrag.node
      this.pointerDragActive = true
      this.pointerDropTargetNode = null
      this.draggingPaths = [node.path]
      this.draggingNodes = [node]
      document.body.classList.add('dragging-files')
    },
    handlePointerDragEnterTarget({ node }) {
      if (!this.pointerDragActive) return
      const actualTarget = resolveDropTargetNode(node, this.fileDir)
      if (!canMoveToTarget(this.draggingPaths, actualTarget, this.draggingNodes, this.fileDir)) {
        this.pointerDropTargetNode = null
        this.dropTargetPath = ''
        return
      }
      this.pointerDropTargetNode = actualTarget
      this.dropTargetPath = this.getDropTargetKey(node)
      if (actualTarget && actualTarget.dir) {
        this.scheduleAutoExpand(actualTarget.path)
      }
    },
    onPointerDragKeyDown(event) {
      if (event.key !== 'Escape') return
      this.teardownPointerDrag()
      this.resetDragState()
    },
    async onPointerDragMouseUp() {
      if (!this.pointerDragActive) {
        this.teardownPointerDrag()
        this.pendingPointerDrag = null
        return
      }
      const targetNode = this.pointerDropTargetNode
      this.teardownPointerDrag()
      this.pendingPointerDrag = null
      if (!targetNode) {
        this.resetDragState()
        return
      }
      try {
        const ids = (this.draggingNodes || []).map((n) => n && n.id).filter(Boolean)
        if (!ids.length) throw new Error('缺少文件 id')
        const targetParentId = targetNode && targetNode.dir ? targetNode.id : null
        await moveFilesToDirectory(ids, targetParentId)
        if (targetNode && targetNode.dir && targetNode.path) {
          this.$set(this.expandedFolders, targetNode.path, true)
        }
        this.$message.success('移动成功')
        await this.loadFiles()
        this.$emit('files-changed')
      } catch (e) {
        this.$message.error(e.message || '移动失败')
      } finally {
        this.resetDragState()
      }
    },
    teardownPointerDrag() {
      document.removeEventListener('mouseup', this.onPointerDragMouseUp, true)
      document.removeEventListener('mousemove', this.onPointerDragMouseMove, true)
      document.removeEventListener('keydown', this.onPointerDragKeyDown, true)
    },
    clearAutoExpandTimer() {
      if (this.autoExpandTimer) {
        clearTimeout(this.autoExpandTimer)
        this.autoExpandTimer = null
      }
      this.autoExpandFolderPath = ''
    },
    scheduleAutoExpand(folderPath) {
      if (!folderPath || this.expandedFolders[folderPath]) return
      if (this.autoExpandFolderPath === folderPath && this.autoExpandTimer) return
      this.clearAutoExpandTimer()
      this.autoExpandFolderPath = folderPath
      this.autoExpandTimer = setTimeout(() => {
        if (this.autoExpandFolderPath === folderPath) {
          this.$set(this.expandedFolders, folderPath, true)
        }
        this.clearAutoExpandTimer()
      }, AUTO_EXPAND_DELAY_MS)
    },
    getDropTargetKey(targetNode) {
      const actual = resolveDropTargetNode(targetNode, this.fileDir)
      if (!actual) return '__root__'
      return actual.path
    },
    handleDragStart({ node, event }) {
      if (!this.allowEdit || this.headerMode !== 'normal') {
        event.preventDefault()
        return
      }
      const nodes = [node]
      const paths = nodes.map((n) => n.path)
      setFileMoveDragData(event.dataTransfer, paths)
      this.draggingPaths = paths
      this.draggingNodes = nodes
      document.body.classList.add('dragging-files')
    },
    handleDragEnd() {
      this.resetDragState()
    },
    isTreeNodeElement(element) {
      let current = element
      while (current) {
        if (current.classList && (
          current.classList.contains('tree-item')
          || current.classList.contains('tree-folder')
          || current.classList.contains('tree-list')
        )) {
          return true
        }
        current = current.parentElement
      }
      return false
    },
    handleDragEnterTarget({ node, event }) {
      this.processDragEnter(node, event)
    },
    onTreeAreaDragEnter(event) {
      if (this.isTreeNodeElement(event.target)) return
      this.processDragEnter(null, event)
    },
    processDragEnter(targetNode, event) {
      if (!this.allowEdit || this.headerMode !== 'normal') return

      const external = isExternalFileDrag(event.dataTransfer)
      const internal = Boolean(getFileMoveDragData(event.dataTransfer) || this.draggingPaths.length)

      if (!external && !internal) return

      const actualTarget = resolveDropTargetNode(targetNode, this.fileDir)
      const targetKey = this.getDropTargetKey(targetNode)

      if (external) {
        if (actualTarget && !actualTarget.dir) return
        this.externalDragOver = true
        this.dropTargetPath = targetKey
        if (actualTarget && actualTarget.dir) {
          this.scheduleAutoExpand(actualTarget.path)
        }
        return
      }

      if (!canMoveToTarget(this.draggingPaths, actualTarget, this.draggingNodes, this.fileDir)) {
        return
      }

      if (targetKey === '__root__') {
        this.dragOverRoot = true
        this.dropTargetPath = '__root__'
        return
      }

      const counter = this.dragCounters[targetKey] || 0
      this.$set(this.dragCounters, targetKey, counter + 1)
      if (counter === 0) {
        this.dropTargetPath = targetKey
        if (actualTarget && actualTarget.dir) {
          this.scheduleAutoExpand(actualTarget.path)
        }
      }
    },
    handleDragLeaveTarget({ node, event }) {
      this.processDragLeave(node, event)
    },
    onTreeAreaDragLeave(event) {
      if (this.isTreeNodeElement(event.relatedTarget)) return
      this.processDragLeave(null, event)
    },
    processDragLeave(targetNode, event) {
      const external = isExternalFileDrag(event.dataTransfer)
      const internal = Boolean(this.draggingPaths.length)

      if (external) {
        const related = event.relatedTarget
        if (related && event.currentTarget && event.currentTarget.contains(related)) return
        this.externalDragOver = false
        this.dropTargetPath = ''
        this.clearAutoExpandTimer()
        return
      }

      if (!internal) return

      const targetKey = this.getDropTargetKey(targetNode)
      if (targetKey === '__root__') {
        this.dragOverRoot = false
        if (this.dropTargetPath === '__root__') this.dropTargetPath = ''
        return
      }

      const counter = this.dragCounters[targetKey] || 0
      const next = Math.max(0, counter - 1)
      this.$set(this.dragCounters, targetKey, next)
      if (next === 0 && this.dropTargetPath === targetKey) {
        this.dropTargetPath = ''
        this.clearAutoExpandTimer()
      }
    },
    handleDragOverTarget({ node, event }) {
      this.processDragOver(node, event)
    },
    onTreeAreaDragOver(event) {
      if (this.isTreeNodeElement(event.target)) return
      this.processDragOver(null, event)
    },
    processDragOver(targetNode, event) {
      if (!this.allowEdit || this.headerMode !== 'normal') return

      const external = isExternalFileDrag(event.dataTransfer)
      const internal = Boolean(this.draggingPaths.length)

      if (external) {
        const actualTarget = resolveDropTargetNode(targetNode, this.fileDir)
        if (!actualTarget || actualTarget.dir) {
          event.dataTransfer.dropEffect = 'copy'
        } else {
          event.dataTransfer.dropEffect = 'none'
        }
        return
      }

      if (!internal) return

      const actualTarget = resolveDropTargetNode(targetNode, this.fileDir)
      if (canMoveToTarget(this.draggingPaths, actualTarget, this.draggingNodes, this.fileDir)) {
        event.dataTransfer.dropEffect = 'move'
      } else {
        event.dataTransfer.dropEffect = 'none'
      }
    },
    async handleDropTarget({ node, event }) {
      await this.processDrop(node, event)
    },
    async onTreeAreaDrop(event) {
      if (this.isTreeNodeElement(event.target)) return
      await this.processDrop(null, event)
    },
    async processDrop(targetNode, event) {
      if (!this.allowEdit || this.headerMode !== 'normal') return

      event.stopPropagation()
      this.clearAutoExpandTimer()

      try {
        const internalResult = await handleInternalFileDrop({
          dataTransfer: event.dataTransfer,
          targetNode,
          draggingNodes: this.draggingNodes,
          draggingPaths: this.draggingPaths,
          rootDir: this.fileDir,
        })
        if (internalResult.handled) {
          if (internalResult.targetDir && internalResult.targetDir !== this.fileDir) {
            this.$set(this.expandedFolders, internalResult.targetDir, true)
          }
          this.$message.success('移动成功')
          await this.loadFiles()
          this.$emit('files-changed')
          this.resetDragState()
          return
        }
      } catch (e) {
        this.$message.error(e.message || '移动失败')
        this.resetDragState()
        return
      }

      try {
        const externalResult = await handleExternalFileDrop({
          dataTransfer: event.dataTransfer,
          targetNode,
          rootDir: this.fileDir,
          dataId: this.workspaceDataId,
        })
        if (externalResult.handled) {
          this.$message.success(`已上传 ${externalResult.uploaded} 个文件`)
          await this.loadFiles()
          this.$emit('files-changed')
        }
      } catch (e) {
        this.$message.error(e.message || '上传失败')
      } finally {
        this.resetDragState()
      }
    },
  },
}
</script>

<style scoped>
.file-tree {
  height: 100%;
  display: flex;
  flex-direction: column;
  background: #fafafa;
  border-right: 1px solid #e8e8ec;
}

.header-mode-placeholder {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 32px;
  padding: 0 8px 0 16px;
  font-size: 13px;
  color: #71717a;
  flex-shrink: 0;
}

.header-mode-placeholder button {
  border: 1px solid #e4e4e7;
  border-radius: 6px;
  background: #fff;
  padding: 2px 8px;
  font-size: 12px;
  cursor: pointer;
}

.tree-search-empty {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px 20px;
  text-align: center;
  color: #71717a;
  font-size: 13px;
}

.tree-scroll {
  flex: 1;
  overflow-y: auto;
  padding: 8px 0;
  position: relative;
}

.tree-scroll.drag-over-root {
  background: #f8fbff;
}

.external-drag-overlay {
  position: absolute;
  inset: 8px;
  border: 1px dashed #a9bff7;
  border-radius: 8px;
  background: rgba(238, 243, 253, 0.92);
  display: flex;
  align-items: center;
  justify-content: center;
  color: #3b5ccc;
  font-size: 13px;
  pointer-events: none;
  z-index: 2;
}

.hidden-input { display: none; }
</style>
