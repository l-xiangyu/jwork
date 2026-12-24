<template>
  <el-dialog
    :visible.sync="dialogVisible"
    :title="isFolder ? '上传文件夹' : '上传文件'"
    width="640px"
    :close-on-click-modal="false"
    data-testid="file-upload-modal"
    @closed="handleClosed"
  >
    <div class="upload-modal-body">
      <div class="upload-modal-left">
        <div class="section-label">上传到</div>
        <div class="breadcrumb-row" data-testid="upload-modal-breadcrumb">
          <button
            type="button"
            class="breadcrumb-item"
            :class="{ current: pathStack.length === 0 }"
            @click="navigateToIndex(-1)"
          >
            项目根目录
          </button>
          <template v-for="(seg, idx) in pathStack">
            <span :key="'sep-' + idx" class="breadcrumb-sep">/</span>
            <button
              :key="'seg-' + idx"
              type="button"
              class="breadcrumb-item"
              :class="{ current: idx === pathStack.length - 1 }"
              @click="navigateToIndex(idx)"
            >
              {{ seg.name }}
            </button>
          </template>
        </div>
        <div v-if="loading" class="folder-loading">加载中…</div>
        <div v-else-if="!folders.length" class="folder-empty">当前目录下暂无子文件夹</div>
        <ul v-else class="folder-list" data-testid="upload-modal-folder-list">
          <li
            v-for="folder in folders"
            :key="folder.id"
            class="folder-item"
            @click="enterFolder(folder)"
          >
            <span class="folder-icon">📁</span>
            <span class="folder-name">{{ folder.name }}</span>
            <span class="folder-arrow">›</span>
          </li>
        </ul>
      </div>

      <div class="upload-modal-right">
        <div class="section-label">待上传 ({{ files.length }})</div>
        <ul class="file-list" data-testid="upload-modal-file-list">
          <li v-for="(file, idx) in files" :key="idx" class="file-item">
            <span class="file-icon">📄</span>
            <span class="file-name" :title="displayFileName(file)">{{ displayFileName(file) }}</span>
          </li>
        </ul>
      </div>
    </div>

    <span slot="footer" class="dialog-footer">
      <el-button :disabled="submitting" @click="dialogVisible = false">取 消</el-button>
      <el-button
        type="primary"
        data-testid="upload-modal-submit"
        :loading="submitting"
        @click="handleSubmit"
      >
        {{ submitting ? '上传中…' : '开始上传' }}
      </el-button>
    </span>
  </el-dialog>
</template>

<script>
import { listChildFolders, uploadFilesToDirectory } from '@/services/file/FileUploadService'
import {
  deleteWorkspaceNode,
  listWorkspaceFiles,
  uploadWorkspaceFile,
  ensureWorkspaceDirPath,
} from '@/services/file/WorkspaceFileApi'
import { generateKeepBothName } from '@/utils/duplicateFileResolver'

