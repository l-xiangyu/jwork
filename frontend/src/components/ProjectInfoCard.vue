<template>
  <!--
    项目信息卡片 — F-2 基础显示 + F-3 操作按钮
    对齐原版 ProjectCard/index.tsx
  -->
  <div
    v-if="projectId"
    class="project-info-card"
    :class="{ 'project-info-card--expanded': isDropdownOpen }"
    data-testid="project-info-card"
  >
    <div v-if="isRenaming" class="project-card-rename" data-testid="project-card-rename">
      <inline-rename-input
        :value="editingName"
        placeholder="未命名项目"
        :disabled="renameLoading"
        @input="editingName = $event"
        @submit="onRenameSubmit"
        @cancel="cancelRename"
      />
    </div>

    <div v-else class="project-card-header">
      <a
        href="/"
        class="project-selector"
        data-testid="project-selector"
        @click.prevent="onSelectorClick"
        @mouseenter="isHovered = true"
        @mouseleave="isHovered = false"
        @focus="isHovered = true"
        @blur="isHovered = false"
      >
        <div
          class="project-icon-wrap"
          :class="{ 'project-icon-wrap--hover': isHovered }"
          aria-hidden="true"
        >
          <svg
            v-if="isHovered"
            class="project-icon-arrow"
            viewBox="0 0 24 24"
            width="16"
            height="16"
            fill="none"
            stroke="currentColor"
            stroke-width="2"
            stroke-linecap="round"
            stroke-linejoin="round"
          >
            <path d="m12 19-7-7 7-7" />
            <path d="M19 12H5" />
          </svg>
          <svg
            v-else
            class="project-icon-folder"
            viewBox="0 0 61 60"
            width="16"
            height="16"
            fill="none"
            xmlns="http://www.w3.org/2000/svg"
          >
            <path
              d="M16 9H50.5C54 9 55.75 10.75 55.75 14.25V42.75C55.75 46.25 54 48 50.5 48H16C12.5 48 10.75 46.25 10.75 42.75V14.25C10.75 10.75 12.5 9 16 9Z"
              fill="#FF9C55"
            />
            <path
              d="M16.2898 14.8429L47.2905 10.6726C50.4355 10.2495 52.2198 11.6123 52.6434 14.7608L56.0923 40.3991C56.5159 43.5477 55.1551 45.3335 52.0101 45.7566L21.0094 49.9269C17.8644 50.35 16.0801 48.9872 15.6565 45.8387L12.2076 20.2004C11.784 17.0518 13.1448 15.266 16.2898 14.8429Z"
              fill="white"
            />
            <path
              d="M1.75 11.3333C1.75 9.91879 2.31189 8.56225 3.31207 7.56207C4.31225 6.56189 5.66878 6 7.08325 6H22.6675C23.826 6.00007 24.9529 6.37733 25.8779 7.07474C26.8029 7.77215 27.4757 8.75178 27.7945 9.8655L29.233 14.8883H53.4175C54.1179 14.8884 54.8115 15.0264 55.4585 15.2946C56.1056 15.5627 56.6935 15.9557 57.1887 16.4511C57.6839 16.9465 58.0766 17.5346 58.3445 18.1818C58.6124 18.829 58.7502 19.5226 58.75 20.223V48.6675C58.7498 50.0818 58.1878 51.4382 57.1876 52.4382C56.1875 53.4382 54.8311 54 53.4167 54H7.0825C5.66816 53.9998 4.31182 53.4378 3.31181 52.4377C2.31179 51.4375 1.75 50.0811 1.75 48.6668V11.3325V11.3333Z"
              fill="#FFD977"
            />
          </svg>
        </div>

        <div class="project-text">
          <div class="project-title-row">
            <p class="project-name" data-testid="project-name">{{ displayTitle }}</p>
            <project-pinned-badge v-if="showPinnedBadge" />
            <project-collaboration-badge v-if="showCollaborationBadge" />
          </div>
        </div>
      </a>
    </div>

    <project-switch-dropdown
      :open="isDropdownOpen"
      :projects="projectOptions"
      :selected-project-id="projectId"
      :loading="projectsLoading"
      @close="closeDropdown"
      @select="onProjectSelect"
    />

    <project-card-share-section
      v-if="showShareSection"
      :visible="true"
      :collaborator-text="collaboratorText"
      @invite="$emit('invite')"
    />
  </div>
</template>

<script>
import ProjectPinnedBadge from '@/components/project/ProjectPinnedBadge.vue'
import ProjectCollaborationBadge from '@/components/project/ProjectCollaborationBadge.vue'
import ProjectSwitchDropdown from '@/components/project/ProjectSwitchDropdown.vue'
import ProjectActionsMenu from '@/components/project/ProjectActionsMenu.vue'
import { canShareProject, canManageProject } from '@/utils/projectPermission'
import { ProjectActionMenuKey } from '@/constants/projectActions'

