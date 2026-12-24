<template>
  <el-dialog
    :visible.sync="dialogVisible"
    title="从其他项目导入"
    width="720px"
    :close-on-click-modal="false"
    data-testid="import-from-other-project-modal"
    @closed="handleClosed"
  >
    <div class="import-toolbar">
      <div class="breadcrumb-row" data-testid="import-modal-breadcrumb">
        <button
          type="button"
          class="breadcrumb-item"
          :class="{ current: viewMode === 'workspace' }"
          @click="goWorkspace"
        >
          工作区
        </button>
        <template v-if="viewMode !== 'workspace'">
          <span class="breadcrumb-sep">/</span>
          <button
            type="button"
            class="breadcrumb-item"
            :class="{ current: viewMode === 'project' }"
            @click="goProject"
          >
            {{ selectedWorkspaceName || '项目' }}
          </button>
        </template>
        <template v-if="viewMode === 'directory'">
          <span class="breadcrumb-sep">/</span>
          <span class="breadcrumb-item current">{{ selectedProjectName }}</span>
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
        </template>
      </div>
      <el-input
        v-model="searchQuery"
        size="small"
        clearable
        placeholder="搜索…"
        class="search-input"
        data-testid="import-modal-search"
      />
    </div>

    <div v-if="loading" class="import-loading">加载中…</div>

    <!-- 工作区列表 -->
    <ul v-else-if="viewMode === 'workspace'" class="import-list" data-testid="import-workspace-list">
      <li
        v-for="ws in filteredWorkspaces"
        :key="ws"
        class="import-item"
        @click="selectWorkspace(ws)"
      >
        <span class="item-icon">🗂️</span>
        <span class="item-name">{{ ws }}</span>
        <span class="item-arrow">›</span>
      </li>
      <li v-if="!filteredWorkspaces.length" class="import-empty">暂无工作区</li>
    </ul>

    <!-- 项目列表 -->
    <ul v-else-if="viewMode === 'project'" class="import-list" data-testid="import-project-list">
      <li
        v-for="proj in filteredProjects"
        :key="proj.id"
        class="import-item"
        @click="selectProject(proj)"
      >
        <span class="item-icon">📂</span>
        <span class="item-name">{{ proj.project_name }}</span>
        <span class="item-arrow">›</span>
      </li>
      <li v-if="!filteredProjects.length" class="import-empty">暂无项目</li>
    </ul>

    <!-- 文件列表（带复选框） -->
    <ul v-else class="import-list" data-testid="import-file-list">
      <li
        v-for="entry in filteredEntries"
        :key="entry.path"
        class="import-item file-row"
      >
        <el-checkbox
          :value="selectedPaths.has(entry.path)"
          @change="(val) => toggleSelection(entry, val)"
          @click.native.stop
        />
        <span class="item-icon">{{ entry.dir ? '📁' : '📄' }}</span>
        <span
          class="item-name"
          :class="{ clickable: entry.dir }"
          @click="entry.dir ? enterFolder(entry) : toggleSelection(entry, !selectedPaths.has(entry.path))"
        >
          {{ entry.name }}
        </span>
        <span v-if="entry.dir" class="item-arrow" @click.stop="enterFolder(entry)">›</span>
      </li>
      <li v-if="!filteredEntries.length" class="import-empty">暂无文件</li>
    </ul>

    <span slot="footer" class="dialog-footer">
      <span v-if="viewMode === 'directory'" class="selected-count">
        已选 {{ selectedPaths.size }} 项
      </span>
      <el-button :disabled="submitting" @click="dialogVisible = false">取 消</el-button>
      <el-button
        type="primary"
        data-testid="import-modal-submit"
        :loading="submitting"
        :disabled="selectedPaths.size === 0"
        @click="handleSubmit"
      >
        {{ submitting ? '导入中…' : '确认导入' }}
      </el-button>
    </span>
  </el-dialog>
</template>

<script>
import { mapState } from 'vuex'
import { buildProjectOptions } from '@/utils/projectList'
import { listDirectoryEntries, copyFilesToDirectory } from '@/services/file/FileUploadService'
import { apiFetch } from '@/utils/ajaxResult'

