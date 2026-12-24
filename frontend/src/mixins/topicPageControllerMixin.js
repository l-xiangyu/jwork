/**
 * 话题对话页控制器 — 供 TopicPageAssembled 复用
 * 逻辑从 TopicPage.vue 抽出，不修改原页面文件
 */
import topicStreamService from '@/services/chat/TopicStreamService'
import { copyTopicFromAssistantMessage } from '@/services/chat/TopicCopyService'
import { getMessageCopyId } from '@/utils/topicCopyMessage'
import {
  getTopicMessagesCache,
  clearTopicMessagesCache,
} from '@/utils/topicMessageCache'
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
import { TOPIC_LOADING_RETRY_TEXT } from '@/constants/topicLoadingTimeout'
import {
  createTopicReadProgressService,
  resolveReadProgressPayloadFromMessages,
} from '@/services/chat/topicReadProgressService'
import { syncTopicStatusPatch } from '@/services/chat/topicStatusSyncService'
import {
  flushPreviousTopicReadProgress,
} from '@/services/chat/TopicSwitchService'
import {
  isTopicSendInFlight,
  mergeTopicMessagesAfterFetch,
} from '@/utils/topicMessageLoadMerge'
import { isUserMessage } from '@/utils/userMessage'
import {
  bootstrapTopicPageContext,
  refreshTopicFileTree,
  scheduleWorkspaceTreeRefreshAfterAttach,
} from '@/services/topic/TopicPageBootstrapService'
import { sendTopicPageMessage } from '@/services/topic/TopicPageSendService'
import { transformEnvelopeMessage } from '@/utils/topicStreamState'
import {
  loadSidebarConversations,
  navigateToConversationFromHistory,
  patchSidebarConversationTitle,
} from '@/services/chat/sidebarChatHistoryService'
import { deleteProject } from '@/api/project'
import ConversationService from '@/services/chat/conversation/ConversationService'
import { syncProjectAgentToStore } from '@/services/chat/conversationAgentService'
import { normalizeAgentCode } from '@/constants/agentCodes'
import {
  consumePendingTopicSend,
  hasPendingTopicSend,
} from '@/services/chat/home/pendingTopicSendService'
import { fetchConversationMessages } from '@/api/topicMessages'
import {
  chronologicalFromDescPage,
  prependTopicHistoryMessages,
  restoreScrollAfterPrepend,
} from '@/utils/topicMessageHistory'
import {
  buildTopicSessionKey,
  getTopicPageSession,
  patchTopicPageSession,
  saveTopicPageSession,
} from '@/utils/topicPageSessionStore'
import {
  applyTopicPageSnapshot,
  buildProjectConversationRoute,
  captureTopicPageSnapshot,
  shouldApplyLiveTopicUpdate,
} from '@/services/topic/topicConversationSwitch'
import { normalizeTopicMessagesAfterFetch } from '@/utils/topicMessageNormalize'
import { mapGetters, mapState } from 'vuex'
import { resolveSendAttachments } from '@/utils/messageAttachments'
import { interruptChat, submitAnswer } from '@/api/agent'
import { coerceAskUserPrompt } from '@/utils/askUserAnswer'
import { applyInterruptToMessages } from '@/utils/topicInterrupt'
import { abortTopicChat } from '@/services/topic/topicChatAbortRegistry'
import { getSelectedModelName } from '@/services/chat/modelSelectionService'
import {
  isPlausibleWorkspaceFilePath,
  scanMessagesForGeneratedFiles,
} from '@/utils/scanGeneratedFiles'

const TOPIC_MESSAGE_PAGE_SIZE = 100

