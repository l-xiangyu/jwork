<template>
  <!-- 当前项目内选择目标文件夹（移动 / 复制） -->
  <el-dialog
    :visible.sync="dialogVisible"
    :title="dialogTitle"
    width="520px"
    :close-on-click-modal="false"
    data-testid="select-directory-modal"
    @closed="handleClosed"
  >
    <div class="select-dir-body">
      <p class="section-label">选择目标文件夹</p>
      <div class="breadcrumb-row" data-testid="select-dir-breadcrumb">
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
      <ul v-else class="folder-list" data-testid="select-dir-folder-list">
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

      <p v-if="disabledTarget" class="disabled-hint">{{ disabledHint }}</p>
    </div>

    <span slot="footer" class="dialog-footer">
      <el-button :disabled="submitting" @click="dialogVisible = false">取 消</el-button>
      <el-button
        type="primary"
        data-testid="select-dir-submit"
        :loading="submitting"
        :disabled="disabledTarget || !dataId"
        @click="handleSubmit"
      >
        {{ submitting ? actionLabel + '中…' : actionLabel + '到这里' }}
      </el-button>
    </span>
  </el-dialog>
</template>

<script>
import { listChildFolders } from '@/services/file/FileUploadService'

export default {
  name: 'SelectDirectoryModal',
  props: {
    visible: { type: Boolean, default: false },
    /** move | copy */
    operationType: {
      type: String,
      default: 'move',
      validator: (v) => ['move', 'copy'].includes(v),
    },
    /** 项目 dataId */
    dataId: { type: String, default: '' },
    /** 待操作节点 id（用于禁用非法目标） */
    sourceIds: { type: Array, default: () => [] },
    /** 待操作文件夹 id（进入自身或子目录时禁用） */
    sourceFolderIds: { type: Array, default: () => [] },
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
    isCopy() {
      return this.operationType === 'copy'
    },
    dialogTitle() {
      return this.isCopy ? '复制到' : '移动到'
    },
    actionLabel() {
      return this.isCopy ? '复制' : '移动'
    },
    disabledHint() {
      return this.isCopy
        ? '不能复制到选中文件夹自身或其子目录中'
        : '不能将文件夹移动到自身或其子目录中'
    },
    currentParentId() {
      if (!this.pathStack.length) return null
      return this.pathStack[this.pathStack.length - 1].id || null
    },
    disabledTarget() {
      const folderIds = (this.sourceFolderIds || []).filter(Boolean)
      if (!folderIds.length) return false
      const blocked = new Set(folderIds)
      if (this.currentParentId && blocked.has(this.currentParentId)) return true
      return this.pathStack.some((seg) => seg && seg.id && blocked.has(seg.id))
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
    handleSubmit() {
      if (this.disabledTarget || !this.dataId) return
      this.$emit('submit', {
        targetParentId: this.currentParentId,
        operationType: this.operationType,
      })
    },
    handleClosed() {
      this.resetNavigation()
      this.folders = []
      this.submitting = false
    },
    setSubmitting(val) {
      this.submitting = val
    },
  },
}
</script>

<style scoped>
.select-dir-body {
  min-height: 280px;
  display: flex;
  flex-direction: column;
}
.section-label {
  margin: 0 0 8px;
  font-size: 12px;
  color: #71717a;
}
.breadcrumb-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px;
  margin-bottom: 10px;
  font-size: 12px;
}
.breadcrumb-item {
  border: none;
  background: none;
  padding: 2px 4px;
  cursor: pointer;
  color: #3b82f6;
  border-radius: 4px;
}
.breadcrumb-item.current {
  color: #18181b;
  font-weight: 600;
  cursor: default;
}
.breadcrumb-sep {
  color: #a1a1aa;
}
.folder-list {
  list-style: none;
  margin: 0;
  padding: 0;
  overflow-y: auto;
  flex: 1;
  border: 1px solid #e8e8ec;
  border-radius: 8px;
}
.folder-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 12px;
  cursor: pointer;
  font-size: 13px;
}
.folder-item:hover {
  background: #f4f4f5;
}
.folder-name {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.folder-arrow {
  color: #a1a1aa;
}
.folder-loading,
.folder-empty {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #a1a1aa;
  font-size: 13px;
  border: 1px solid #e8e8ec;
  border-radius: 8px;
}
.disabled-hint {
  margin: 8px 0 0;
  font-size: 12px;
  color: #dc2626;
}
</style>
