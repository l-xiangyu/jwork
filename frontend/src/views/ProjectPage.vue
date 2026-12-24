<template>
  <app-layout
    active-nav="home"
    :status-text="statusText"
    :status-type="statusType"
    :conversations="conversations"
    :active-conversation="projectId"
    :chat-history-open="chatHistoryOpen"
    @nav-change="onNavChange"
    @go-chat-home="goHome"
    @toggle-chat-history="toggleChatHistory"
    @select-conversation="navigateToProjectFromHistory"
    @delete-conversation="deleteConversationFromHistory"
  >
    <div class="project-page">
      <topic-desktop-panels
        :is-read-only="true"
        :show-detail="true"
        :show-project-resize-handle="true"
        :detail-fullscreen="detailFullscreen"
      >
        <template #sidebar>
          <div class="project-sidebar-shell">
            <project-info-card
              ref="projectInfoCard"
              :project-id="projectId"
              :project-name="projectTitle"
              :is-pinned="isPinned"
              :is-collaboration="isCollaboration"
              :user-role="userRole"
              :project-options="projectOptions"
              :projects-loading="projectsLoading"
              :rename-loading="renameLoading"
              :collaborator-text="collaboratorText"
              @workspace-home="goHome"
              @dropdown-open="loadWorkspaceProjects"
              @project-switch="onProjectSwitch"
              @share="onShareClick"
              @invite="onShareClick"
              @action="onProjectAction"
              @rename="onProjectRename"
            />
            <topic-sidebar
              :project-id="projectId"
              :workspace-id="workspaceKey"
              :topic-id="topicId"
              :is-read-only="true"
            >
              <!-- Tab 1: 项目文件（只读模式下仅有此 tab，不显示 tab 栏） -->
              <template #topicFiles>
                <chat-file-tree
                  :conversation-id="projectId"
                  :workspace-id="workspaceKey"
                  :project-folder="projectFolder"
                  :allow-edit="false"
                  @select-file="onSelectFile"
                />
              </template>

              <!-- 以下 tabs 在只读模式下不可见（不显示） -->
              <template #task>
                <div class="tab-placeholder-content">
                  <p class="tab-placeholder-hint">任务面板（后续实现）</p>
                </div>
              </template>
              <template #longMemory>
                <div class="tab-placeholder-content">
                  <p class="tab-placeholder-hint">长期记忆面板（后续实现）</p>
                </div>
              </template>
              <template #share>
                <div class="tab-placeholder-content">
                  <p class="tab-placeholder-hint">分享管理面板（后续实现）</p>
                </div>
              </template>
            </topic-sidebar>
          </div>
        </template>

        <template #detail>
          <file-detail-viewer
            :file="detailFile"
            @close="detailFile = null"
            @fullscreen-change="detailFullscreen = $event"
          />
        </template>
      </topic-desktop-panels>

      <project-share-dialog
        :visible.sync="shareDialogVisible"
        :project-name="projectTitle"
        :loading="shareLoading"
        @submit="onShareSubmit"
      />
      <project-share-success-dialog
        :visible.sync="shareSuccessVisible"
        :share-data="shareSuccessData"
        @close="shareSuccessData = null"
      />
    </div>
  </app-layout>
</template>

<script>
/**
 * 项目详情页 — 只读三栏布局（消息面板隐藏）
 * 对齐原版 ProjectPage/index.desktop.tsx
 */
