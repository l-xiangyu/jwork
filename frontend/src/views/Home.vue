<template>
  <app-layout
    :active-nav="activeNav"
    :status-text="statusText"
    :status-type="statusType"
    :conversations="conversations"
    :active-conversation="''"
    :chat-history-open="chatHistoryOpen"
    :chat-history-loading="chatHistoryLoading"
    :suppress-chat-history="false"
    @nav-change="onNavChange"
    @go-chat-home="goChatHome"
    @toggle-chat-history="onToggleChatHistory"
    @select-conversation="navigateToProject"
    @delete-conversation="onDeleteConversation"
  >
    <!-- 工作台首页 — 对齐原版 AgentsPage（单列居中，无 ChatSubSider） -->
    <div v-if="activeNav === 'home'" class="chat-view agents-home">
      <div class="agents-home-body">
        <div class="chat-home-empty">
          <header class="chat-home-hero">
            <p class="hero-sub">你的专属 AI 团队已就绪</p>
            <h1 class="hero-title">今天需要我帮你做些什么？</h1>
          </header>
          <agent-strip
            class="chat-home-agents"
            :agents="expertOptions"
            :current="currentSkill"
            :loading="agentsLoading"
            @select="selectAgent"
            @create-employee="empDesignerVisible = true"
            @go-to-employees="activeNav = 'market'"
          />
          <div class="composer-panel">
            <message-editor
              ref="homeMessageEditor"
              home-draft
              :placeholder="inputPlaceholder"
              :visible="true"
              send-when-enter
              clear-after-send
              class-name="composer-editor"
              :bordered="false"
              :model-name="currentModelName"
              :model-loading="modelLoading"
              :internet-search="internetSearch"
              :mcp-count="selectedMcpServers.length"
              :mention-enabled="true"
              :is-sending="sending"
              :editor-loading="agentsLoading"
              @send="onChatSend"
              @model-select="showModelSelector"
              @mcp-select="showMCPSelector"
              @mention-click="showMentionPanel"
              @update:internetSearch="internetSearch = $event"
            />
            <div v-if="shouldShowSceneBadge || shouldShowPluginTips" class="composer-bottom-bar">
              <selected-scene-badge
                v-if="shouldShowSceneBadge"
                :scene="selectedScene"
                @close="onSceneClose"
              />
              <plugin-tips
                v-else-if="shouldShowPluginTips"
                :tools="mcpServers"
                @connect="openMcpManageDialog"
              />
            </div>
          </div>
          <div
            v-if="selectedScene"
            class="scene-config-area"
            :style="{ minHeight: scenePanelMinHeight + 'px' }"
          >
            <scene-config-panel
              :panels="sceneConfigPanels"
              :loading="sceneConfigLoading"
              variant="home"
              :field-values="sceneFieldValues"
              :selected-template-key="selectedTemplateKey"
              @field-change="onSceneFieldChange"
              @template-select="onSceneTemplateSelect"
              @guide-click="onSceneGuideClick"
            />
          </div>
        </div>
      </div>

      <approval-dialog
        :visible="approvalDialog.show"
        :dialog="approvalDialog"
        @approve="handleApproval"
      />
    </div>

    <!-- 员工页面 -->
    <market-panel
      ref="marketPanel"
      v-else-if="activeNav === 'market'"
      :market-builtin="marketBuiltin"
      :my-created-employees="myCreatedEmployees"
      :hired-employees="hiredEmployees"
      @load-market="loadMarket"
      @create-employee="empDesignerVisible = true"
      @edit-employee="onEditEmployee"
      @chat-employee="chatEmployee"
      @delete-employee="deleteEmployee"
    />

    <!-- 技能页面 -->
    <skills-page
      v-else-if="activeNav === 'skills'"
      :skills="skillMarket"
      @load-skill-market="loadSkillMarket"
      @create-skill-via-chat="startSkillCreationChat"
      @import-skill="handleImportSkill"
      @toggle-skill="toggleSkill"
      @refresh="loadSkillMarket"
    />

    <!-- MCP 页面 -->
    <mcp-page
      v-else-if="activeNav === 'mcp'"
      :servers="mcpServers"
      @load-mcp-servers="loadMcpServers"
      @mcp-manage="handleMcpManage"
      @mcp-delete="onMcpDelete"
      @mcp-toggle-enabled="onMcpToggleEnabled"
    />

    <!-- 管理面板 -->
    <admin-panel v-else-if="activeNav === 'admin'" @agents-changed="loadMarket" />

    <!-- 用户管理（全登录用户可见，数据范围=全部） -->
    <user-manage-panel v-else-if="activeNav === 'users'" />

    <!-- 回收站 -->
    <recycle-page
      v-else-if="activeNav === 'recycle'"
      :items="recycleItems"
      @restore="restoreItem"
      @batch-restore="batchRestoreItems"
      @permanent-delete="permanentDeleteItem"
      @empty-bin="emptyBin"
    />

    <employee-designer :visible="empDesignerVisible" :editing-employee="editingEmployee" @close="empDesignerVisible = false; editingEmployee = null" @employee-save="onSaveEmployee" @delete="onDeleteDesignedEmployee" />
    <m-c-p-server-dialog
      :visible="mcpDialogVisible"
      :server="mcpEditingServer"
      @close="onMcpDialogClose"
      @changed="loadMcpServers"
    />
    <mcp-selector-dialog
      :visible="mcpSelectorVisible"
      v-model="selectedMcpServers"
      @close="mcpSelectorVisible = false"
      @change="onMcpSelectionChange"
    />
    <model-selector-dialog
      :visible="modelSelectorVisible"
      v-model="selectedModelName"
      @close="modelSelectorVisible = false"
      @change="onModelSelectionChange"
    />

  </app-layout>
</template>

<script>
import { mapCreatedEmployeeItem } from '@/utils/employeeForm'
import { toAgentDisplayOption } from '@/utils/employeeDisplay'
import { apiFetch, isAjaxSuccess, getAjaxError, readFetchJson } from '@/utils/ajaxResult'
import { importSkillFile, toggleUserSkillStatus } from '@/api/skill'
import { sendChat, submitApproval, getMarketplace, getCustomEmployees, getHiredEmployees, getSkillMarket, getMcpServers, fetchAdminAgents } from '@/api/agent'
import AppLayout from '@/components/AppLayout'
import MarketPanel from '@/components/MarketPanel'
import SkillsPage from '@/components/SkillsPage'
import McpPage from '@/components/McpPage'
import AdminPanel from '@/components/AdminPanel'
import UserManagePanel from '@/components/UserManagePanel'
import RecyclePage from '@/components/RecyclePage'
import ApprovalDialog from '@/components/ApprovalDialog'
import AgentStrip from '@/components/AgentStrip'
import MessageEditor from '@/components/MessageEditor'
import ChatMessage from '@/components/ChatMessage'
import {
  isHomeEmptyState,
  deriveProjectTitle,
  buildTopicRoute,
  ensureProjectAndTopic,
} from '@/services/chat/home/HomeSendService'
import { loadSidebarConversations } from '@/services/chat/sidebarChatHistoryService'
import { deleteProject } from '@/api/project'
import ConversationService from '@/services/chat/conversation/ConversationService'
import DraftService from '@/services/chat/editor/DraftService'
import { HOME_DRAFT_CONVERSATION_ID, HOME_DRAFT_TOPIC_ID } from '@/constants/homeDraft'
import { stashPendingTopicSend } from '@/services/chat/home/pendingTopicSendService'
import { INTERNET_SEARCH_DEFAULT } from '@/utils/env'
import MCPServerDialog from '@/components/MCPServerDialog'
import McpSelectorDialog from '@/components/McpSelectorDialog'
import ModelSelectorDialog from '@/components/ModelSelectorDialog'
import EmployeeDesigner from '@/components/EmployeeDesigner'
import SelectedSceneBadge from '@/components/SelectedSceneBadge'
import PluginTips from '@/components/PluginTips'
import SceneConfigPanel from '@/components/SceneConfigPanel'
import { getScenesForAgent } from '@/constants/agentScenes'
import { SCENE_PANEL_MIN_HEIGHT_HOME } from '@/constants/skillPanelTypes'
import { fetchSceneSkillConfig } from '@/services/sceneConfigService'
import { resolveLocaleText } from '@/utils/localeText'
import { shouldShowSceneSwitcher as computeShouldShowSceneSwitcher, reconcileSceneSelection, shouldShowSceneBadge as computeShouldShowSceneBadge } from '@/utils/sceneSelection'
import { resolvePluginTipsState } from '@/utils/mcpPluginTips'
import { invalidateMentionCaches } from '@/services/mention/mentionDataService'
import {
  isPlausibleWorkspaceFilePath,
  scanTextForGeneratedFiles,
} from '@/utils/scanGeneratedFiles'
import {
  fetchAvailableModels,
  formatModelLabel,
  getSelectedModelName,
  resolveSelectedModelName,
} from '@/services/chat/modelSelectionService'
// 离线存储与缓存
import chatDb from '@/database/chat'
import MessageCacheStore from '@/stores/messageCache'
import MessageDbService from '@/services/chat/message/MessageDbService'
import ConversationDbService from '@/services/chat/conversation/ConversationDbService'