export default {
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
      isMessagesLoading: false,
      isSending: false,
      stopEventLoading: false,
      taskSteps: [],
      copyLoadingMessageId: '',
      showMessageLoading: false,
      isStreamActive: false,
      streamSnapshot: {},
      projectAttachments: [],
      previousTopicId: '',
      previousProjectId: '',
      isTopicMessagesReady: false,
      topicCount: 0,
      topicLoadSeq: 0,
      lastLoadedTopicId: '',
      pendingFlushKey: '',
      loadWatchdogTimer: null,
      readProgressService: null,
      historyPageToken: '',
      _interruptLock: false,
      hasMoreHistory: false,
      isLoadingMoreHistory: false,
      aiRenameLoading: false,
      topicRenameLoading: false,
      extraFiles: [],
      /** ask_user 选项式提问：{ askId, question, options, multi, askIndex, askTotal } | null */
      askUserPrompt: null,
      /** MCP elicitation：{ elicitId, mode, message, url?, requestedSchema? } | null */
      mcpElicitPrompt: null,
      mcpSamplingPrompt: null,
      /** 本轮待注入的 MCP Resource/Prompt 上下文 */
      pendingMcpContext: null,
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
    /** D20：无独立话题；兼容旧代码用 projectId 充当 session key */
    topicId() {
      // D20：无独立话题；会话 key 仅用 projectId
      return this.projectId || ''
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
      return normalizeAgentCode(conv && conv.extra && conv.extra.agentCode)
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
    /** 组装页：有文件预览时显示中间栏 */
    showDetailPanel() {
      return this.hasDetailTabs || !!this.detailFile
    },
    currentSessionKey() {
      return buildTopicSessionKey(this.projectId, this.topicId)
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
    this.refreshTopicCount()
    void this.bootstrapPageContext()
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
    this.persistCurrentTopicSession()
    topicStreamService.unbind()
    if (this._sendScrollTimer) window.clearTimeout(this._sendScrollTimer)
    if (this._projectRefreshTimer) window.clearTimeout(this._projectRefreshTimer)
    if (this._queueProcessTimer) window.clearTimeout(this._queueProcessTimer)
    if (typeof this._attachTreeRefreshCancel === 'function') {
      this._attachTreeRefreshCancel()
      this._attachTreeRefreshCancel = null
    }
    this._clearLoadWatchdog()
  },
  methods: {
    async bootstrapPageContext() {
      if (!this.projectId) return
      await bootstrapTopicPageContext({
        store: this.$store,
        projectId: this.projectId,
        topicId: this.topicId,
        workspaceKey: this.workspaceKey,
      })
      await this.refreshTopicCount()
      await refreshTopicFileTree(this)
      this.syncProjectAttachmentsFromTree()
    },
    applyRouteParams(params) {
      const projectId = params && params.projectId
      // 项目维聊天路由无 topic 段时，用 projectId 充当会话 key（与 computed topicId 一致）
      const topicId = (params && params.topicId) || projectId || ''
      if (!projectId) return

      const prevProjectId = this.previousProjectId || this.projectId
      const prevTopicId = this.previousTopicId || this.topicId
      const isConversationChange =
        (prevProjectId && prevTopicId) &&
        (prevProjectId !== projectId || prevTopicId !== topicId)

      if (isConversationChange) {
        this.persistCurrentTopicSession(prevProjectId, prevTopicId)
        if (prevTopicId && prevTopicId !== topicId) {
          void flushPreviousTopicReadProgress({
            previousTopicId: prevTopicId,
            store: this.$store,
            reason: 'switch-topic',
          })
        }
      }

      void this.applyRouteParamsAsync(projectId, topicId)
    },
    async applyRouteParamsAsync(projectId, topicId) {
      await this.bootstrapPageContext()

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
        this.topicMode = normalizeAgentCode(agentCode)
        this.previousTopicId = topicId
        this.previousProjectId = projectId
        this.pendingFlushKey = ''
        topicStreamState.setActiveTopic(topicId)
        this.scheduleFlushPendingHomeMessage(projectId, topicId)
        this.loadTopicMessages(topicId, projectId)
      } else {
        this.isMessagesLoading = false
      }
    },
    persistCurrentTopicSession(projectId, topicId) {
      const resolvedProjectId = projectId || this.projectId
      const resolvedTopicId = topicId || this.topicId
      if (!resolvedProjectId || !resolvedTopicId) return
      saveTopicPageSession(
        resolvedProjectId,
        resolvedTopicId,
        captureTopicPageSnapshot(this),
      )
    },
    restoreTopicSessionFromStore(projectId, topicId) {
      const session = getTopicPageSession(projectId, topicId)
      if (!session) return false
      applyTopicPageSnapshot(this, session)
      topicStreamService.setMessages(this.messages)
      return true
    },
    resetTopicSwitchState() {
      this.stopEventLoading = false
      this.isTopicMessagesReady = false
      topicStreamService.unbind()
    },
    resetTopicViewState() {
      this.isSending = false
      this.showMessageLoading = false
      this.isStreamActive = false
      this.resetHistoryPaginationState()
    },
    resetHistoryPaginationState() {
      this.historyPageToken = ''
      this.hasMoreHistory = false
      this.isLoadingMoreHistory = false
    },
    applyHistoryQueryMeta(res) {
      const token = (res && res.page_token) || ''
      this.historyPageToken = token
      this.hasMoreHistory = !!token
    },
    mapFetchedTopicMessages(topicId, rawList) {
      const list = Array.isArray(rawList) ? rawList : []
      return list.map((item) => {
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
              tool: node.tool || transformed.tool,
              type: node.type || transformed.type,
              status: node.status || envelope.status || transformed.status,
              extra: node.extra || transformed.extra,
              attachments: node.attachments || transformed.attachments,
              rich_text: node.rich_text || transformed.rich_text,
              model_id: node.model_id || transformed.model_id,
              model_name: node.model_name || transformed.model_name,
            }
          }
          return transformed
        }
        const node = item.super_magic_message || (item.type && item[item.type])
        if (node && item.app_message_id) {
          topicStreamState.applyMessageNode(topicId, item.app_message_id, node)
          return {
            ...item,
            role: node.role || item.role || 'assistant',
            content: node.content || node.text || '',
            status: node.status || item.status,
          }
        }
        return item
      })
    },
    applyLoadedTopicMessages(topicId, remoteMessages) {
      const normalizedRemote = normalizeTopicMessagesAfterFetch(remoteMessages)
      const inFlight = isTopicSendInFlight({
        isSending: this.isSending,
        isStreamActive: this.isStreamActive,
        showMessageLoading: this.showMessageLoading,
      })
      const merged = mergeTopicMessagesAfterFetch(this.messages, normalizedRemote, inFlight)
      this.messages = Array.isArray(merged) ? merged.slice() : []
      const list = this.messages
      if (!inFlight) {
        const assistantDone = list.some(
          (m) => m && m.role === 'assistant' && (m.status === 'finished' || m.status === 'error'),
        )
        if (assistantDone) {
          this.showMessageLoading = false
          this.isStreamActive = false
          this.isSending = false
          topicSendFlow.markTopicFinished(this.$store, topicId)
        }
      }
      if (topicId && list.length) {
        list.forEach((msg) => {
          const id = msg.app_message_id || msg.id
          if (!id) return
          topicStreamState.applyMessageNode(topicId, id, {
            role: msg.role,
            content: msg.content,
            reasoning_content: msg.reasoning_content,
            status: msg.status,
            tool: msg.tool,
            correlation_id: msg.correlation_id,
          })
        })
      }
      topicStreamService.setMessages(this.messages)
      this.scanTopicMessagesForFiles(this.messages)
      if (this.topicId === topicId) {
        this.bindStreamService()
      }
    },
    async loadTopicMessages(topicId, projectId) {
      const resolvedProjectId = projectId || this.projectId
      const loadToken = ++this.topicLoadSeq
      const sameTopic = topicId === this.lastLoadedTopicId
      const preserveLocal = sameTopic && isTopicSendInFlight({
        isSending: this.isSending,
        isStreamActive: this.isStreamActive,
        showMessageLoading: this.showMessageLoading,
      })

      if (!preserveLocal) {
        this.resetTopicSwitchState()
        topicStreamState.setActiveTopic(topicId)
        const restored = this.restoreTopicSessionFromStore(resolvedProjectId, topicId)
        if (!restored) {
          this.resetTopicViewState()
          this.messages = []
        }
        topicStreamService.setMessages(this.messages)
        if (this.topicId === topicId && this.projectId === resolvedProjectId) {
          this.bindStreamService()
        }
      }
      this.lastLoadedTopicId = topicId

      this.isMessagesLoading = true
      this._scheduleLoadWatchdog(loadToken)

      try {
        const cached = getTopicMessagesCache(topicId)
        if (cached && cached.length) {
          if (loadToken !== this.topicLoadSeq) {
            return
          }
          this.applyLoadedTopicMessages(topicId, cached)
          clearTopicMessagesCache(topicId)
          if (loadToken !== this.topicLoadSeq) {
            return
          }
          await this.onTopicMessagesReady(topicId, resolvedProjectId)
          return
        }

        const res = await fetchConversationMessages(resolvedProjectId, {
          limit: TOPIC_MESSAGE_PAGE_SIZE,
          order: 'desc',
        })
        if (loadToken !== this.topicLoadSeq) {
          return
        }
        const rawList = (res && (res.messages || res.items)) || []
        const mapped = this.mapFetchedTopicMessages(topicId, rawList)
        const list = chronologicalFromDescPage(normalizeTopicMessagesAfterFetch(mapped))
        this.applyHistoryQueryMeta(res)
        this.applyLoadedTopicMessages(topicId, list)
        this.persistCurrentTopicSession(resolvedProjectId, topicId)
        if (list.some(isUserMessage) && hasPendingTopicSend(resolvedProjectId, topicId)) {
          consumePendingTopicSend(resolvedProjectId, topicId)
        }
      } catch (err) {
        console.warn('[TopicPage] loadTopicMessages failed:', err)
        if (loadToken !== this.topicLoadSeq) return
        if (!isTopicSendInFlight({
          isSending: this.isSending,
          isStreamActive: this.isStreamActive,
          showMessageLoading: this.showMessageLoading,
        })) {
          this.messages = []
        }
      } finally {
        if (loadToken === this.topicLoadSeq) {
          this.isMessagesLoading = false
          this._clearLoadWatchdog()
        }
      }

      if (loadToken !== this.topicLoadSeq) {
        return
      }
      await this.onTopicMessagesReady(topicId, resolvedProjectId)
    },
    async loadMoreTopicMessages() {
      if (
        !this.topicId
        || !this.projectId
        || !this.hasMoreHistory
        || !this.historyPageToken
        || this.isLoadingMoreHistory
        || this.isMessagesLoading
      ) {
        return
      }

      this.isLoadingMoreHistory = true
      const listRef = this.$refs.messageList
      const scrollEl = listRef && listRef.getScrollContainer ? listRef.getScrollContainer() : null
      const scrollBefore = scrollEl
        ? { scrollHeight: scrollEl.scrollHeight, scrollTop: scrollEl.scrollTop }
        : null

      try {
        const res = await fetchConversationMessages(this.projectId, {
          limit: TOPIC_MESSAGE_PAGE_SIZE,
          order: 'desc',
          page_token: this.historyPageToken,
        })
        if (this.topicId !== this.lastLoadedTopicId) return

        const rawList = (res && (res.messages || res.items)) || []
        const older = chronologicalFromDescPage(
          this.mapFetchedTopicMessages(this.topicId, rawList),
        )
        this.applyHistoryQueryMeta(res)
        this.messages = prependTopicHistoryMessages(this.messages, older)
        topicStreamService.setMessages(this.messages)
        if (this.topicId) {
          this.bindStreamService()
        }

        this.$nextTick(() => {
          restoreScrollAfterPrepend(scrollEl, scrollBefore)
          if (listRef && listRef.checkMessagesFillViewport) {
            listRef.checkMessagesFillViewport()
          }
        })
      } catch (err) {
        console.warn('[TopicPage] loadMoreTopicMessages failed:', err)
      } finally {
        this.isLoadingMoreHistory = false
      }
    },
    scheduleFlushPendingHomeMessage(projectId, topicId) {
      if (!projectId || !topicId) return
      const run = () => {
        if (!hasPendingTopicSend(projectId, topicId)) return
        void this.flushPendingHomeMessage(projectId, topicId)
      }
      this.$nextTick(run)
      window.setTimeout(run, 50)
      window.setTimeout(run, 300)
    },
    async flushPendingHomeMessage(projectId, topicId) {
      const flushKey = projectId + ':' + topicId
      if (this.pendingFlushKey === flushKey) return
      if (!hasPendingTopicSend(projectId, topicId)) return
      if ((this.messages || []).some(isUserMessage)) return

      this.pendingFlushKey = flushKey
      this.bindStreamService()
      this.isTopicMessagesReady = true
      await this.maybeSendPendingHomeMessage(projectId, topicId)
    },
    /** 加载超时兜底，防止 isMessagesLoading 卡死 */
    _scheduleLoadWatchdog(loadToken) {
      if (this.loadWatchdogTimer) window.clearTimeout(this.loadWatchdogTimer)
      this.loadWatchdogTimer = window.setTimeout(() => {
        if (loadToken !== this.topicLoadSeq) return
        if (this.isMessagesLoading) {
          this.isMessagesLoading = false
        }
        if (!this.isTopicMessagesReady) {
          void this.onTopicMessagesReady(this.topicId, this.projectId)
        }
      }, 8000)
    },
    _clearLoadWatchdog() {
      if (this.loadWatchdogTimer) {
        window.clearTimeout(this.loadWatchdogTimer)
        this.loadWatchdogTimer = null
      }
    },
    async onTopicMessagesReady(topicId, projectId) {
      const resolvedProjectId = projectId || this.projectId
      const hasMessages = (this.messages || []).length > 0
      if (this.isTopicMessagesReady && !hasPendingTopicSend(resolvedProjectId, topicId) && hasMessages) {
        return
      }

      this.bindStreamService()
      this.streamSnapshot = topicStreamState.snapshot()
      this.isTopicMessagesReady = true

      // 首页首条消息优先发送，不被话题状态同步阻塞
      await this.maybeSendPendingHomeMessage(resolvedProjectId, topicId)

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
      await refreshTopicFileTree(this)
      this.syncProjectAttachmentsFromTree()
      this.persistCurrentTopicSession(resolvedProjectId, topicId)
    },
    async maybeSendPendingHomeMessage(projectId, topicId) {
      const resolvedProjectId = projectId || this.projectId
      const resolvedTopicId = topicId || this.topicId
      if (!resolvedProjectId || !resolvedTopicId || this.isSending) return
      const pending = consumePendingTopicSend(resolvedProjectId, resolvedTopicId)
      if (!pending || !pending.text) return
      if ((this.messages || []).some(isUserMessage)) return

      if (pending.skill) {
        this.topicMode = normalizeAgentCode(pending.skill)
      }

      await this.onComposerSend({
        normalValue: pending.text,
        mentions: pending.mentions,
        attachments: pending.attachments,
        internetSearch: !!pending.internetSearch,
      })
    },
    onVisibilityChange() {
      if (document.visibilityState === 'hidden') {
        if (this.readProgressService) {
          void this.readProgressService.flushCurrentTopicReadProgress('page-hide', this.topicId)
        }
      }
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
      this.hasDetailTabs = true
    },
    registerTopicGeneratedFile(path, name) {
      if (!isPlausibleWorkspaceFilePath(path)) return
      const exists = this.extraFiles.some((f) => f.path === path)
      if (exists) return
      const file = {
        name: name || path.split('/').pop(),
        path,
        dir: false,
        source: 'generated',
      }
      this.extraFiles = this.extraFiles.concat([file])
      if (path.startsWith('slides/') && path.endsWith('index.html')) {
        this.onSelectFile(file)
      }
    },
    scanTopicMessagesForFiles(messages) {
      scanMessagesForGeneratedFiles(messages, (path, name) => {
        this.registerTopicGeneratedFile(path, name)
      })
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
      if (this.projectId && this.$store) {
        await syncProjectAgentToStore({
          store: this.$store,
          projectId: this.projectId,
          sidebarItems: this.conversations,
        })
        if (this.topicId) {
          this.topicMode = this.agentName
        }
      }
    },
    /** 改名成功后同步左侧「对话」历史浮层标题 */
    syncSidebarConversationTitle(projectId, title) {
      this.conversations = patchSidebarConversationTitle(
        this.conversations,
        projectId,
        title,
      )
    },
    navigateToProjectFromHistory(convId) {
      this.chatHistoryOpen = false
      this.persistCurrentTopicSession()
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
      this.persistCurrentTopicSession()
      const route = buildProjectConversationRoute({
        projectId: project.id,
        conversations: this.conversations,
        store: this.$store,
      })
      this.$router.push(route).catch(() => {})
    },
    onShareTopic() {
      console.log('[TopicPageAssembled] onShareTopic — 后续实现')
    },
    async onTopicRename(nameOrPayload) {
      const name = typeof nameOrPayload === 'string'
        ? nameOrPayload
        : (nameOrPayload && nameOrPayload.name)
      if (!this.projectId || !name || this.topicRenameLoading) return
      this.topicRenameLoading = true
      try {
        const { renameProject } = await import('@/services/project/ProjectRenameService')
        const result = await renameProject(this, {
          store: this.$store,
          projectId: this.projectId,
          projectName: name,
          topicId: this.topicId,
        })
        if (result && result.name) {
          this.syncSidebarConversationTitle(this.projectId, result.name)
        }
      } catch (e) {
        console.warn('[TopicPageAssembled] rename failed:', e)
      } finally {
        this.topicRenameLoading = false
      }
    },
    async onProjectRename(payload) {
      await this.onTopicRename(payload)
      const card = this.$refs.projectInfoCard
      if (card) card.isRenaming = false
    },
    async onAiRenameTopic() {
      if (!this.projectId || this.aiRenameLoading) return
      this.aiRenameLoading = true
      if (this.$message) {
        this.$message({ type: 'info', message: 'AI 正在生成对话名称...' })
      }
      try {
        const { aiRenameProjectConversation } = await import('@/services/project/ProjectAiRenameService')
        const result = await aiRenameProjectConversation(this, {
          store: this.$store,
          projectId: this.projectId,
          topicId: this.topicId,
          messages: this.messages,
        })
        if (result && result.name) {
          this.syncSidebarConversationTitle(this.projectId, result.name)
        }
      } catch (e) {
        console.warn('[TopicPageAssembled] ai rename failed:', e)
      } finally {
        this.aiRenameLoading = false
      }
    },
    onDeleteTopic() {
      // D20：无多话题删除；请用删除项目
      if (this.$message) this.$message.warning('请通过删除项目移除对话')
    },
    async refreshTopicCount() {
      // 已取消多话题：按项目单会话，本地计数即可
      const list = (this.$store.getters['topic/topicList'] || []).length
      this.topicCount = list || (this.$store.state.topic.currentTopic ? 1 : 0)
    },
    async onComposerSend(payload) {
      const text = (payload && payload.normalValue) || ''
      if (!text.trim()) return

      if (!this.projectId) {
        if (this.$message) this.$message.error('缺少项目 ID，请先创建对话')
        return
      }

      if (this.isSending && !(payload && payload.fromTimeoutRetry)) return
      if (!payload || (!payload.fromQueue && !payload.fromTimeoutRetry)) {
        // 仅在有历史消息且任务运行中时拦截；首条消息必须能发
        if (this.isTaskRunning && this.messages.length > 0) return
      }

      const sendProjectId = this.projectId
      const sendTopicId = this.topicId
      const sendSessionKey = buildTopicSessionKey(sendProjectId, sendTopicId)

      this.isSending = true
      this.showMessageLoading = true
      topicSendFlow.markTopicRunning(this.$store, sendTopicId)
      topicStreamService.setMessages(this.messages)
      patchTopicPageSession(sendProjectId, sendTopicId, captureTopicPageSnapshot(this))

      const onMessagesUpdate = (nextMessages, streamState) => {
        this.scanTopicMessagesForFiles(nextMessages)
        const streamPatch = {
          messages: nextMessages,
          isSending: true,
          isStreamActive: streamState ? !!streamState.isStreaming : true,
          showMessageLoading: streamState ? !!streamState.showLoading : true,
        }
        patchTopicPageSession(sendProjectId, sendTopicId, streamPatch)
        if (!shouldApplyLiveTopicUpdate(sendSessionKey, this.currentSessionKey)) {
          return
        }
        this.messages = nextMessages
        topicStreamService.setMessages(this.messages)
        if (streamState) {
          this.isStreamActive = !!streamState.isStreaming
          this.showMessageLoading = !!streamState.showLoading
        }
        this.streamSnapshot = topicStreamState.snapshot()
      }

      if (this._sendScrollTimer) window.clearTimeout(this._sendScrollTimer)
      this._sendScrollTimer = topicSendFlow.scheduleScrollAfterSend(() => {
        if (!shouldApplyLiveTopicUpdate(sendSessionKey, this.currentSessionKey)) return
        const list = this.$refs.messageList
        if (list && list.scrollToBottom) list.scrollToBottom('smooth')
      })

      const sendAttachments = resolveSendAttachments(payload)
      // 附件在请求一开始就入库；不必等整轮结束再刷左侧树
      if (sendAttachments.length > 0) {
        if (typeof this._attachTreeRefreshCancel === 'function') {
          this._attachTreeRefreshCancel()
        }
        this._attachTreeRefreshCancel = scheduleWorkspaceTreeRefreshAfterAttach(this)
      }

      const result = await sendTopicPageMessage({
        text,
        skill: this.topicMode || this.agentName || '',
        topicId: sendTopicId,
        projectId: sendProjectId,
        model: getSelectedModelName(),
        messages: payload && payload.fromQueue ? this.messages : this.messages,
        mentions: payload && payload.mentions,
        attachments: sendAttachments,
        jsonValue: payload && payload.jsonValue,
        mcpContext: this.pendingMcpContext || (payload && payload.mcpContext) || null,
        internetSearch: payload && typeof payload.internetSearch === 'boolean'
          ? payload.internetSearch
          : undefined,
        skipUserInsert: !!(payload && payload.fromQueue),
        onMessagesUpdate,
        onError: (err) => {
          if (this.$message && shouldApplyLiveTopicUpdate(sendSessionKey, this.currentSessionKey)) {
            this.$message.error((err && err.message) || '发送失败')
          }
        },
        onUserInputRequired: ({ askId, question, options, multi, askIndex, askTotal }) => {
          if (!askId) return
          if (!shouldApplyLiveTopicUpdate(sendSessionKey, this.currentSessionKey)) return
          const coerced = coerceAskUserPrompt({ question, options, multi })
          this.askUserPrompt = {
            askId,
            question: coerced.question,
            options: coerced.options,
            multi: coerced.multi,
            askIndex: askIndex > 0 ? askIndex : 1,
            askTotal: askTotal > 0 ? askTotal : 1,
          }
        },
        onMcpElicitationRequired: (data) => {
          if (!data || !data.elicitId) return
          if (!shouldApplyLiveTopicUpdate(sendSessionKey, this.currentSessionKey)) return
          this.mcpElicitPrompt = data
        },
        onMcpSamplingRequired: (data) => {
          if (!data || !data.samplingId) return
          if (!shouldApplyLiveTopicUpdate(sendSessionKey, this.currentSessionKey)) return
          this.mcpSamplingPrompt = data
        },
        onTurnEnd: () => {
          // D21：本轮结束刷新文件树（done/error/aborted）
          this.askUserPrompt = null
          this.mcpElicitPrompt = null
          this.mcpSamplingPrompt = null
          this.pendingMcpContext = null
          if (!shouldApplyLiveTopicUpdate(sendSessionKey, this.currentSessionKey)) return
          refreshTopicFileTree(this)
            .then(() => this.syncProjectAttachmentsFromTree && this.syncProjectAttachmentsFromTree())
            .catch(() => {})
        },
      })

      const finalMessages = result.messages || []
      if (this._interruptLock && result.interrupted) {
        patchTopicPageSession(sendProjectId, sendTopicId, {
          isSending: false,
          isStreamActive: false,
          showMessageLoading: false,
        })
        return
      }
      patchTopicPageSession(sendProjectId, sendTopicId, {
        messages: finalMessages,
        isSending: false,
        isStreamActive: false,
        showMessageLoading: false,
      })

      const finalStatus = result.interrupted
        ? TOPIC_STATUS.WAITING
        : (result.failed ? TOPIC_STATUS.ERROR : TOPIC_STATUS.WAITING)
      if (shouldApplyLiveTopicUpdate(sendSessionKey, this.currentSessionKey)) {
        this.messages = finalMessages
        topicStreamService.setMessages(this.messages)
        this.streamSnapshot = topicStreamState.snapshot()
        this.onSendTaskComplete(finalStatus, { skipQueue: !!result.interrupted })
        // 文件树已在 onTurnEnd 刷新；成功路径再兜底一次（兼容无 SSE 终态回调的情况）
        if (!result.failed && !result.interrupted) {
          await refreshTopicFileTree(this)
          this.syncProjectAttachmentsFromTree()
          // 首轮问答结束后仅自动 AI 起名一次；多轮不再改名（手动「AI 自动重命名」另走）
          try {
            const { maybeAutoAiNameAfterFirstTurn } = await import('@/services/project/ProjectAiRenameService')
            const renamed = await maybeAutoAiNameAfterFirstTurn(this, {
              store: this.$store,
              projectId: sendProjectId,
              topicId: sendTopicId,
              messages: finalMessages,
            })
            if (renamed && renamed.name) {
              this.syncSidebarConversationTitle(sendProjectId, renamed.name)
            }
          } catch (e) {
            console.warn('[TopicPage] auto ai name after first turn failed:', e)
          }
        } else if (result.interrupted || result.failed) {
          await refreshTopicFileTree(this)
          this.syncProjectAttachmentsFromTree()
        }
      } else {
        topicSendFlow.markTopicFinished(this.$store, sendTopicId, finalStatus)
      }
    },
    onSendTaskComplete(finalStatus = TOPIC_STATUS.WAITING, options = {}) {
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

      if (!options.skipQueue) {
        if (this._queueProcessTimer) window.clearTimeout(this._queueProcessTimer)
        this._queueProcessTimer = topicSendFlow.scheduleProcessNextQueue(() => {
          const composer = this.$refs.composer
          if (composer && composer.processNextInQueue) {
            composer.processNextInQueue()
          }
        })
      }

      this.streamSnapshot = topicStreamState.snapshot()
      this.messages = [...this.messages]
    },
    onAskUserSubmit({ askId, answer }) {
      if (!askId) return
      const id = askId
      this.askUserPrompt = null
      submitAnswer(id, answer != null ? answer : '')
        .catch((err) => {
          if (this.$message) this.$message.error((err && err.message) || '提交回答失败')
        })
    },
    onAskUserCancel() {
      const prompt = this.askUserPrompt
      this.askUserPrompt = null
      if (!prompt || !prompt.askId) return
      submitAnswer(prompt.askId, '用户取消了回答').catch(() => {})
    },
    onMcpContextConfirm(ctx) {
      this.pendingMcpContext = ctx
      const n = ((ctx && ctx.resources) || []).length + ((ctx && ctx.prompts) || []).length
      if (this.$message) {
        this.$message.success(n ? `已加入 ${n} 项 MCP 上下文，将随下一条消息发送` : '未选择项')
      }
    },
    onMcpElicitDone() {
      this.mcpElicitPrompt = null
    },
    onMcpSamplingDone() {
      this.mcpSamplingPrompt = null
    },
    async onComposerInterrupt() {
      this.askUserPrompt = null
      this.mcpElicitPrompt = null
      this.mcpSamplingPrompt = null
      if (this._interruptLock || this.stopEventLoading) {
        return
      }
      if (!this.isTaskRunning && !this.isStreamActive && !this.showMessageLoading && !this.isSending) {
        return
      }

      this._interruptLock = true
      this.stopEventLoading = true

      if (this._queueProcessTimer) {
        window.clearTimeout(this._queueProcessTimer)
        this._queueProcessTimer = null
      }

      try {
        if (this.projectId) {
          await interruptChat(this.projectId).catch((err) => {
            const raw = (err && err.message) || ''
            let friendly = '中断请求失败'
            try {
              const parsed = JSON.parse(raw)
              if (parsed && parsed.error) friendly = String(parsed.error)
              else if (parsed && parsed.msg) friendly = String(parsed.msg)
            } catch (e) {
              if (raw) friendly = raw
            }
            if (this.$message) {
              this.$message.warning(friendly)
            }
          })
        }

        const sessionKey = buildTopicSessionKey(this.projectId, this.topicId)
        abortTopicChat(sessionKey)

        const nextMessages = applyInterruptToMessages(this.messages)
        this.messages = nextMessages
        topicStreamService.setMessages(this.messages)
        patchTopicPageSession(this.projectId, this.topicId, {
          messages: nextMessages,
          isSending: false,
          isStreamActive: false,
          showMessageLoading: false,
        })
        this.onSendTaskComplete(TOPIC_STATUS.WAITING, { skipQueue: true })
      } finally {
        this.stopEventLoading = false
        this._interruptLock = false
      }
    },
    async onLoadingTimeoutRestart() {
      await this.onComposerInterrupt()
    },
    async onLoadingTimeoutRetry() {
      await this.onComposerSend({
        normalValue: TOPIC_LOADING_RETRY_TEXT,
        fromTimeoutRetry: true,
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
      this.topicMode = normalizeAgentCode(mode)
    },
    onComposerMentionClick() {
      const composer = this.$refs.composer
      const editor = composer && composer.$refs && composer.$refs.editor
      if (editor && editor.openMentionPanel) {
        editor.openMentionPanel()
      }
    },
    syncProjectAttachmentsFromTree() {
      const tree = this.$refs.fileTree
      if (!tree || !tree.displayFiles) {
        this.projectAttachments = []
        return
      }
      this.projectAttachments = (tree.displayFiles || []).map((file) => ({
        file_id: file.path || file.name,
        file_name: file.name,
        path: file.path,
        relative_file_path: file.path,
        display_filename: file.name,
        size: file.size || 0,
      }))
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
      this.hasDetailTabs = true
    },
    onMessageFileMentionClick(mention) {
      openMessageFileService.openFromMention(mention, this.getMessageFileOpenOptions())
    },
    onMessageAttachmentClick() {
      // 对话附件不预览（临时 id / 工作区 id 易错导致 404）；请到左侧工作区查看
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
      // D20：无多话题，复制话题已废弃
      if (this.$message) this.$message.warning('已取消「复制话题」（无话题模型）')
      void message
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