export default {
  name: 'ImportFromOtherProjectModal',
  props: {
    visible: { type: Boolean, default: false },
    /** 当前项目 ID，导入目标 */
    currentProjectId: { type: String, default: '' },
    /** 导入目标目录，如 chat/proj_xxx */
    targetDir: { type: String, required: true },
    workspaceId: { type: String, default: 'default' },
  },
  data() {
    return {
      dialogVisible: false,
      viewMode: 'workspace',
      loading: false,
      submitting: false,
      workspaces: [],
      selectedWorkspace: '',
      selectedProject: null,
      pathStack: [],
      entries: [],
      selectedPaths: new Set(),
      searchQuery: '',
    }
  },
  computed: {
    ...mapState('conversation', ['conversations']),
    selectedWorkspaceName() {
      return this.selectedWorkspace || ''
    },
    selectedProjectName() {
      return (this.selectedProject && this.selectedProject.project_name) || ''
    },
    sourceDir() {
      if (!this.selectedProject) return ''
      const base = `chat/${this.selectedProject.id}`
      if (!this.pathStack.length) return base
      return this.pathStack[this.pathStack.length - 1].path
    },
    projectOptions() {
      return buildProjectOptions(this.conversations, this.selectedWorkspace || 'default')
        .filter((p) => p.id !== this.currentProjectId)
    },
    filteredWorkspaces() {
      const q = this.searchQuery.trim().toLowerCase()
      const list = this.workspaces
      if (!q) return list
      return list.filter((ws) => ws.toLowerCase().includes(q))
    },
    filteredProjects() {
      const q = this.searchQuery.trim().toLowerCase()
      const list = this.projectOptions
      if (!q) return list
      return list.filter((p) => String(p.project_name).toLowerCase().includes(q))
    },
    filteredEntries() {
      const q = this.searchQuery.trim().toLowerCase()
      const list = this.entries
      if (!q) return list
      return list.filter((e) => e.name.toLowerCase().includes(q))
    },
  },
  watch: {
    visible: {
      immediate: true,
      handler(val) {
        this.dialogVisible = val
        if (val) this.initModal()
      },
    },
    dialogVisible(val) {
      this.$emit('update:visible', val)
    },
  },
  methods: {
    async initModal() {
      this.viewMode = 'workspace'
      this.selectedWorkspace = ''
      this.selectedProject = null
      this.pathStack = []
      this.entries = []
      this.selectedPaths = new Set()
      this.searchQuery = ''
      await this.loadWorkspaces()
    },
    async loadWorkspaces() {
      this.loading = true
      try {
        const resp = await apiFetch('/api/ws/list')
        const data = await resp.json()
        this.workspaces = Array.isArray(data) ? data : []
        if (!this.workspaces.length) this.workspaces = ['default']
      } catch (e) {
        this.workspaces = ['default']
      }
      this.loading = false
    },
    selectWorkspace(ws) {
      this.selectedWorkspace = ws
      this.viewMode = 'project'
      this.searchQuery = ''
    },
    goWorkspace() {
      this.viewMode = 'workspace'
      this.selectedProject = null
      this.pathStack = []
      this.entries = []
      this.searchQuery = ''
    },
    goProject() {
      if (!this.selectedWorkspace) return
      this.viewMode = 'project'
      this.selectedProject = null
      this.pathStack = []
      this.entries = []
      this.searchQuery = ''
    },
    async selectProject(proj) {
      this.selectedProject = proj
      this.viewMode = 'directory'
      this.pathStack = []
      this.searchQuery = ''
      await this.loadEntries()
    },
    async loadEntries() {
      if (!this.sourceDir) return
      this.loading = true
      try {
        this.entries = await listDirectoryEntries(this.sourceDir)
        this.entries.sort((a, b) => {
          if (a.dir !== b.dir) return a.dir ? -1 : 1
          return a.name.localeCompare(b.name)
        })
      } catch (e) {
        this.entries = []
        this.$message.error(e.message || '加载文件失败')
      }
      this.loading = false
    },
    async enterFolder(folder) {
      this.pathStack.push(folder)
      await this.loadEntries()
    },
    async navigateToIndex(index) {
      if (index < 0) {
        this.pathStack = []
      } else {
        this.pathStack = this.pathStack.slice(0, index + 1)
      }
      await this.loadEntries()
    },
    toggleSelection(entry, checked) {
      const next = new Set(this.selectedPaths)
      if (checked) {
        next.add(entry.path)
      } else {
        next.delete(entry.path)
      }
      this.selectedPaths = next
    },
    async handleSubmit() {
      if (!this.selectedPaths.size) return
      this.submitting = true
      try {
        await copyFilesToDirectory(Array.from(this.selectedPaths), this.targetDir)
        this.$message.success(`已导入 ${this.selectedPaths.size} 项`)
        this.$emit('success')
        this.dialogVisible = false
      } catch (e) {
        this.$message.error(e.message || '导入失败')
      }
      this.submitting = false
    },
    handleClosed() {
      this.$emit('close')
    },
  },
}
</script>

<style scoped>
.import-toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
}
.breadcrumb-row {
  flex: 1;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  min-width: 0;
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
.search-input {
  width: 180px;
  flex-shrink: 0;
}
.import-list {
  list-style: none;
  margin: 0;
  padding: 0;
  max-height: 360px;
  overflow-y: auto;
  border: 1px solid #e8e8ec;
  border-radius: 8px;
}
.import-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  cursor: pointer;
  font-size: 13px;
  border-bottom: 1px solid #f4f4f5;
}
.import-item:last-child {
  border-bottom: none;
}
.import-item:hover {
  background: #fafafa;
}
.file-row {
  cursor: default;
}
.item-icon {
  flex-shrink: 0;
}
.item-name {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.item-name.clickable {
  cursor: pointer;
}
.item-arrow {
  color: #a1a1aa;
  cursor: pointer;
}
.import-empty,
.import-loading {
  padding: 48px 16px;
  text-align: center;
  color: #a1a1aa;
  font-size: 13px;
  border: 1px dashed #e8e8ec;
  border-radius: 8px;
}
.selected-count {
  float: left;
  line-height: 32px;
  font-size: 13px;
  color: #71717a;
}
</style>