const DEFAULT_AGENT_PLACEHOLDER = '请输入您的需求，或上传文件，JAI将为您解决问题。Enter 发送；Shift + Enter 换行'
const AGENT_PLACEHOLDERS = {
  data: '输入需要分析的需求，JAI将为您进行全面的数据分析。Enter 发送；Shift + Enter 换行',
  design: '嗨！想一起创造点什么？你可以描述灵感，或上传图片让我帮你换背景、调色或转风格。Enter 发送；Shift + Enter 换行',
  ppt: '您可输入 PPT 的主题和具体要求，或上传文件，JAI将为您制作精美的 PPT。Enter 发送；Shift + Enter 换行',
}

const HOME_SELECTED_AGENT_KEY = 'home_selected_agent'

function restoreHomeSelectedAgent(availableCodes) {
  const codes = Array.isArray(availableCodes) ? availableCodes : []
  try {
    const saved = sessionStorage.getItem(HOME_SELECTED_AGENT_KEY)
      || sessionStorage.getItem('magic_home_selected_agent')
    if (saved && codes.includes(saved)) return saved
  } catch (e) { /* ignore */ }
  return codes[0] || ''
}

function persistHomeSelectedAgent(code) {
  if (!code) return
  try {
    sessionStorage.setItem(HOME_SELECTED_AGENT_KEY, code)
  } catch (e) { /* ignore */ }
}