export default {
  name: 'ProjectInfoCard',
  components: {
    ProjectPinnedBadge,
    ProjectCollaborationBadge,
    ProjectSwitchDropdown,
    ProjectActionsMenu
  },
  props: {
    projectId: {
      type: String,
      default: '',
    },
    projectName: {
      type: String,
      default: '',
    },
    workspaceName: {
      type: String,
      default: '工作台',
    },
    isPinned: {
      type: Boolean,
      default: false,
    },
    isCollaboration: {
      type: Boolean,
      default: false,
    },
    userRole: {
      type: String,
      default: 'owner',
    },
    projectOptions: {
      type: Array,
      default: () => [],
    },
    projectsLoading: {
      type: Boolean,
      default: false,
    },
    renameLoading: {
      type: Boolean,
      default: false,
    },
    collaboratorText: {
      type: String,
      default: '暂无协作者',
    },
  },
  data() {
    return {
      isHovered: false,
      isDropdownOpen: false,
      isMoreMenuOpen: false,
      isRenaming: false,
      editingName: '',
    }
  },
  computed: {
    menuProject() {
      return {
        id: this.projectId,
        is_pinned: this.isPinned,
      }
    },
    displayTitle() {
      if (this.isHovered) return '返回'
      return this.projectName || '未命名项目'
    },
    showPinnedBadge() {
      return !this.isHovered && this.isPinned
    },
    showCollaborationBadge() {
      return !this.isHovered && this.isCollaboration
    },
    canShare() {
      return canShareProject(this.userRole)
    },
    canRename() {
      return canManageProject(this.userRole)
    },
    canManage() {
      return canManageProject(this.userRole)
    },
    showShareSection() {
      return this.canManage && !this.isRenaming && !this.isDropdownOpen
    },
  },
  watch: {
    projectName(name) {
      if (!this.isRenaming) this.editingName = name || ''
    },
    renameLoading(val, oldVal) {
      if (oldVal && !val && !this.isRenaming) {
        this.editingName = this.projectName || ''
      }
      if (oldVal && !val) {
        this.isRenaming = false
      }
    },
  },
  methods: {
    onSelectorClick() {
      this.$emit('workspace-home')
    },
    toggleDropdown() {
      const next = !this.isDropdownOpen
      this.isDropdownOpen = next
      if (next) {
        this.isMoreMenuOpen = false
        this.$emit('dropdown-open')
      }
    },
    closeDropdown() {
      this.isDropdownOpen = false
    },
    toggleMoreMenu() {
      const next = !this.isMoreMenuOpen
      this.isMoreMenuOpen = next
      if (next) this.isDropdownOpen = false
    },
    closeMoreMenu() {
      this.isMoreMenuOpen = false
    },
    onMenuAction(key) {
      if (key === ProjectActionMenuKey.Rename) {
        this.startRename()
        return
      }
      this.$emit('action', key)
    },
    startRename() {
      if (!this.canRename) return
      this.closeMoreMenu()
      this.editingName = this.projectName || ''
      setTimeout(() => {
        this.isRenaming = true
      }, 200)
    },
    cancelRename() {
      this.isRenaming = false
      this.editingName = this.projectName || ''
    },
    onRenameSubmit() {
      const name = String(this.editingName || '').trim()
      if (!name || name === String(this.projectName || '').trim()) {
        this.cancelRename()
        return
      }
      this.$emit('rename', { name })
    },
    onProjectSelect(project) {
      this.$emit('project-switch', project)
    },
  },
}
</script>

<style scoped>
.project-info-card {
  position: relative;
  flex-shrink: 0;
  width: 100%;
  border: 1px solid #e4e4e7;
  border-radius: 8px;
  background: #fff;
  overflow: hidden;
}

.project-info-card--expanded {
  overflow: visible;
  z-index: 20;
}

.project-card-rename {
  padding: 8px;
}

.project-card-header {
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 8px;
}

.project-selector {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  flex: 1;
  text-decoration: none;
  color: inherit;
  cursor: pointer;
  border-radius: 6px;
}

.project-icon-wrap {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border-radius: 8px;
  background: rgba(253, 224, 71, 0.2);
  transition: background-color 0.2s ease;
}

.project-icon-wrap--hover {
  background: #f4f4f5;
  color: #18181b;
}

.project-icon-folder,
.project-icon-arrow {
  display: block;
  flex-shrink: 0;
}

.project-text {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
  flex: 1;
}

.project-title-row {
  display: flex;
  align-items: center;
  gap: 4px;
  min-width: 0;
}

.project-name {
  margin: 0;
  font-size: 14px;
  font-weight: 600;
  line-height: 20px;
  color: #18181b;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  min-width: 0;
  flex: 1;
}

.workspace-name {
  margin: 0;
  font-size: 12px;
  line-height: 16px;
  color: #71717a;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.project-actions {
  position: relative;
  display: flex;
  flex-shrink: 0;
  align-items: center;
  gap: 4px;
}

.action-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  padding: 0;
  border: 1px solid #e4e4e7;
  border-radius: 6px;
  background: #fff;
  color: #18181b;
  cursor: pointer;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.04);
}

.action-btn:hover {
  background: #f4f4f5;
}
</style>
