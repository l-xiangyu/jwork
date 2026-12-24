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
    <div class="topic-page" data-testid="topic-page">
      <topic-desktop-panels
        :is-read-only="false"
        :show-detail="hasDetailTabs"
        :show-project-resize-handle="true"
        :history-panel-open="false"
        :detail-fullscreen="detailFullscreen"
      >
        <template #sidebar>
          <div class="topic-sidebar-shell">
            <project-info-card
              :project-id="projectId"
              :project-name="projectTitle"
              :is-pinned="isPinned"
              :is-collaboration="isCollaboration"
              :user-role="userRole"
              :project-options="projectOptions"
              :collaborator-text="collaboratorText"
              @workspace-home="goHome"
              @project-switch="onProjectSwitch"
            />
            <topic-sidebar
              :project-id="projectId"
              :workspace-id="workspaceKey"
              :topic-id="topicId"
              :is-read-only="false"
            >
              <!-- Tab 1: 项目文件 -->
              <template #topicFiles>
                <chat-file-tree
                  :conversation-id="projectId"
                  :workspace-id="workspaceKey"
                  :project-folder="projectFolder"
                  :allow-edit="true"
                  @select-file="onSelectFile"
                />
              </template>

              <!-- Tab 2: 任务（编辑模式下可见） -->
              <template #task>
                <div class="tab-placeholder-content">
                  <p class="tab-placeholder-hint">任务面板（后续实现）</p>
                </div>
              </template>

              <!-- Tab 3: 长期记忆 -->
              <template #longMemory>
                <div class="tab-placeholder-content">
                  <p class="tab-placeholder-hint">长期记忆面板（后续实现）</p>
                </div>
              </template>

              <!-- Tab 4: 分享管理 -->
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
            ref="detailViewer"
            :file="detailFile"
            :project-id="projectId"
            @close="onDetailAllClosed"
            @tabs-change="hasDetailTabs = $event"
            @fullscreen-change="detailFullscreen = $event"
          />
        </template>

        <template #chat="{ collapsed, toggleCollapse }">
          <div class="topic-message-panel" data-testid="topic-message-panel">
            <!-- 对话头部（J-1） -->
            <topic-message-header
              :topic-name="topicTitle"
              :topic-status="topicStatus"
              :detail-panel-visible="hasDetailTabs"
              :is-conversation-panel-collapsed="collapsed"
              :share-disabled="true"
              :delete-disabled="!canDeleteTopic"
              :allow-rename="true"
              @toggle-conversation="toggleCollapse"
              @share="onShareTopic"
              @rename="onTopicRename"
              @ai-rename="onAiRenameTopic"
              @delete="onDeleteTopic"
            />

            <!-- 消息列表区（K-1） -->
            <topic-message-list
              ref="messageList"
              :messages="messages"
              :loading="isMessagesLoading"
              :topic-mode="topicMode"
              :topic-id="topicId"
              :project-id="projectId"
              :workspace-id="workspaceId"
              :workspace-key="workspaceKey"
              :source-topic-name="topicTitle"
              :copy-loading-message-id="copyLoadingMessageId"
              :show-loading="showMessageLoading"
              :is-streaming="isStreamActive"
              :topic-status="topicStatus"
              :stream-snapshot="streamSnapshot"
              @example-click="onExampleClick"
              @copy-topic="onCopyTopic"
              @branch-from="onBranchFrom"
              @suggest-click="onSuggestClick"
              @mention-click="onMessageFileMentionClick"
              @attachment-click="onMessageAttachmentClick"
              @citation-click="onCitationClick"
              @messages-change="onMessagesChange"
              @reedit="onReeditMessage"
              @interrupt-if-needed="onInterruptForUndo"
            />

            <!-- 底部输入区（J-2） -->
            <topic-composer-bottom
              ref="composer"
              :topic-mode.sync="topicMode"
              :agent-code="agentName"
              :messages-length="messagesLength"
              :is-task-running="isTaskRunning"
              :is-sending="isSending"
              :stop-event-loading="stopEventLoading"
              :task-steps="taskSteps"
              @send="onComposerSend"
              @interrupt="onComposerInterrupt"
              @mode-change="onModeChange"
              @mention-click="onComposerMentionClick"
            />
          </div>
        </template>

      </topic-desktop-panels>
    </div>
  </app-layout>