export default {
  name: 'Home',
  components: {
    AppLayout, MarketPanel, SkillsPage, McpPage, AdminPanel, UserManagePanel, RecyclePage,
    ApprovalDialog, AgentStrip, MessageEditor, ChatMessage,
    MCPServerDialog, McpSelectorDialog, ModelSelectorDialog,     EmployeeDesigner,
    SelectedSceneBadge,
    PluginTips,
    SceneConfigPanel,
  },
  data() {
    return {
      activeNav: 'home',
      chatView: 'home',
      chatHistoryOpen: false,
      chatHistoryLoading: false,
      userInput: '',
      currentSkill: '',
      activeConversation: '',
      currentTopic: '',
      messages: [],
      loading: false,
      activityText: '',
      reactLogs: [],
      reactPanelExpanded: true,
      internetSearch: INTERNET_SEARCH_DEFAULT,
      mcpDialogVisible: false,
      mcpEditingServer: null,
      mcpSelectorVisible: false,
      modelSelectorVisible: false,
      selectedModelName: '',
      modelLoadingState: false,
      selectedMcpServers: [],
      empDesignerVisible: false,
      editingEmployee: null,
      conversations: [],
      historyInfo: { messages: 0, tokens: 0 },
      budgetInfo: { spent: 0, budget: 5 },
      approvalDialog: {
        show: false, requestId: '', toolName: '', toolArgs: '',
        thought: '', riskLevel: 'medium', riskLabel: '中风险',
        processing: false, remaining: 30, timerId: null,
      },
      askDialog: null, // { askId, question } 或 null
      systemAgentStatuses: {},
      builtinAgentCatalog: [],
      marketBuiltin: [],
      myCreatedEmployees: [],
      hiredEmployees: [],
      marketplace: [],
      skillMarket: [],
      mcpServers: [],
      mcpToolCount: 0,
      recycleItems: [],
      detailFile: null,
      detailFullscreen: false,
      // ── 员工列表加载态（初始 loading，待页面渲染后切回）──
      agentsLoading: true,
      // ── 发送状态 ──
      sending: false,
      // ── 场景/技能选择（D-1）──
      selectedScene: null,
      mcpListInitialized: false,
      // ── 技能配置面板（D-3）──
      sceneConfigLoading: false,
      sceneConfigPanels: [],
      sceneConfigPlaceholder: '',
      sceneFieldValues: {},
      selectedTemplateKey: '',
      scenePanelMinHeight: SCENE_PANEL_MIN_HEIGHT_HOME,
    }
  },
  computed: {
    hasMessages() {
      return this.messages.length > 0
    },
    currentTopicTitle() {
      const conv = this.conversations.find(c => c.id === this.activeConversation)
      if (conv && conv.title) return conv.title
      if (conv && conv.lastMessage) {
        return conv.lastMessage.length > 24 ? conv.lastMessage.slice(0, 24) + '...' : conv.lastMessage
      }
      return '未命名话题'
    },
    currentExtraFiles() {
      const conv = this.conversations.find(c => c.id === this.activeConversation)
      return conv && conv.extraFiles ? conv.extraFiles : []
    },
    agentList() {
      return this.hiredEmployees.map(emp => this.toAgentOption(emp))
    },
    currentAgentInfo() {
      return this.agentList.find(a => a.code === this.currentSkill) || { name: this.currentSkill, color: '#6366f1' }
    },
    /** 聊天首页圆形员工条：与「我的员工 → 我雇佣的」同一份 */
    expertOptions() {
      return this.agentList
    },
    statusText() {
      if (this.loading) {
        return this.activityText || '处理中...'
      }
      return `约 ${this.historyInfo.tokens} tokens · ¥${this.budgetInfo.spent.toFixed(2)}`
    },
    /** 当前对话对象（对齐原版 conversationStore.currentConversation） */
    currentConversation() {
      if (!this.activeConversation) return null
      return this.conversations.find(c => c.id === this.activeConversation) || null
    },
    statusType() {
      return this.loading ? 'warning' : 'success'
    },
    /** 话题面板开关 — 对齐原版 conversationStore.topicOpen */
    currentTopicOpen() {
      return this.$store.state.conversation.topicOpen
    },
    /** 设置面板开关 — 对齐原版 conversationStore.settingOpen */
    showSetting() {
      return this.$store.state.conversation.settingOpen
    },
    inputPlaceholder() {
      if (this.sceneConfigPlaceholder) return this.sceneConfigPlaceholder
      return AGENT_PLACEHOLDERS[this.currentSkill] || DEFAULT_AGENT_PLACEHOLDER
    },
    /** 当前模型名称 — 传递给 MessageEditor 显示在模型选择器中 */
    currentModelName() {
      return formatModelLabel(this.selectedModelName)
    },
    modelLoading() {
      return this.modelLoadingState
    },
    /** 当前选中的工作区对象 */
    selectedWorkspace() {
      return this.$store.getters['workspace/selectedWorkspace']
    },
    isOffline() {
      return this.$store.getters['workspace/isOffline']
    },
    isMaintenance() {
      return this.$store.getters['workspace/isServiceMaintenance']
    },
    maintenanceDescription() {
      return this.$store.state.workspace.serviceStatus.maintenanceDescription
    },
    isWsConnecting() {
      return this.$store.getters['workspace/isWsConnecting']
    },
    appVersion() {
      return this.$store.state.workspace.serviceStatus.appVersion
    },
    /** 当前员工可用场景列表 — 对齐原版 mode.playbooks */
    agentScenes() {
      return getScenesForAgent(this.currentSkill)
    },
    /** 是否显示场景切换行 — 对齐原版 useSceneSelection.shouldShowSceneControls */
    shouldShowSceneSwitcher() {
      return computeShouldShowSceneSwitcher(this.agentScenes, this.selectedScene)
    },
    shouldShowSceneBadge() {
      return computeShouldShowSceneBadge(this.agentScenes, this.selectedScene)
    },
    shouldShowPluginTips() {
      return resolvePluginTipsState(
        this.mcpServers,
        this.mcpListInitialized,
        this.selectedScene
      ).shouldShowPluginTips
    },
  },
  watch: {
    currentSkill() {
      this.selectedScene = reconcileSceneSelection(this.agentScenes, null)
    },
    agentScenes: {
      immediate: true,
      handler(scenes) {
        this.selectedScene = reconcileSceneSelection(scenes, this.selectedScene)
      },
    },
    selectedScene: {
      immediate: true,
      handler(scene) {
        this.loadSceneConfig(scene)
      },
    },
  },
  created() {
    this.loadConversations()
    this.bootstrapAgents()
    this.bootstrapModelSelection()
    this.loadMcpServers()
    this.loadRecycle()
    this._activityThrottle = null
    this._pendingActivity = ''
    this._syncTimer = null

    // 初始化服务状态监听（1:1 对齐 GlobalServiceStatus）
    this._cleanupServiceMonitor = this.$store.dispatch('workspace/initServiceMonitor')

    // 监听文件预览 store，当 ChatFileTree 点击触发预览时同步到 detailFile
    this._unwatchFilePreview = this.$store.watch(
      (state) => state.filePreview.open,
      (open) => {
        if (open && this.$store.state.filePreview.previewInfo) {
          const info = this.$store.state.filePreview.previewInfo
          this.detailFile = {
            path: info.path || info.file_id || '',
            name: info.file_name || '',
            size: info.file_size || 0,
          }
        } else if (!open) {
          this.detailFile = null
        }
      }
    )

    const tab = this.$route.query.tab
    if (tab && tab !== 'home') {
      this.activeNav = tab
      const loaders = {
        market: 'loadMarket',
        skills: 'loadSkillMarket',
        mcp: 'loadMcpServers',
        recycle: 'loadRecycle',
      }
      const fn = loaders[tab]
      if (fn && this[fn]) this[fn]()
    }
  },
  beforeDestroy() {
    if (this._unwatchFilePreview) {
      this._unwatchFilePreview()
    }
    // 清理服务状态监听定时器
    this.$store.dispatch('workspace/destroyServiceMonitor')
  },
  methods: {
    onNavChange(nav) {
      if (this.activeNav === 'home' && nav !== 'home') {
        this.saveCurrentConversation()
      }
      this.activeNav = nav
      if (nav === 'home') {
        this.goChatHome()
      }
      if (nav === 'market') this.loadMarket()
      if (nav === 'skills') this.loadSkillMarket()
      if (nav === 'mcp') this.loadMcpServers()
      if (nav === 'recycle') this.loadRecycle()
    },
    // ── 员工 ──
    mapMarketplaceItem(item) {
      const builtin = item.builtin === true || item.builtin === 'true'
      return {
        id: item.id,
        code: item.code,
        name: item.name,
        desc: item.desc || item.itemDesc || '',
        icon: item.icon,
        skills: item.skills || [],
        status: item.status,
        publishStatus: item.status,
        publisher: builtin ? 'system' : 'custom',
        isCustom: !builtin,
        builtin,
      }
    },
    toAgentOption(emp) {
      return toAgentDisplayOption(emp)
    },
    onEditEmployee(emp) {
      this.editingEmployee = emp
      this.empDesignerVisible = true
    },
    onSaveEmployee(form) {
      const wasEditing = !!(form && (form.id || form.code))
      const url = wasEditing ? '/api/admin/employees/update' : '/api/admin/employees/create'
      apiFetch(url, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(form)
      }).then(async (r) => {
        let data = {}
        try {
          data = await r.json()
        } catch (e) {
          throw new Error('响应解析失败')
        }
        if (!r.ok || !isAjaxSuccess(data)) {
          this.$message.error(getAjaxError(data, '操作失败'))
          return
        }
        this.$message.success(wasEditing ? '员工已更新' : '员工已创建')
        this.empDesignerVisible = false
        this.editingEmployee = null
        this.activeNav = 'market'
        await this.loadMarket()
        this.$nextTick(() => {
          const panel = this.$refs.marketPanel
          if (panel && panel.showCreatedView) panel.showCreatedView()
        })
      }).catch(e => this.$message.error('操作失败: ' + e.message))
    },
    onDeleteDesignedEmployee(emp) {
      this.$confirm('确定删除员工 ' + emp.name + '？').then(() => {
        apiFetch('/api/admin/employees/delete', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ id: emp.id, code: emp.code })
        }).then(async (r) => {
          const data = await r.json()
          if (!r.ok || !isAjaxSuccess(data)) {
            this.$message.error(getAjaxError(data, '删除失败'))
            return
          }
          this.$message.success('已删除')
          this.empDesignerVisible = false
          this.editingEmployee = null
          await this.loadMarket()
        })
      }).catch(() => {})
    },
    chatEmployee(emp) {
      this.selectAgent(emp.code)
      this.activeNav = 'home'
      this.goChatHome()
    },
    deleteEmployee(emp) {
      this.$confirm('确定删除员工 ' + emp.name + '？', '提示').then(async () => {
        const resp = await apiFetch('/api/admin/employees/delete', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ agentCode: emp.code })
        })
        const data = await resp.json()
        if (!resp.ok || !isAjaxSuccess(data)) {
          this.$message.error(getAjaxError(data, '删除失败'))
          return
        }
        this.$message.success('已删除 ' + emp.name)
        await this.loadMarket()
      }).catch(() => {})
    },
    // ── 技能 ──
    toggleSkill(sk) {
      const currentlyEnabled = sk.status !== 'inactive'
      const action = currentlyEnabled ? 'disable' : 'enable'
      toggleUserSkillStatus(sk.name, action)
        .then(() => {
          const item = this.skillMarket.find(s => s.name === sk.name && s.source === 'user')
          if (item) {
            item.status = currentlyEnabled ? 'inactive' : 'active'
          }
          this.$message.success(currentlyEnabled ? '已停用' : '已启用')
        })
        .catch(err => {
          this.$message.error(err.message || '操作失败')
        })
    },
    // ── 回收站 ──
    async loadRecycle() {
      try {
        const data = await readFetchJson(await apiFetch('/api/recycle/list'), '加载回收站失败')
        this.recycleItems = Array.isArray(data) ? data : []
      } catch (e) {
        console.error(e)
        this.recycleItems = []
      }
    },
    async restoreItem(item) {
      try {
        await readFetchJson(await apiFetch('/api/recycle/restore', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ id: item.id, type: item.type, name: item.name }),
        }), '恢复失败')
        this.$message.success('已恢复')
        this.loadRecycle()
        this.loadConversations()
      } catch (e) {
        this.$message.error(e.message || '恢复失败')
      }
    },
    async batchRestoreItems(items) {
      if (!items || !items.length) return
      try {
        for (const item of items) {
          await readFetchJson(await apiFetch('/api/recycle/restore', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ id: item.id, type: item.type, name: item.name }),
          }), '恢复失败')
        }
        this.$message.success('已恢复')
        this.loadRecycle()
        this.loadConversations()
      } catch (e) {
        this.$message.error(e.message || '恢复失败')
      }
    },
    async permanentDeleteItem(item) {
      try {
        await readFetchJson(await apiFetch('/api/recycle/delete', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ id: item.id, type: item.type, name: item.name }),
        }), '永久删除失败')
        this.$message.success('已永久删除')
        this.loadRecycle()
      } catch (e) {
        this.$message.error(e.message || '永久删除失败')
      }
    },
    async emptyBin() {
      try {
        await readFetchJson(await apiFetch('/api/recycle/empty', { method: 'POST' }), '清空失败')
        this.$message.success('已清空')
        this.loadRecycle()
      } catch (e) {
        this.$message.error(e.message || '清空失败')
      }
    },
    // ── 对话导航 ──
    onToggleChatHistory() {
      this.chatHistoryOpen = !this.chatHistoryOpen
      if (this.chatHistoryOpen) {
        this.loadConversations()
      }
    },
    async onDeleteConversation(convId) {
      try {
        await this.$confirm('确定删除该对话？删除后可在回收站恢复。', '删除对话', {
          confirmButtonText: '确定', cancelButtonText: '取消', type: 'warning',
        })
        const isCurrent = this.activeConversation === convId
        ConversationService.deleteConversation(convId)
        await deleteProject(convId).catch(() => {})
        const remaining = this.conversations.filter((c) => c.id !== convId)
        this.conversations = remaining
        if (isCurrent && remaining.length) {
          this.saveCurrentConversation()
          this.navigateToProject(remaining[0].id)
        } else if (isCurrent) {
          this.goChatHome()
        }
        this.$message.success('对话已移入回收站')
      } catch { /* 取消 */ }
    },
    goChatHome() {
      this.saveCurrentConversation()
      this.activeConversation = ''
      this.messages = []
      this.userInput = ''
      this.currentTopic = ''
      this.detailFile = null
      this.detailFullscreen = false
      this.chatHistoryOpen = false
      this.activeNav = 'home'
      this.$store.dispatch('message/reset')
      DraftService.deleteDraft(HOME_DRAFT_CONVERSATION_ID, HOME_DRAFT_TOPIC_ID)
      if (this.$refs.homeMessageEditor && this.$refs.homeMessageEditor.clear) {
        this.$refs.homeMessageEditor.clear()
      }
      if (this.$route.path !== '/') {
        this.$router.push('/').catch(() => {})
      }
    },

    /** 从对话历史进入项目聊天页（D20） */
    navigateToProject(convId) {
      if (!convId) return
      this.chatHistoryOpen = false
      const projectRoute = '/project/' + encodeURIComponent(convId)
      if (this.$route.path !== projectRoute) {
        this.$router.push(projectRoute).catch(() => {})
      }
    },

    /**
     * 同步 Home.vue 本地 messages → Vuex Message Store
     * ChatMessageList 从 Vuex store 读取消息进行渲染
     */
    syncMessagesToStore() {
      const store = this.$store
      const topicId = this.currentTopic || ''

      // 切换到当前对话
      store.dispatch('message/switchConversation', {
        conversationId: this.activeConversation,
        topicId,
      })

      // 将本地消息格式转换为 FullMessage 格式
      if (this.messages.length > 0) {
        const formattedMessages = this.messages.map((m, i) => ({
          message_id: m.message_id || `local-${Date.now()}-${i}`,
          temp_id: m.temp_id,
          conversation_id: this.activeConversation,
          sender_id: m.role === 'user' ? 'local-user' : 'ai',
          name: m.role === 'user' ? '你' : (m.agentName || 'JAI'),
          avatar: m.avatar || '',
          is_self: m.role === 'user',
          send_time: typeof m.createdAt === 'number'
            ? Math.floor(m.createdAt / 1000)
            : Math.floor(Date.now() / 1000),
          type: m.type || 'text',
          message: {
            type: m.type || 'text',
            content: m.content || '',
            text: m.type === 'text' ? { content: m.content || '' } : undefined,
            markdown: m.type === 'markdown' ? { content: m.content || '' } : undefined,
            topic_id: topicId,
            attachments: m.attachments || [],
          },
          send_status: m._failed ? 3 : (m._sending ? 1 : 2),
          seen_status: 'read',
          unread_count: 0,
          toolCalls: m.toolCalls,
          agentName: m.agentName,
          role: m.role,
          content: m.content,
          createdAt: m.createdAt,
          tokens: m.tokens,
        }))

        store.dispatch('message/initMessages', {
          conversationId: this.activeConversation,
          topicId,
          messages: formattedMessages,
        })
      }
    },

    /**
     * 节流同步消息到 Store（用于流式输出中）
     * 每 100ms 最多同步一次，避免频繁更新
     */
    _throttleSyncToStore() {
      if (this._syncTimer) return
      this._syncTimer = setTimeout(() => {
        this.syncMessagesToStore()
        this._syncTimer = null
      }, 100)
    },

    /** 将 Home.vue conversations 同步到 Vuex Conversation Store */
    syncConversationsToStore() {
      const convs = this.conversations.map((c) => ({
        id: c.id,
        user_id: 'local-user',
        receive_type: c.receive_type || 3, // default AI conversation
        receive_id: c.receive_id || c.agentCode || c.id,
        receive_organization_code: 'default',
        is_not_disturb: c.is_not_disturb || 0,
        is_top: c.is_top || 0,
        is_mark: c.is_mark || 0,
        extra: { agentCode: c.agentCode || c.agentSkill, title: c.title },
        status: 1, // Normal
        last_receive_message: c.lastMessage
          ? { time: Math.floor((new Date(c.updatedAt || Date.now()).getTime()) / 1000), seq_id: '', text: c.lastMessage, topic_id: '', type: 'text' }
          : undefined,
        topic_default_open: false,
        user_organization_code: 'default',
        current_topic_id: c.current_topic_id || '',
        unread_dots: c.unread_dots || 0,
        topic_unread_dots: c.topic_unread_dots || {},
        receive_inputting: {},
        last_receive_message_time: Math.floor((new Date(c.updatedAt || Date.now()).getTime()) / 1000),
      }))
      // 初始化到 store
      this.$store.dispatch('conversation/initConversations', convs)

      // 如果有当前对话，设置为 current
      if (this.activeConversation) {
        const currentConv = this.$store.state.conversation.conversations[this.activeConversation]
        if (currentConv) {
          this.$store.dispatch('conversation/setCurrentConversation', currentConv)
        }
      }
    },
    /** @deprecated 首页不再内嵌聊天；保留供 send() 内部设置会话 ID */
    openConversation(convId) {
      const conv = this.conversations.find((c) => c.id === convId)
      if (!conv) return
      this.activeConversation = convId
      this.currentSkill = conv.agentCode || ''
      this.currentTopic = conv.current_topic_id || this.currentTopic || ''
    },
    saveCurrentConversation() {
      if (!this.activeConversation) return
      const conv = this.conversations.find(c => c.id === this.activeConversation)
      if (conv) {
        conv.messages = JSON.parse(JSON.stringify(this.messages))
        // 写入 IndexedDB 消息表
        try {
          if (chatDb.isDbAvailable() && this.messages.length > 0) {
            const topicId = this.currentTopic || ''
            // 格式化消息写入 MessageCacheStore（LRU 缓存）
            MessageCacheStore.set(this.activeConversation, topicId, {
              page: 1,
              pageSize: 10,
              totalPages: Math.ceil(this.messages.length / 10),
              messages: this.messages.map((m, i) => ({
                ...m,
                message_id: m.message_id || `cached-${Date.now()}-${i}`,
                seq_id: typeof m.seq_id === 'string' ? m.seq_id : ''
              }))
            }, 1)
          }
        } catch(e) {
          console.warn('MessageCacheStore write failed:', e)
        }
      }
      this.persistConversations()
    },
    persistConversations() {
      // localStorage 持久化（保持向后兼容）
      try {
        const data = this.conversations.map(c => ({
          id: c.id, title: c.title, name: c.name, lastMessage: c.lastMessage,
          updatedAt: c.updatedAt, agentCode: c.agentCode, messages: c.messages,
          extraFiles: c.extraFiles
        }))
        localStorage.setItem('magic_conversations', JSON.stringify(data))
      } catch(e) {}

      // IndexedDB 持久化（离线存储）
      try {
        if (chatDb.isDbAvailable()) {
          ConversationDbService.addConversationsToDB(this.conversations)
        }
      } catch(e) {
        console.warn('IndexedDB persist failed:', e)
      }
    },
    async loadConversations() {
      this.chatHistoryLoading = true
      try {
        this.conversations = await loadSidebarConversations()
      } catch (e) {
        console.warn('[Home] loadConversations failed:', e)
        this.conversations = []
      } finally {
        this.chatHistoryLoading = false
      }
      this.$nextTick(() => this.syncConversationsToStore())
    },
    getOrCreateConversation(msg) {
      if (this.activeConversation) {
        const conv = this.conversations.find(c => c.id === this.activeConversation)
        if (conv) return conv
      }
      const convId = 'conv_' + Date.now()
      const agent = this.agentList.find(a => a.code === this.currentSkill) || {}
      const conv = {
        id: convId,
        title: msg.length > 20 ? msg.slice(0, 20) + '...' : msg,
        name: agent.name || this.currentSkill,
        lastMessage: msg,
        updatedAt: new Date().toISOString(),
        agentCode: this.currentSkill,
        messages: [],
        extraFiles: [],
      }
      this.conversations.unshift(conv)
      this.activeConversation = convId
      // 同步到 Vuex Store
      this.$nextTick(() => this.syncConversationsToStore())
      return conv
    },
    registerGeneratedFile(path, name) {
      if (!this.activeConversation || !isPlausibleWorkspaceFilePath(path)) return
      const conv = this.conversations.find(c => c.id === this.activeConversation)
      if (!conv) return
      if (!conv.extraFiles) conv.extraFiles = []
      const exists = conv.extraFiles.some(f => f.path === path)
      if (exists) return
      const file = {
        name: name || path.split('/').pop(),
        path: path,
        dir: false,
        source: 'generated',
      }
      conv.extraFiles.push(file)
      if (path.startsWith('slides/')) {
        this.openDetailFile(file)
      }
    },
    openDetailFile(file) {
      if (!file || !file.path) return
      this.detailFile = file
      this.detailFullscreen = false
      // 同步到 filePreview store
      const fileName = file.name || (file.path ? file.path.split('/').pop() : '文件')
      const ext = fileName.includes('.') ? fileName.split('.').pop().toLowerCase() : ''
      this.$store.dispatch('filePreview/openPreview', {
        file_id: file.path,
        file_name: fileName,
        file_extension: ext,
        path: file.path,
        file_size: file.size || 0,
      })
    },
    closeDetailPanel() {
      this.detailFile = null
      this.detailFullscreen = false
      // 同步清除 filePreview store
      this.$store.dispatch('filePreview/clearPreview')
    },
    scanTextForFiles(text) {
      scanTextForGeneratedFiles(text, (path, name) => {
        this.registerGeneratedFile(path, name)
      })
    },
    refreshWorkspaceFiles() {
      if (this.$refs.topicSidebar) {
        this.$refs.topicSidebar.refreshFiles()
      }
    },
    handleUpload() {
      if (!this.activeConversation) {
        // 自动创建对话后允许上传
        this.getOrCreateConversation('文件上传')
        this.$nextTick(() => {
          const sidebar = this.$refs.topicSidebar
          if (sidebar) sidebar.triggerUpload()
        })
        return
      }
      this.$nextTick(() => {
        const sidebar = this.$refs.topicSidebar
        if (sidebar) sidebar.triggerUpload()
      })
    },
    selectAgent(code) {
      this.currentSkill = code
      persistHomeSelectedAgent(code)
      this.selectedScene = null
    },
    /** 选中场景 — 对齐原版 sceneStateStore.setCurrentScene */
    onSceneSelect(scene) {
      this.selectedScene = scene
    },
    onSceneClose() {
      this.selectedScene = null
      this.resetSceneConfig()
    },
    /** 加载场景技能配置 — 对齐原版 SceneStateStore.setCurrentScene → fetchSkillConfigs */
    async loadSceneConfig(scene) {
      if (!scene || !scene.id) {
        this.resetSceneConfig()
        return
      }
      this.sceneConfigLoading = true
      this.sceneFieldValues = {}
      this.selectedTemplateKey = ''
      try {
        const config = await fetchSceneSkillConfig(scene.id)
        this.sceneConfigPanels = config.panels || []
        this.sceneConfigPlaceholder = config.placeholder || ''
        this.initSceneFieldValues(config.panels || [])
        const demoPanel = (config.panels || []).find(p => p.type === 'demo')
        if (demoPanel && demoPanel.demo) {
          this.selectedTemplateKey = demoPanel.demo.default_selected_template_key || ''
        }
      } catch (e) {
        console.error('loadSceneConfig failed:', e)
        this.sceneConfigPanels = []
      } finally {
        this.sceneConfigLoading = false
      }
    },
    initSceneFieldValues(panels) {
      const values = {}
      panels.forEach(panel => {
        if (panel.type !== 'field' || !panel.field) return
        ;(panel.field.items || []).forEach(item => {
          values[item.data_key] = item.current_value || item.default_value || ''
        })
      })
      this.sceneFieldValues = values
    },
    resetSceneConfig() {
      this.sceneConfigLoading = false
      this.sceneConfigPanels = []
      this.sceneConfigPlaceholder = ''
      this.sceneFieldValues = {}
      this.selectedTemplateKey = ''
    },
    onSceneFieldChange({ dataKey, value }) {
      this.$set(this.sceneFieldValues, dataKey, value)
    },
    onSceneTemplateSelect(template) {
      this.selectedTemplateKey = template.value || ''
    },
    onSceneGuideClick(item) {
      if (item && item.description) {
        this.$message && this.$message.info(resolveLocaleText(item.description))
      }
    },
    openMcpManageDialog() {
      this.mcpEditingServer = null
      this.mcpDialogVisible = true
    },
    onMcpDialogClose() {
      this.mcpDialogVisible = false
      this.mcpEditingServer = null
      this.loadMcpServers()
    },
    selectConversation(id) {
      this.activeConversation = id
    },
    newConversation() {
      this.goChatHome()
    },
    showModelSelector() {
      this.modelSelectorVisible = true
    },
    onModelSelectionChange(name) {
      this.selectedModelName = name || ''
    },
    async bootstrapModelSelection() {
      this.modelLoadingState = true
      try {
        const models = await fetchAvailableModels()
        this.selectedModelName = resolveSelectedModelName(models)
      } catch {
        this.selectedModelName = getSelectedModelName()
      } finally {
        this.modelLoadingState = false
      }
    },
    showMCPSelector() {
      this.mcpSelectorVisible = true
    },
    /** @提及面板 — 1:1 对齐原版 At 按钮点击行为
     *  当前版本弹出建议进行 @提及（完整 MentionPanel 待后续补全） */
    showMentionPanel() {
      const editor = this.$refs.homeMessageEditor
      if (editor && editor.openMentionPanel) {
        editor.openMentionPanel()
      }
    },
    onMcpSelectionChange(ids) {
      this.selectedMcpServers = ids
      this.mcpToolCount = ids.length
    },
    handleSend(text) {
      // 兼容旧版调用（TopicMessagePanel 等仍可能传入 HTML）
      const div = document.createElement('div')
      div.innerHTML = text
      const plain = div.textContent.trim() || div.innerText.trim() || text
      this.userInput = plain
      this.send()
    },
    onChatSend(sendData) {
      // MessageEditor emits SendData: { jsonValue, normalValue, files, onlyTextContent }
      var self = this
      var text = typeof sendData === 'string' ? sendData : ((sendData && sendData.normalValue) || '')
      if (!text.trim()) return

      self.sending = true
      var storeTopicId =
        (self.$store.state.conversation.currentConversation &&
          self.$store.state.conversation.currentConversation.current_topic_id) ||
        ''
      var topicId = self.currentTopic || storeTopicId || ''
      var isHome =
        self.activeNav === 'home' || isHomeEmptyState(self.activeConversation, topicId)

      if (isHome) {
        var ws = self.selectedWorkspace
        var workspaceName = (ws && ws.name) || 'default'
        var agentCode = self.currentSkill
        if (agentCode !== 'design' && /海报|设计/.test(text)) {
          agentCode = 'design'
          self.currentSkill = 'design'
          persistHomeSelectedAgent('design')
        }
        ensureProjectAndTopic({
          store: self.$store,
          agentCode: agentCode,
          messagePreview: text,
          workspaceName: workspaceName,
          existingConversationId: self.activeConversation,
          existingTopicId: topicId,
        })
          .then(function (result) {
            self.activeConversation = result.conversationId
            self.currentTopic = result.topicId
            self.syncLocalConversationFromStore(result.conversationId, text, result.createdProject)
            self.loadConversations()
            self.syncConversationsToStore()
            self.$store.dispatch('conversation/updateConversationCurrentTopicId', {
              conversationId: result.conversationId,
              topicId: result.topicId,
            })
            stashPendingTopicSend({
              projectId: result.conversationId,
              topicId: result.topicId || result.conversationId,
              text: text,
              skill: agentCode,
              // 首页进话题页首发必须带上 @ 解析结果，否则后端当普通字处理
              mentions: (typeof sendData === 'object' && sendData && Array.isArray(sendData.mentions))
                ? sendData.mentions
                : [],
              attachments: (typeof sendData === 'object' && sendData && Array.isArray(sendData.attachments))
                ? sendData.attachments
                : [],
              internetSearch: !!self.internetSearch,
            })
            self.userInput = ''
            self.navigateToTopicPage(result.conversationId, result.topicId || result.conversationId)
          })
          .catch(function (err) {
            self.$message && self.$message.error('创建失败: ' + (err.message || err))
          })
          .finally(function () {
            self.sending = false
          })
        return
      }

      self.userInput = text
      self.send().catch(function () {
        self.userInput = text
      }).finally(function () {
        self.sending = false
      })
    },
    /** 从 store 同步新建项目到本地 conversations 列表 */
    syncLocalConversationFromStore(conversationId, lastMessage, isNew) {
      if (!isNew) return
      var conv = this.$store.state.conversation.conversations[conversationId]
      if (!conv) return
      if (this.conversations.find(function (c) { return c.id === conversationId })) return
      var title = (conv.extra && conv.extra.title) || deriveProjectTitle(lastMessage)
      this.conversations.unshift({
        id: conversationId,
        title: title,
        name: this.currentAgentInfo.name,
        lastMessage: lastMessage,
        updatedAt: new Date().toISOString(),
        agentCode: this.currentSkill,
        messages: [],
        extraFiles: [],
        current_topic_id: conv.current_topic_id || this.currentTopic,
        receive_type: 3,
      })
      this.persistConversations()
    },
    /** 跳转到项目对话页（D20：无 topic URL） */
    navigateToTopicPage(conversationId, topicId) {
      if (!conversationId) return
      var route = buildTopicRoute(conversationId, topicId || conversationId)
      if (this.$route.path !== route) {
        this.$router.push(route).catch(function () {})
      }
    },
    sendQuick(text) {
      this.userInput = text
      this.send()
    },
    async send() {
      const msg = this.userInput.trim()
      if (!msg || this.loading) return

      this.messages.push({ role: 'user', content: msg, createdAt: Date.now() })
      this.userInput = ''

      const conv = this.getOrCreateConversation(msg)
      conv.lastMessage = msg
      conv.updatedAt = new Date().toISOString()
      if (!conv.title) {
        conv.title = '新对话'
      }

      this.chatHistoryOpen = false

      // 同步用户消息到 Store
      this.syncMessagesToStore()

      this.loading = true
      this.activityText = '正在启动 Agent...'
      this.reactLogs = []
      this.reactPanelExpanded = true

      let skill = this.currentSkill
      if (skill === 'auto') {
        skill = this.detectSkill(msg)
      }

      try {
        const skillName = skill
        const history = this.messages.slice(0, -1)
          .filter(m => m.role === 'user' || m.role === 'assistant')
          .slice(-20)
          .map(m => ({ role: m.role, content: m.content || '' }))
        var sendFailed = false
        var sendErrorMessage = ''
        await sendChat(msg, skill, (event, data) => {
          switch (event) {
            case 'step':
              this.activityText = `处理中... (步骤 ${data.current})`
              break
            case 'stage': {
              const msg = (data && data.message) || '文档处理中…'
              const cur = data && data.current
              const tot = data && data.total
              this.activityText = (cur != null && tot != null)
                ? `${msg} (${cur}/${tot})`
                : msg
              break
            }
            case 'thinking':
              this.activityText = this.formatThinkingActivity(data && data.content)
              break
            case 'content':
              this.activityText = '回复中...'
              this.updateLastMessage({
                role: 'assistant',
                content: (data && data.content) || '',
                agentName: this.currentAgentInfo.name,
              })
              break
            case 'tool_call':
              this.activityText = '使用工具: ' + (data.name || data.tool || data.toolName || 'tool')
              this.addToolCall(data.name || data.tool || data.toolName, data.arguments || data.args)
              break
            case 'tool_result':
              this.markToolDone(data.result)
              this.scanTextForFiles(data.result)
              break
            case 'done':
              this.finalizeMessage(data.content)
              this.scanTextForFiles(data.content)
              this.refreshWorkspaceFiles()
              break
            case 'history':
              this.historyInfo = { messages: data.messages, tokens: data.tokens }
              break
            case 'budget':
              this.budgetInfo = { spent: data.spent, budget: data.budget }
              break
            case 'approval_required':
              this.activityText = '等待审批: ' + (data.toolName || data.tool)
              this.showApproval({
                ...data,
                tool: data.toolName || data.tool,
                args: data.arguments || data.args,
              })
              break
            case 'user_input_required':
            case 'ask':
              this.activityText = '需要回答: ' + data.question
              this.showAskDialog(data)
              break
            case 'error':
              sendFailed = true
              sendErrorMessage = data.message || '未知错误'
              this.handleError(sendErrorMessage)
              break
            case 'aborted':
              this.activityText = '已中断'
              this.refreshWorkspaceFiles()
              break
            case 'log':
              this.appendReactLog(data.text || data.message)
              break
          }
          // 每次流式事件后同步到 Store（节流 100ms）
          this._throttleSyncToStore()
        }, this.selectedMcpServers, history, {
          model: this.selectedModelName || getSelectedModelName(),
          internetSearch: !!this.internetSearch,
        })
        if (sendFailed) {
          throw new Error(sendErrorMessage || '发送失败')
        }
      } catch (err) {
        this.handleError(err)
        throw err
      }

      this.loading = false
      this.saveCurrentConversation()
      // 执行完成后自动折叠 React 面板
      this.reactPanelExpanded = false
      // 最终同步
      this.syncMessagesToStore()
    },
    updateLastMessage(msg) {
      const last = this.messages[this.messages.length - 1]
      if (last && last.role === 'assistant') {
        last.content = msg.content
        if (msg.agentName) last.agentName = msg.agentName
      } else {
        this.messages.push({
          ...msg,
          createdAt: Date.now(),
        })
      }
    },
    ensureAssistantMessage() {
      const last = this.messages[this.messages.length - 1]
      if (!last || last.role !== 'assistant') {
        this.messages.push({
          role: 'assistant',
          content: '',
          toolCalls: [],
          createdAt: Date.now(),
          agentName: this.currentAgentInfo.name,
        })
      }
      return this.messages[this.messages.length - 1]
    },
    addToolCall(name, args) {
      const last = this.ensureAssistantMessage()
      if (!last.toolCalls) {
        this.$set(last, 'toolCalls', [])
      }
      last.toolCalls.push({ name, args, done: false })
    },
    markToolDone(result) {
      for (let i = this.messages.length - 1; i >= 0; i--) {
        const msg = this.messages[i]
        if (msg.toolCalls) {
          const pending = msg.toolCalls.find(tc => !tc.done)
          if (pending) {
            pending.done = true
            pending.result = result
            break
          }
        }
      }
    },
    finalizeMessage(answer) {
      const last = this.messages[this.messages.length - 1]
      if (last && last.role === 'assistant') {
        last.content = answer
        if (!last.agentName) last.agentName = this.currentAgentInfo.name
      } else {
        this.messages.push({
          role: 'assistant',
          content: answer,
          createdAt: Date.now(),
          agentName: this.currentAgentInfo.name,
        })
      }
    },
    formatThinkingActivity(content) {
      if (!content) return '思考中...'
      const text = String(content).replace(/\s+/g, ' ').trim()
      if (text.length <= 36) return '思考中: ' + text
      return '思考中: ' + text.slice(0, 36) + '...'
    },
    formatLogActivity(text) {
      if (!text) return ''
      if (/\[执行\]/.test(text)) {
        const m = text.match(/\[执行\]\s*(.+)/)
        return m && m[1] ? '正在执行 ' + m[1].trim() : '正在执行...'
      }
      if (/\[调用\]/.test(text)) {
        const m = text.match(/\[调用\]\s*(.+)/)
        return m && m[1] ? '正在调用 ' + m[1].trim().replace(/^调\s*/, '') : '正在调用工具...'
      }
      if (/Agent\s+.+\s+已启动/.test(text)) return 'Agent 已启动'
      if (/步骤\s+\d+/.test(text)) {
        const m = text.match(/步骤\s+(\d+)/)
        return m ? `ReAct 第 ${m[1]} 步` : ''
      }
      return ''
    },
    appendReactLog(text) {
      if (!text) return
      if (/\[预算\]/.test(text) && !/\[(执行|调用|思考|错误|警告|调度|选择|模型|统计)\]/.test(text)) return

      const formatted = this.formatLogActivity(text)
      if (formatted) {
        this._pendingActivity = formatted
        if (!this._activityThrottle) {
          this._activityThrottle = setTimeout(() => {
            this.activityText = this._pendingActivity
            this._activityThrottle = null
          }, 250)
        }
      }

      if (!/\[(执行|调用|思考|错误|警告|调度|选择|模型|统计)\]/.test(text) && !/步骤\s+\d+/.test(text) && !/已启动/.test(text)) {
        return
      }

      this.reactLogs.push(text)
      if (this.reactLogs.length > 12) {
        this.reactLogs.splice(0, this.reactLogs.length - 12)
      }
    },
    handleError(err) {
      const msg = err && err.message ? err.message : String(err || '未知错误')
      this.messages.push({ role: 'system', content: '错误: ' + msg })
      this.$message && this.$message.error(msg)
    },
    detectSkill(msg) {
      const m = msg.toLowerCase()
      if (m.includes('分析') || m.includes('数据') || m.includes('报表') || m.includes('订单') || m.includes('销售') || m.includes('金额')) return 'data-analyst'
      if (m.includes('设计') || m.includes('图片') || m.includes('海报')) return 'design'
      if (m.includes('ppt') || m.includes('幻灯') || m.includes('slide')) return 'slider'
      return ''
    },
    showApproval(obj) {
      const dangerousTools = ['send_email', 'shell_exec', 'delete_files', 'write_file']
      let riskLevel = 'medium'
      let riskLabel = '中风险'
      if (dangerousTools.includes(obj.tool)) {
        riskLevel = 'high'
        riskLabel = '高风险'
      } else if (obj.tool.startsWith('query_') || obj.tool.startsWith('read_')) {
        riskLevel = 'low'
        riskLabel = '低风险'
      }
      if (this.approvalDialog.timerId) clearInterval(this.approvalDialog.timerId)
      this.approvalDialog = {
        show: true,
        requestId: obj.requestId,
        toolName: obj.tool,
        toolArgs: typeof obj.args === 'string' ? obj.args : JSON.stringify(obj.args, null, 2),
        thought: obj.thought || '',
        riskLevel, riskLabel,
        processing: false,
        remaining: 30,
        timerId: null,
      }
      this.approvalDialog.timerId = setInterval(() => {
        if (this.approvalDialog.remaining <= 1) {
          this.handleApproval(false)
        } else {
          this.approvalDialog.remaining--
        }
      }, 1000)
    },
    handleApproval(approved) {
      if (this.approvalDialog.processing) return
      this.approvalDialog.processing = true
      if (this.approvalDialog.timerId) {
        clearInterval(this.approvalDialog.timerId)
        this.approvalDialog.timerId = null
      }
      submitApproval(this.approvalDialog.requestId, approved)
      this.messages.push({
        role: 'system',
        content: approved ? '已批准 ' + this.approvalDialog.toolName : '已拒绝 ' + this.approvalDialog.toolName,
      })
      this.approvalDialog.show = false
      this.approvalDialog.processing = false
    },
    showAskDialog(data) {
      this.askDialog = {
        askId: data.askId,
        question: data.question,
        options: Array.isArray(data.options) ? data.options : [],
        multi: !!(data.multi === true || data.multi === 'true' || data.multi === 1),
      }
      const opts = this.askDialog.options
      const multiHint = this.askDialog.multi ? '（可多选，用顿号分隔）' : ''
      const optHint = opts.length
        ? `\n\n选项${multiHint}：\n${opts.map((o, i) => `${i + 1}. ${o}`).join('\n')}\n\n也可直接填写自己的回答`
        : ''
      this.$prompt((data.question || '请回答') + optHint, 'Agent 需要你回答', {
        confirmButtonText: '发送',
        cancelButtonText: '取消',
        inputType: 'textarea',
        inputPlaceholder: opts.length ? '点选意向请填写选项原文，或多个选项用顿号分隔…' : '请输入你的回答...',
        closeOnClickModal: false,
        distinguishCancelAndClose: true,
      }).then(({ value }) => {
        this.submitAnswer(data.askId, value)
      }).catch(() => {
        // 用户取消 → 提交空回答让 Agent 继续
        this.submitAnswer(data.askId, '')
      })
    },
    submitAnswer(askId, answer) {
      this.askDialog = null
      apiFetch('/api/answer', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ askId, answer: answer || '用户取消了回答' }),
      }).catch(err => {
        console.error('提交回答失败:', err)
      })
    },
    async loadMarket() {
      try {
        const [marketData, createdData, hiredData, adminAgents] = await Promise.all([
          getMarketplace(),
          getCustomEmployees(),
          getHiredEmployees(),
          fetchAdminAgents(),
        ])
        this.marketBuiltin = (marketData || []).map(item => this.mapMarketplaceItem(item))
        this.myCreatedEmployees = (createdData || []).map(item => mapCreatedEmployeeItem(item))
        this.hiredEmployees = (hiredData || []).map(item => this.mapMarketplaceItem(item))
        // 兼容仍引用 marketplace 的逻辑
        this.marketplace = [...this.marketBuiltin, ...this.myCreatedEmployees]
        const statusMap = {}
        this.builtinAgentCatalog = (adminAgents || []).map((a) => {
          statusMap[a.agentCode] = a.status
          return toAgentDisplayOption({
            code: a.agentCode,
            name: a.agentName,
            desc: a.description,
            status: a.status,
          })
        })
        this.systemAgentStatuses = statusMap
        const availableCodes = this.hiredEmployees.map((e) => e.code).filter(Boolean)
        if (!availableCodes.includes(this.currentSkill)) {
          this.currentSkill = restoreHomeSelectedAgent(availableCodes)
        }
      } catch (e) {
        console.error('加载员工市场失败:', e)
      }
    },
    /** 首页挂载时加载员工列表并驱动 AgentStrip 骨架屏 */
    bootstrapAgents() {
      this.agentsLoading = true
      return this.loadMarket()
        .catch(() => {})
        .finally(() => {
          this.agentsLoading = false
        })
    },
    loadSkillMarket() {
      getSkillMarket().then(list => {
        const data = Array.isArray(list) ? list : []
        this.skillMarket = data.map(s => ({ ...s, status: s.status || 'active' }))
      }).catch(() => {
        this.skillMarket = []
      })
    },
    loadMcpServers() {
      getMcpServers().then(data => {
        this.mcpServers = data || []
        this.mcpToolCount = this.selectedMcpServers.length
        this.mcpListInitialized = true
        // 启停变更后刷新 @MCP 缓存
        invalidateMentionCaches()
      }).catch(() => {
        this.mcpListInitialized = true
      })
    },
    onMcpToggleEnabled(srv) {
      const enabled = (srv.enabled !== false && srv.enabled !== 0) ? 0 : 1
      apiFetch('/api/mcp/update', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ server_name: srv.name || srv.id, enabled }),
      })
        .then(async (resp) => {
          const result = await resp.json()
          if (isAjaxSuccess(result)) {
            this.$message.success(enabled ? '已启用' : '已停用')
            this.loadMcpServers()
          } else {
            this.$message.error(getAjaxError(result, '操作失败'))
          }
        })
        .catch((e) => this.$message.error('操作失败: ' + (e.message || '')))
    },
    onMcpDelete(srv) {
      apiFetch('/api/mcp/remove', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ server_name: srv.name || srv.id }) })
        .then(() => { this.loadMcpServers(); this.$message.success('已删除: ' + (srv.name || srv.id)) })
        .catch(() => {})
    },
    handleMcpManage(srv) {
      this.mcpEditingServer = srv || null
      this.mcpDialogVisible = true
    },
    startSkillCreationChat() {
      this.currentSkill = 'skill-creator'
      this.activeNav = 'home'
      this.goChatHome()
    },
    handleImportSkill() {
      const input = document.createElement('input')
      input.type = 'file'
      input.accept = '.zip,.md'
      input.onchange = (e) => {
        const file = e.target.files[0]
        if (!file) return
        importSkillFile(file)
          .then(name => {
            this.$message.success('技能导入成功: ' + (name || ''))
            this.loadSkillMarket()
          })
          .catch(err => this.$message.error('导入失败: ' + (err.message || '未知错误')))
      }
      input.click()
    },
  },
}
</script>