import AppLayout from '@/components/AppLayout'
import ProjectInfoCard from '@/components/ProjectInfoCard'
import ProjectShareDialog from '@/components/project/ProjectShareDialog.vue'
import ProjectShareSuccessDialog from '@/components/project/ProjectShareSuccessDialog.vue'
import TopicDesktopPanels from '@/components/topic/TopicDesktopPanels'
import TopicSidebar from '@/components/topic/TopicSidebar'
import ChatFileTree from '@/components/ChatFileTree'
import FileDetailViewer from '@/components/detail/FileDetailViewer'
import { fetchWorkspaceProjects } from '@/api/workspace'
import { deleteProject } from '@/api/project'
import ConversationService from '@/services/chat/conversation/ConversationService'
import { buildProjectOptions } from '@/utils/projectList'
import { handleProjectAction, renameProject } from '@/services/project/ProjectActionService'
import { submitProjectShare } from '@/services/project/ProjectShareService'
import {
  loadSidebarConversations,
  navigateToConversationFromHistory,
} from '@/services/chat/sidebarChatHistoryService'
import { mapGetters, mapState } from 'vuex'

export default {
  name: 'ProjectPage',
  components: {
    AppLayout,
    ProjectInfoCard,
    ProjectShareDialog,
    ProjectShareSuccessDialog,
    TopicDesktopPanels,
    TopicSidebar,
    ChatFileTree,
    FileDetailViewer,
  },
  data() {
    return {
      detailFile: null,
      detailFullscreen: false,
      conversations: [],
      chatHistoryOpen: false,
      projectsLoading: false,
      renameLoading: false,
      shareDialogVisible: false,
      shareSuccessVisible: false,
      shareLoading: false,
      shareSuccessData: null,
    }
  },
  computed: {
    ...mapState('workspace', ['serviceStatus']),
    ...mapState('conversation', {
      storeConversations: 'conversations',
    }),
    ...mapGetters('workspace', ['selectedWorkspace']),
    projectId() {
      return this.$route.params.projectId || ''
    },
    currentProject() {
      return this.storeConversations[this.projectId] || null
    },
    projectTitle() {
      const conv = this.currentProject
      if (conv && conv.extra && conv.extra.title) return conv.extra.title
      return '未命名项目'
    },
    agentName() {
      const conv = this.currentProject
      const code = (conv && conv.extra && conv.extra.agentCode) || ''
      return code
    },
    workspaceLabel() {
      return this.$store.getters['workspace/workspaceLabel'] || '工作台'
    },
    workspaceKey() {
      const extra = this.currentProject && this.currentProject.extra
      if (extra && extra.workspace) return extra.workspace
      if (this.selectedWorkspace && this.selectedWorkspace.name) return this.selectedWorkspace.name
      return 'default'
    },
    projectFolder() {
      const extra = this.currentProject && this.currentProject.extra
      return (extra && extra.projectName) || ''
    },
    isPinned() {
      return !!(this.currentProject && this.currentProject.is_top)
    },
    isCollaboration() {
      const extra = this.currentProject && this.currentProject.extra
      return !!(extra && extra.isCollaboration)
    },
    userRole() {
      const extra = this.currentProject && this.currentProject.extra
      return (extra && extra.user_role) || 'owner'
    },
    collaboratorText() {
      const extra = this.currentProject && this.currentProject.extra
      const text = extra && extra.collaboratorText
      return text || '暂无协作者'
    },
    projectOptions() {
      return buildProjectOptions(this.storeConversations, this.workspaceKey)
    },
    statusText() {
      const s = this.serviceStatus || {}
      if (!s.isOnline) return '离线'
      if (s.isMaintenance) return s.maintenanceDescription || '维护中'
      if (s.isWebSocketConnecting) return '连接中…'
      return '服务正常'
    },
    statusType() {
      const s = this.serviceStatus || {}
      if (!s.isOnline) return 'offline'
      if (s.isMaintenance) return 'maintenance'
      if (s.isWebSocketConnecting) return 'connecting'
      return 'online'
    },
  },
  watch: {
    '$route.params.projectId': {
      immediate: true,
      handler(id) {
        if (!id) return
        this.$store.dispatch('editor/setConversationId', id)
      },
    },
  },
  mounted() {
    void this.loadSidebarConversations()
  },
  methods: {
    onSelectFile(file) {
      this.detailFile = file
    },
    onNavChange(nav) {
      if (nav === 'home') {
        this.$router.push('/').catch(() => {})
        return
      }
      this.$router.push('/?tab=' + nav).catch(() => {})
    },
    goHome() {
      this.chatHistoryOpen = false
      this.$router.push('/').catch(() => {})
    },
    toggleChatHistory() {
      this.chatHistoryOpen = !this.chatHistoryOpen
    },
    async loadSidebarConversations() {
      this.conversations = await loadSidebarConversations()
    },
    navigateToProjectFromHistory(convId) {
      this.chatHistoryOpen = false
      navigateToConversationFromHistory({
        router: this.$router,
        conversations: this.conversations,
        store: this.$store,
        convId,
      })
    },
    async deleteConversationFromHistory(convId) {
      try {
        await this.$confirm('确定删除该对话？删除后将不可恢复。', '删除对话', {
          confirmButtonText: '确定', cancelButtonText: '取消', type: 'warning',
        })
        const isCurrent = convId === this.projectId
        ConversationService.deleteConversation(convId)
        await deleteProject(convId).catch(() => {})
        const remaining = this.conversations.filter((c) => c.id !== convId)
        this.conversations = remaining
        if (isCurrent && remaining.length) {
          navigateToConversationFromHistory({
            router: this.$router,
            conversations: remaining,
            store: this.$store,
            convId: remaining[0].id,
          })
        } else if (isCurrent) {
          this.goHome()
        }
        this.$message.success('对话已删除')
      } catch { /* 取消 */ }
    },
    async loadWorkspaceProjects() {
      if (this.projectsLoading) return
      this.projectsLoading = true
      try {
        await fetchWorkspaceProjects(this.workspaceKey)
      } catch (e) {
        console.warn('[ProjectPage] fetchWorkspaceProjects failed:', e)
      } finally {
        this.projectsLoading = false
      }
    },
    onProjectSwitch(project) {
      if (!project || !project.id || project.id === this.projectId) return
      this.$router.push('/project/' + encodeURIComponent(project.id)).catch(() => {})
    },
    onShareClick() {
      if (!this.projectFolder) {
        if (this.$message) this.$message.warning('项目目录未就绪，暂无法分享')
        return
      }
      this.shareDialogVisible = true
    },
    async onShareSubmit(form) {
      this.shareLoading = true
      try {
        const data = await submitProjectShare({
          workspace: this.workspaceKey,
          projectFolder: this.projectFolder,
          projectName: this.projectTitle,
          shareType: form.shareType,
          password: form.password,
        })
        this.shareDialogVisible = false
        this.shareSuccessData = data
        this.shareSuccessVisible = true
      } catch (e) {
        if (this.$message) this.$message.error('分享失败: ' + (e && e.message || e))
      } finally {
        this.shareLoading = false
      }
    },
    async onProjectAction(key) {
      const result = await handleProjectAction(this, {
        store: this.$store,
        router: this.$router,
        projectId: this.projectId,
        projectName: this.projectTitle,
        isPinned: this.isPinned,
        key,
      })
      if (result && result.startRename) {
        const card = this.$refs.projectInfoCard
        if (card && card.startRename) card.startRename()
      }
    },
    async onProjectRename({ name }) {
      this.renameLoading = true
      try {
        await renameProject(this, {
          store: this.$store,
          projectId: this.projectId,
          projectName: name,
          topicId: this.topicId,
        })
        const card = this.$refs.projectInfoCard
        if (card) card.isRenaming = false
      } catch (e) {
        if (this.$message) this.$message.error('重命名失败: ' + (e && e.message || e))
      } finally {
        this.renameLoading = false
      }
    },
  },
}
</script>

<style scoped>
.project-page {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  height: 100%;
}
.project-sidebar-shell {
  display: flex;
  flex-direction: column;
  gap: 8px;
  height: 100%;
  min-height: 0;
  padding: 8px;
}
</style>