</template>

<script>
/**
 * 话题对话页 — 独立入口（与 Home.vue 解耦）
 * 对齐原版 TopicPage/index.desktop.tsx
 *
 * I-0：占位骨架，不含 ChatSubSider（消息/AI机器人 分段）
 */
import AppLayout from '@/components/AppLayout'
import ProjectInfoCard from '@/components/ProjectInfoCard'
import TopicDesktopPanels from '@/components/topic/TopicDesktopPanels'
import TopicSidebar from '@/components/topic/TopicSidebar'
import FileDetailViewer from '@/components/detail/FileDetailViewer'
import ChatFileTree from '@/components/ChatFileTree'
import TopicMessageHeader from '@/components/topic/TopicMessageHeader'
import TopicComposerBottom from '@/components/topic/TopicComposerBottom'
import TopicMessageList from '@/components/topic/TopicMessageList'
import topicStreamService from '@/services/chat/TopicStreamService'
import { copyTopicFromAssistantMessage } from '@/services/chat/TopicCopyService'
import { getMessageCopyId } from '@/utils/topicCopyMessage'
import {
  getTopicMessagesCache,
  clearTopicMessagesCache,
} from '@/utils/topicMessageCache'
import { fetchConversationMessages } from '@/api/topicMessages'
import { transformEnvelopeMessage } from '@/utils/topicStreamState'
import { topicStreamState } from '@/utils/topicStreamState'
import { buildProjectOptions } from '@/utils/projectList'
import openMessageFileService from '@/services/chat/openMessageFileService'
import {
  confirmDeleteTopic,
  deleteTopicAndNavigate,
  canDeleteTopic as resolveCanDeleteTopic,
} from '@/services/chat/TopicDeleteService'
import topicSendFlow, { isTopicTaskRunning } from '@/services/chat/topicSendFlow'
import { TOPIC_STATUS } from '@/constants/topicSendFlow'
import {
  createTopicReadProgressService,
  resolveReadProgressPayloadFromMessages,
} from '@/services/chat/topicReadProgressService'
import { syncTopicStatusPatch } from '@/services/chat/topicStatusSyncService'
import {
  flushPreviousTopicReadProgress,
} from '@/services/chat/TopicSwitchService'
import {
  loadSidebarConversations,
  navigateToConversationFromHistory,
} from '@/services/chat/sidebarChatHistoryService'
import { bootstrapTopicPageContext } from '@/services/topic/TopicPageBootstrapService'
import { deleteProject } from '@/api/project'
import ConversationService from '@/services/chat/conversation/ConversationService'
import { mapGetters, mapState } from 'vuex'