<style>
/* ── 全局重置 ── */
* { margin: 0; padding: 0; box-sizing: border-box; }
body {
  font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, 'Helvetica Neue', Arial, sans-serif;
  background: #f5f5f7;
  height: 100vh;
  overflow: hidden;
  -webkit-font-smoothing: antialiased;
  color: #1a1a2e;
}

/* ── 工作台首页（AgentsPage） ── */
.agents-home {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
}
.agents-home-body {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px 32px 48px;
}

/* ── 聊天视图 ── */
.chat-view {
  height: 100%;
  background: #fff;
  border-radius: 12px;
}

.chat-shell {
  height: 100%;
  display: flex;
  flex-direction: column;
  position: relative;
}
.chat-shell.is-empty {
  justify-content: center;
}

.chat-hero {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 40px 24px 0;
  text-align: center;
}
.chat-shell.is-empty .chat-hero {
  flex: 0;
  padding: 0 24px 28px;
}
/* ── 对话首页空状态（参考工作区首页：标语 → 员工条 → 输入卡片） ── */
.chat-home-empty {
  width: 100%;
  max-width: 960px;
  margin: 0 auto;
  display: flex;
  flex-direction: column;
  align-items: stretch;
  gap: 20px;
}
.chat-home-hero {
  text-align: center;
  padding: 0 16px;
}
.hero-sub {
  font-family: 'Poppins', sans-serif;
  font-size: 24px;
  font-weight: 300;
  color: #999;
  margin: 0 0 12px;
}
.hero-title {
  font-family: 'Poppins', sans-serif;
  font-size: 48px;
  font-weight: 300;
  font-style: normal;
  color: #999;
  line-height: 1.2;
  margin: 0;
}
.chat-home-agents {
  margin: 4px 0 0;
  justify-content: center;
}
.chat-home-agents .strip-track {
  justify-content: center;
}
.composer-panel {
  width: 100%;
  border: 1px solid #e5e5ea;
  border-radius: 16px;
  background: #fff;
  padding: 8px;
  box-shadow:
    0 0 1px rgba(0, 0, 0, 0.06),
    0 4px 24px rgba(0, 0, 0, 0.04);
}
.composer-panel .magic-input-layout.composer-editor {
  border: none;
  border-radius: 12px;
  box-shadow: none;
  overflow: visible;
  min-height: auto;
}
.composer-panel .magic-input-layout.composer-editor .input-main {
  flex: 0 1 auto;
}
.composer-panel .magic-input-layout.composer-editor:hover,
.composer-panel .magic-input-layout.composer-editor:focus-within {
  border: none;
  box-shadow: none;
}
.scene-config-area {
  width: 100%;
  padding: 8px 0 40px;
  transition: min-height 0.2s ease;
}
.composer-bottom-bar {
  margin-top: 8px;
}
.composer-bottom-bar:empty {
  display: none;
}
.chat-composer-shell {
  width: 100%;
  max-width: 860px;
  height: 100%;
  max-height: 100%;
  margin: 0 auto;
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 8px 24px 12px;
  box-sizing: border-box;
  overflow: hidden;
  min-height: 0;
}
.chat-composer-shell .agent-strip {
  flex-shrink: 0;
  margin-bottom: 0;
}
.chat-composer-shell .magic-input-layout {
  flex: 1;
  min-height: 0;
  width: 100%;
}