export default {
  name: 'FileUploadModal',
  props: {
    visible: { type: Boolean, default: false },
    files: { type: Array, default: () => [] },
    isFolder: { type: Boolean, default: false },
    /** @deprecated 保留兼容，不再作为 API path */
    baseDir: { type: String, default: '' },
    /** 项目 dataId */
    dataId: { type: String, required: true },
    /** 初始父目录 id，可选 */
    initialParentId: { type: String, default: '' },
    resolveDuplicate: { type: Function, default: null },
  },
  data() {
    return {
      dialogVisible: false,
      loading: false,
      submitting: false,
      pathStack: [],
      folders: [],
    }
  },
  computed: {
    currentParentId() {
      if (!this.pathStack.length) return this.initialParentId || null
      return this.pathStack[this.pathStack.length - 1].id
    },
  },
  watch: {
    visible: {
      immediate: true,
      handler(val) {
        this.dialogVisible = val
        if (val) {
          this.resetNavigation()
          this.loadFolders()
        }
      },
    },
    dialogVisible(val) {
      this.$emit('update:visible', val)
    },
  },
  methods: {
    displayFileName(file) {
      if (!file) return ''
      return file.webkitRelativePath || file.name || ''
    },
    /** 解析上传目标父目录与最终文件名 */
    async resolveUploadTarget(file) {
      let parentId = this.currentParentId
      let fileName = file.name
      if (this.isFolder && file.webkitRelativePath) {
        const parts = String(file.webkitRelativePath).split('/').filter(Boolean)
        fileName = parts.pop() || file.name
        const dirRel = parts.join('/')
        if (dirRel) {
          parentId = await ensureWorkspaceDirPath(this.dataId, this.currentParentId, dirRel)
        }
      }
      return { parentId, fileName }
    },
    resetNavigation() {
      this.pathStack = []
    },
    async loadFolders() {
      if (!this.dataId) {
        this.folders = []
        return
      }
      this.loading = true
      try {
        this.folders = await listChildFolders(this.dataId, this.currentParentId)
      } catch (e) {
        this.folders = []
        this.$message.error(e.message || '加载文件夹失败')
      }
      this.loading = false
    },
    async enterFolder(folder) {
      this.pathStack.push(folder)
      await this.loadFolders()
    },
    async navigateToIndex(index) {
      if (index < 0) {
        this.pathStack = []
      } else {
        this.pathStack = this.pathStack.slice(0, index + 1)
      }
      await this.loadFolders()
    },
    async handleSubmit() {
      if (!this.files.length) {
        this.$message.warning('没有可上传的文件')
        return
      }
      if (!this.dataId) {
        this.$message.error('缺少项目 dataId')
        return
      }
      this.submitting = true
      try {
        if (this.resolveDuplicate) {
          await this.uploadWithDuplicateResolve()
          this.submitting = false
          return
        }

        const { results, errors } = await uploadFilesToDirectory(this.files, {
          dataId: this.dataId,
          parentId: this.currentParentId,
          isFolder: this.isFolder,
        })
        if (results.length) this.$message.success(`已上传 ${results.length} 个文件`)
        if (errors.length) this.$message.error(`${errors.length} 个文件上传失败`)
        if (results.length) {
          this.$emit('success')
          this.dialogVisible = false
        }
      } catch (e) {
        this.$message.error(e.message || '上传失败')
      }
      this.submitting = false
    },
    async uploadWithDuplicateResolve() {
      const results = []
      const errors = []
      // 先解析每个文件的目标名，统计冲突数
      const targets = []
      for (const file of this.files) {
        targets.push({ file, ...(await this.resolveUploadTarget(file)) })
      }

      // 按父目录缓存同级列表与展示名
      const siblingCache = new Map()
      const loadSiblings = async (parentId) => {
        const key = parentId || ''
        if (!siblingCache.has(key)) {
          const list = await listWorkspaceFiles(this.dataId, parentId || undefined)
          siblingCache.set(key, list)
        }
        return siblingCache.get(key)
      }

      let dupTotal = 0
      for (const t of targets) {
        const siblings = await loadSiblings(t.parentId)
        if (siblings.some((s) => s.fileType === 'file' && s.name === t.fileName)) {
          dupTotal += 1
        }
      }

      let applyToAllAction = null
      for (const t of targets) {
        const { file, parentId } = t
        let { fileName } = t
        try {
          const siblings = await loadSiblings(parentId)
          const existingNames = siblings.map((s) => s.name)
          const existing = siblings.find((s) => s.fileType === 'file' && s.name === fileName)

          if (existing) {
            let decision = applyToAllAction
              ? { action: applyToAllAction, applyToAll: true }
              : await this.resolveDuplicate({
                fileName,
                totalDuplicates: dupTotal,
              })

            if (decision && decision.applyToAll && decision.action) {
              applyToAllAction = decision.action
            }

            const action = decision && decision.action
            if (!action || action === 'cancel') {
              continue
            }
            if (action === 'replace' && existing.id) {
              try {
                await deleteWorkspaceNode(existing.id)
                const key = parentId || ''
                siblingCache.set(
                  key,
                  siblings.filter((s) => s.id !== existing.id),
                )
              } catch (e) {
                errors.push({ name: fileName, error: e.message || '替换失败' })
                continue
              }
            } else if (action === 'keepBoth') {
              fileName = generateKeepBothName(fileName, existingNames)
            } else {
              continue
            }
          }

          const created = await uploadWorkspaceFile(this.dataId, parentId, file, fileName)
          results.push({ name: fileName, id: created && created.id })
          const key = parentId || ''
          const cached = siblingCache.get(key) || []
          siblingCache.set(key, cached.concat([{ name: fileName, fileType: 'file', id: created && created.id }]))
        } catch (e) {
          errors.push({ name: t.fileName, error: e.message || '上传失败' })
        }
      }

      if (results.length) this.$message.success(`已上传 ${results.length} 个文件`)
      if (errors.length) this.$message.error(errors[0].error || `${errors.length} 个文件上传失败`)
      if (results.length) {
        this.$emit('success')
        this.dialogVisible = false
      }
    },
    handleClosed() {
      this.resetNavigation()
      this.folders = []
      this.$emit('close')
    },
  },
}
</script>

<style scoped>
.upload-modal-body {
  display: flex;
  gap: 16px;
  min-height: 280px;
}
.upload-modal-left,
.upload-modal-right {
  flex: 1;
  min-width: 0;
  border: 1px solid #e8e8ec;
  border-radius: 8px;
  padding: 12px;
  display: flex;
  flex-direction: column;
}
.section-label {
  font-size: 12px;
  color: #71717a;
  margin-bottom: 8px;
}
.breadcrumb-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px;
  margin-bottom: 10px;
  font-size: 13px;
}
.breadcrumb-item {
  border: none;
  background: transparent;
  color: #3b82f6;
  cursor: pointer;
  padding: 0;
}
.breadcrumb-item.current {
  color: #18181b;
  cursor: default;
  font-weight: 600;
}
.breadcrumb-sep {
  color: #a1a1aa;
}
.folder-loading,
.folder-empty {
  font-size: 13px;
  color: #a1a1aa;
  padding: 12px 0;
}
.folder-list,
.file-list {
  list-style: none;
  margin: 0;
  padding: 0;
  overflow: auto;
  flex: 1;
}
.folder-item,
.file-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px;
  border-radius: 6px;
  font-size: 13px;
}
.folder-item {
  cursor: pointer;
}
.folder-item:hover {
  background: #f4f4f5;
}
.folder-name,
.file-name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.folder-arrow {
  color: #a1a1aa;
}
</style>