export default {
  name: 'TopicPage',
  components: {
    AppLayout,
    ProjectInfoCard,
    TopicDesktopPanels,
    TopicSidebar,
    ChatFileTree,
    FileDetailViewer,
    TopicMessageHeader,
    TopicComposerBottom,
    TopicMessageList,
  },
  data() {
    return {
      detailFile: null,
      detailFullscreen: false,
      hasDetailTabs: false,
      conversations: [],
      chatHistoryOpen: false,
      historyPanelOpen: false,
      topicMode: '',
      messages: [],
      isMessagesLoading: true,
      isSending: false,
      stopEventLoading: false,
      taskSteps: [],
      copyLoadingMessageId: '',
      showMessageLoading: false,
      isStreamActive: false,
      streamSnapshot: {},
      projectAttachments: [],
      previousTopicId: '',
      isTopicMessagesReady: false,
      topicCount: 0,
      topicLoadSeq: 0,
      readProgressService: null,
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
    topicId() {
      return this.$route.params.topicId || ''
    },
    workspaceId() {
      if (this.selectedWorkspace && this.selectedWorkspace.id) {
        return this.selectedWorkspace.id
      }
      const extra = this.currentProject && this.currentProject.extra
      return (extra && extra.workspace_id) || ''
    },
    currentProject() {
      return this.storeConversations[this.projectId] || null
    },
    projectTitle() {
      const conv = this.currentProject
      if (conv && conv.extra && conv.extra.title) return conv.extra.title
      return '未命名项目'
    },
    topicTitle() {
      const name = this.$store.getters['topic/getTopicName'](this.topicId)
      return name || '未命名话题'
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
    topicStatus() {
      const topic = this.$store.getters['topic/getTopic'](this.topicId)
      return (topic && (topic.task_status || topic.status)) || 'waiting'
    },
    canDeleteTopic() {
      const count = this.topicCount || (this.$store.state.topic.currentTopic ? 1 : 0)
      return resolveCanDeleteTopic(count)
    },
    isTaskRunning() {
      return isTopicTaskRunning({
        topicStatus: this.topicStatus,
        isStreamActive: this.isStreamActive,
        showMessageLoading: this.showMessageLoading,
        isSending: this.isSending,
      })
    },
    messagesLength() {
      return this.messages.length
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
    '$route.params': {
      immediate: true,
      handler(params) {
        this.applyRouteParams(params)
      },
    },
  },
  mounted() {
    this.readProgressService = createTopicReadProgressService(this.$store)
    this.bindStreamService()
    this.refreshTopicCount()
    void this.loadSidebarConversations()
    document.addEventListener('visibilitychange', this.onVisibilityChange)
    window.addEventListener('beforeunload', this.onBeforeUnload)
  },
  beforeDestroy() {
    document.removeEventListener('visibilitychange', this.onVisibilityChange)
    window.removeEventListener('beforeunload', this.onBeforeUnload)
    if (this.readProgressService) {
      void this.readProgressService.flushCurrentTopicReadProgress('route-leave', this.topicId)
    }
    topicStreamService.unbind()
    topicStreamState.reset()
    if (this._sendScrollTimer) window.clearTimeout(this._sendScrollTimer)
    if (this._projectRefreshTimer) window.clearTimeout(this._projectRefreshTimer)
    if (this._queueProcessTimer) window.clearTimeout(this._queueProcessTimer)
  },
  methods: {
    applyRouteParams(params) {
      const projectId = params && params.projectId
      const topicId = params && params.topicId
      if (!projectId) return

      const previousTopicId = this.previousTopicId || this.topicId
      if (previousTopicId && topicId && previousTopicId !== topicId) {
        void flushPreviousTopicReadProgress({
          previousTopicId,
          store: this.$store,
          reason: 'switch-topic',
        })
      }

      void this.applyRouteParamsAsync(projectId, topicId)
    },
    async applyRouteParamsAsync(projectId, topicId) {
      const { syncProjectAgentToStore } = await import('@/services/chat/conversationAgentService')
      await bootstrapTopicPageContext({
        store: this.$store,
        projectId,
        topicId,
        workspaceKey: this.workspaceKey,
      })

      this.$store.dispatch('editor/setConversationId', projectId)
      if (topicId) {
        this.$store.dispatch('editor/setTopicId', topicId)
        this.$store.dispatch('conversation/updateConversationCurrentTopicId', {
          conversationId: projectId,
          topicId,
        })
        const agentCode = await syncProjectAgentToStore({
          store: this.$store,
          projectId,
          sidebarItems: this.conversations,
        })
        this.topicMode = agentCode
        this.previousTopicId = topicId
        this.loadTopicMessages(topicId)
      }
    },
    resetTopicSwitchState() {
      this.isSending = false
      this.showMessageLoading = false
      this.isStreamActive = false
      this.stopEventLoading = false
      this.isTopicMessagesReady = false
      topicStreamService.unbind()
      topicStreamState.reset()
    },
    async loadTopicMessages(topicId) {
      const loadToken = ++this.topicLoadSeq
      this.resetTopicSwitchState()
      this.isMessagesLoading = true
      this.messages = []

      try {
        const cached = getTopicMessagesCache(topicId)
        if (cached && cached.length) {
          if (loadToken !== this.topicLoadSeq) return
          this.messages = cached
          clearTopicMessagesCache(topicId)
          await this.onTopicMessagesReady(topicId)
          return
        }

        const res = await fetchConversationMessages(this.projectId, {
          limit: 100,
          order: 'asc',
        })
        if (loadToken !== this.topicLoadSeq) return
        const rawList = (res && (res.messages || res.items)) || []
        this.messages = rawList.map((item) => {
          if (item && item.role) return item
          if (item && item.seq) {
            const transformed = transformEnvelopeMessage(item.seq)
            const envelope = item.seq.message || {}
            const node = envelope.super_magic_message || (envelope.type && envelope[envelope.type])
            if (node) {
              return {
                ...transformed,
                role: node.role || transformed.role,
                content: node.content || transformed.content || '',
                reasoning_content: node.reasoning_content || transformed.reasoning_content,
                status: node.status || envelope.status || transformed.status,
              }
            }
            return transformed
          }
          return item
        })
        rawList.forEach((item) => {
          const envelope = item.seq && item.seq.message
          const node = envelope && (envelope.super_magic_message || envelope[envelope.type])
          if (node && envelope.app_message_id) {
            topicStreamState.applyMessageNode(topicId, envelope.app_message_id, node)
          } else if (item && item.app_message_id) {
            topicStreamState.applyMessageNode(topicId, item.app_message_id, item)
          }
        })
      } catch (err) {
        console.warn('[TopicPage] loadTopicMessages failed:', err)
        if (loadToken !== this.topicLoadSeq) return
        this.messages = []
      } finally {
        if (loadToken !== this.topicLoadSeq) return
        this.isMessagesLoading = false
        await this.onTopicMessagesReady(topicId)
      }
    },
    async onTopicMessagesReady(topicId) {
      this.bindStreamService()
      this.streamSnapshot = topicStreamState.snapshot()
      this.isTopicMessagesReady = true

      await syncTopicStatusPatch({ store: this.$store, topicId })
      if (this.readProgressService) {
        const payload = resolveReadProgressPayloadFromMessages(this.messages)
        this.readProgressService.markTopicReadProgress({
          topicId,
          lastReadAt: payload.lastReadAt,
          lastReadMessageId: payload.lastReadMessageId,
          reason: 'enter-topic',
          immediate: true,
        })
      }
    },
    onVisibilityChange() {
      if (document.visibilityState !== 'hidden' || !this.readProgressService) return
      void this.readProgressService.flushCurrentTopicReadProgress('page-hide', this.topicId)
    },
    onBeforeUnload() {
      if (!this.readProgressService) return
      void this.readProgressService.flushCurrentTopicReadProgress('before-unload', this.topicId)
    },
    onTopicMessagesChangeForReadProgress(messages) {
      if (!this.readProgressService || !this.topicId || !this.isTopicMessagesReady) return
      const payload = resolveReadProgressPayloadFromMessages(messages || this.messages)
      this.readProgressService.markTopicReadProgress({
        topicId: this.topicId,
        lastReadAt: payload.lastReadAt,
        lastReadMessageId: payload.lastReadMessageId,
        reason: 'message-change',
      })
    },
    bindStreamService() {
      if (!this.topicId) return
      topicStreamService.bind({
        topicId: this.topicId,
        messages: this.messages,
        onChange: this.onStreamChange,
      })
    },
    onStreamChange({ snapshot, showLoading, isStreaming }) {
      this.streamSnapshot = snapshot || {}
      this.showMessageLoading = !!showLoading
      this.isStreamActive = !!isStreaming
      this.messages = [...this.messages]
    },
    onSelectFile(file) {
      this.detailFile = file
    },
    onDetailAllClosed() {
      this.detailFile = null
      this.hasDetailTabs = false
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
          this.persistCurrentTopicSession()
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
    onProjectSwitch(project) {
      if (!project || !project.id || project.id === this.projectId) return
      this.$router.push('/project/' + encodeURIComponent(project.id)).catch(() => {})
    },
    onShareTopic() {
      // 分享话题 — J-1 阶段占位
      console.log('[TopicPage] onShareTopic — 后续实现')
    },
    onTopicRename(name) {
      // 重命名话题 — J-1 阶段占位
      console.log('[TopicPage] onTopicRename:', name)
    },
    onAiRenameTopic() {
      // AI 自动重命名 — J-1 阶段占位
      console.log('[TopicPage] onAiRenameTopic — 后续实现')
    },
    onDeleteTopic() {
      const topicCount = this.topicCount || (this.$store.state.topic.currentTopic ? 1 : 0)
      const name = this.topicTitle || '未命名话题'
      confirmDeleteTopic({
        topicId: this.topicId,
        topicName: name,
        topicCount,
        confirm: this.$confirm,
        message: this.$message,
      }).then(async (confirmed) => {
        if (!confirmed || !this.topicId) return
        await deleteTopicAndNavigate({
          topicId: this.topicId,
          projectId: this.projectId,
          workspace: this.workspaceKey,
          currentTopicId: this.topicId,
          store: this.$store,
          router: this.$router,
        })
        await this.refreshTopicCount()
      })
    },
    async refreshTopicCount() {
      // 已取消多话题：按项目单会话，本地计数即可
      const list = (this.$store.getters['topic/topicList'] || []).length
      this.topicCount = list || (this.$store.state.topic.currentTopic ? 1 : 0)
    },
    onComposerSend(payload) {
      this.isSending = true
      this.showMessageLoading = true
      topicSendFlow.markTopicRunning(this.$store, this.topicId)

      const msgId = 'msg_' + Date.now()
      const assistantId = msgId + '_assistant'

      if (!payload.fromQueue) {
        this.messages.push({
          id: msgId,
          app_message_id: msgId,
          role: 'user',
          send_time: Math.floor(Date.now() / 1000),
          content: payload.normalValue || '',
          extra: payload.mentions ? { super_agent: { mentions: payload.mentions } } : undefined,
          attachments: payload.attachments || [],
        })
      }

      this.messages.push({
        id: assistantId,
        app_message_id: assistantId,
        correlation_id: assistantId,
        role: 'assistant',
        status: 'running',
        topic_id: this.topicId,
        send_time: Math.floor(Date.now() / 1000),
        is_streaming: true,
      })

      topicStreamService.setMessages(this.messages)

      if (this._sendScrollTimer) window.clearTimeout(this._sendScrollTimer)
      this._sendScrollTimer = topicSendFlow.scheduleScrollAfterSend(() => {
        const list = this.$refs.messageList
        if (list && list.scrollToBottom) list.scrollToBottom('smooth')
      })

      topicStreamService.simulateStream(this.topicId, assistantId, [
        { reasoning_content: '让我分析一下你的需求…' },
        { content: '这是 **流式 AI 回复** 示例。' },
        { content: ' 支持 [链接](https://example.com) 与代码：\n\n```js\nconsole.log("stream")\n```' },
        {
          tool_calls: [{
            id: 'tc_write_1',
            index: 0,
            function: { name: 'write_file', arguments: '{"file_path":"demo.js","content":"export default 1"}' },
          }],
        },
      ], () => {
        topicStreamState.setToolResponse(this.topicId, 'tc_write_1', {
          id: 'tc_write_1',
          name: 'write_file',
          action: '写入 demo.js',
          status: 'finished',
          detail: { data: { file_path: 'demo.js', content: 'export default 1' } },
        })
        const idx = this.messages.findIndex((m) => m.app_message_id === assistantId)
        if (idx >= 0) {
          const updated = {
            ...this.messages[idx],
            status: 'finished',
            is_streaming: false,
            usage: { type: 'task_points', detail: { consume: 12 } },
            suggestions: ['能再详细说明一下吗？', '帮我生成一份大纲'],
          }
          this.messages.splice(idx, 1, updated)
        }

        this.messages.push({
          id: 'tool_web_' + Date.now(),
          app_message_id: 'tool_web_' + Date.now(),
          role: 'tool',
          topic_id: this.topicId,
          tool: {
            id: 'tc_search_1',
            name: 'web_search',
            action: '搜索相关资料',
            status: 'finished',
            remark: '',
            detail: {
              type: 'web_search',
              data: {
                groups: [{
                  keyword: 'JAI',
                  results: [{ title: '示例搜索结果', url: 'https://example.com' }],
                }],
              },
            },
          },
        })

        this.onSendTaskComplete(TOPIC_STATUS.WAITING)
      })
    },
    onSendTaskComplete(finalStatus = TOPIC_STATUS.WAITING) {
      this.isSending = false
      this.showMessageLoading = false
      this.isStreamActive = false
      topicSendFlow.markTopicFinished(this.$store, this.topicId, finalStatus)

      if (this._projectRefreshTimer) window.clearTimeout(this._projectRefreshTimer)
      this._projectRefreshTimer = topicSendFlow.scheduleDelayedProjectRefresh({
        store: this.$store,
        projectId: this.projectId,
        workspaceId: this.workspaceId,
      })

      if (this._queueProcessTimer) window.clearTimeout(this._queueProcessTimer)
      this._queueProcessTimer = topicSendFlow.scheduleProcessNextQueue(() => {
        const composer = this.$refs.composer
        if (composer && composer.processNextInQueue) {
          composer.processNextInQueue()
        }
      })

      this.streamSnapshot = topicStreamState.snapshot()
      this.messages = [...this.messages]
    },
    onComposerInterrupt() {
      this.stopEventLoading = true
      console.log('[TopicPage] onComposerInterrupt — 后续接入 interrupt API')
      return new Promise((resolve) => {
        setTimeout(() => {
          this.stopEventLoading = false
          this.showMessageLoading = false
          this.isStreamActive = false
          resolve()
        }, 200)
      })
    },
    async onInterruptForUndo() {
      if (this.isTaskRunning || this.isStreamActive || this.showMessageLoading) {
        await this.onComposerInterrupt()
      }
    },
    onMessagesChange(messages) {
      this.messages = Array.isArray(messages) ? messages : []
      topicStreamService.setMessages(this.messages)
      this.streamSnapshot = topicStreamState.snapshot()
      this.onTopicMessagesChangeForReadProgress(this.messages)
    },
    onReeditMessage(payload) {
      const content = payload && payload.content
      if (!content) return
      const composer = this.$refs.composer
      if (composer && composer.setEditorContent) {
        composer.setEditorContent(content)
      }
    },
    onModeChange(mode) {
      this.topicMode = mode
    },
    onComposerMentionClick() {
      console.log('[TopicPage] onComposerMentionClick — 后续接入提及面板')
    },
    getMessageFileOpenOptions() {
      return {
        openFile: this.openDetailFileFromMessage,
        attachmentList: this.projectAttachments,
      }
    },
    openDetailFileFromMessage(file) {
      if (!file) return
      this.detailFile = { ...file }
    },
    onMessageFileMentionClick(mention) {
      openMessageFileService.openFromMention(mention, this.getMessageFileOpenOptions())
    },
    onMessageAttachmentClick() {
      // 对话附件不预览；请到左侧工作区查看
    },
    onExampleClick(content) {
      const text = typeof content === 'string' ? content : JSON.stringify(content)
      if (this.$refs.composer && this.$refs.composer.setEditorContent) {
        this.$refs.composer.setEditorContent(text)
      }
    },
    async onCopyTopic(message) {
      await this.copyTopicFromMessage(message)
    },
    async onBranchFrom(message) {
      await this.copyTopicFromMessage(message)
    },
    async copyTopicFromMessage(message) {
      const key = getMessageCopyId(message)
      if (!key || this.copyLoadingMessageId) return
      this.copyLoadingMessageId = key
      try {
        await copyTopicFromAssistantMessage({
          sourceTopicId: this.topicId,
          sourceTopicName: this.topicTitle,
          message,
          messages: this.messages,
          projectId: this.projectId,
          workspaceKey: this.workspaceKey,
          router: this.$router,
          store: this.$store,
        })
        if (this.$message) this.$message.success('话题复制成功')
      } catch (error) {
        if (this.$message) this.$message.error('话题复制失败，请稍后重试')
      } finally {
        this.copyLoadingMessageId = ''
      }
    },
    onSuggestClick(text) {
      const content = typeof text === 'string' ? text : String(text || '')
      if (!content.trim()) return
      if (this.$refs.composer && this.$refs.composer.setEditorContent) {
        this.$refs.composer.setEditorContent(content)
      }
      this.onComposerSend({ normalValue: content, fromSuggestion: true })
    },
    onCitationClick(citation) {
      openMessageFileService.openFromCitation(citation, this.getMessageFileOpenOptions())
    },
  },
}
</script>

<style scoped>
.topic-page {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  height: 100%;
}
.topic-sidebar-shell {
  display: flex;
  flex-direction: column;
  gap: 8px;
  height: 100%;
  min-height: 0;
  padding: 8px;
}
.topic-chat-placeholder__hint {
  margin: 0;
  font-size: 13px;
}

.topic-message-panel {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
  overflow: hidden;
}
</style>