.message-list {
  flex: 1;
  overflow-y: auto;
  padding: 24px 0 16px;
}
.message-inner {
  max-width: 760px;
  margin: 0 auto;
  padding: 0 24px;
}

.chat-composer {
  flex-shrink: 0;
  width: 100%;
  max-width: 760px;
  margin: 0 auto;
  padding: 0 24px 28px;
}
.chat-shell.is-empty .chat-composer {
  padding-bottom: 0;
}

/* ── 加载指示器 ── */
.loading-indicator {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 24px;
  gap: 12px;
  color: #999;
  font-size: 14px;
}
.loading-dots { display: flex; gap: 6px; }
.loading-dots span {
  width: 8px; height: 8px; border-radius: 50%;
  background: #7c5cfc;
  animation: bounce 1.4s ease-in-out infinite;
}
.loading-dots span:nth-child(2) { animation-delay: 0.16s; }
.loading-dots span:nth-child(3) { animation-delay: 0.32s; }
@keyframes bounce {
  0%, 80%, 100% { transform: scale(0); }
  40% { transform: scale(1); }
}

/* ── React 执行过程面板 ── */
.react-progress-panel {
  max-width: 760px;
  margin: 0 auto;
  padding: 10px 24px;
  border-top: 1px solid #f0f0f0;
  background: #fafbfc;
  font-size: 12px;
}
.react-panel-header {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 4px 0 8px;
  color: #555;
  font-weight: 500;
}
.react-panel-dot {
  width: 8px; height: 8px;
  border-radius: 50%;
  background: #7c5cfc;
  animation: pulse-dot 1.2s ease-in-out infinite;
}
@keyframes pulse-dot {
  0%, 100% { opacity: 1; transform: scale(1); }
  50% { opacity: 0.4; transform: scale(0.6); }
}
.react-panel-count {
  color: #aaa;
  font-weight: 400;
}
.react-panel-steps {
  display: flex;
  flex-direction: column;
  gap: 2px;
  max-height: 200px;
  overflow-y: auto;
}
.react-step-item {
  display: flex;
  align-items: baseline;
  gap: 6px;
  color: #777;
  line-height: 1.5;
}
.react-step-marker {
  flex-shrink: 0;
  width: 5px; height: 5px;
  margin-top: 5px;
  border-radius: 50%;
  background: #d0d0d0;
}
.react-step-text {
  word-break: break-all;
}
</style>
<style>
/deep/.el-message-box__textarea textarea {
  min-height: 200px !important;
}
</style>
