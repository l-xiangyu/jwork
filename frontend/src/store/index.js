import Vue from 'vue'
import Vuex from 'vuex'
import { getMarketplace, getSkillMarket, getMcpServers, getApprovalHistory } from '@/api/agent'
import conversation from './modules/conversation'
import conversationSidebar from './modules/conversationSidebar'
import chatMenu from './modules/chatMenu'
import editor from './modules/editor'
import editorDraft from './modules/editorDraft'
import reply from './modules/reply'
import edit from './modules/edit'
import chat from './modules/chat'
import message from './modules/message'
import topic from './modules/topic'
import filePreview from './modules/filePreview'
import groupSeenPanel from './modules/groupSeenPanel'
import workspace from './modules/workspace'

Vue.use(Vuex)

export default new Vuex.Store({
  modules: {
    conversation,
    conversationSidebar,
    chatMenu,
    chat,
    message,
    editor,
    editorDraft,
    reply,
    edit,
    topic,
    filePreview,
    groupSeenPanel,
    workspace,
  },
  state: {
    // 对话相关
    messages: [],
    loading: false,
    currentSkill: '',

    // 市场
    marketplace: [
      { code: 'inventory', icon: 'inventory', name: '库存管理员', desc: '查库存 发邮件通知', installed: true },
      { code: 'data', icon: 'data', name: '数据分析师', desc: '查订单 计算分析', installed: true }
    ],
    skillMarket: [],
    mcpServers: [],

    // 审批
    approvalDialog: {
      show: false,
      requestId: '',
      toolName: '',
      toolArgs: '',
      thought: '',
      riskLevel: 'medium',
      riskLabel: '中风险',
      processing: false,
      remaining: 30,
      timerId: null
    },

    // WebSocket 连接状态
    wsConnecting: false,
    wsReadyState: 3, // CLOSED

    // 信息
    historyInfo: { messages: 0, tokens: 0 },
    budgetInfo: { spent: 0, budget: 5 },
  },
  mutations: {
    SET_MESSAGES(state, messages) { state.messages = messages },
    ADD_MESSAGE(state, msg) { state.messages.push(msg) },
    SET_LOADING(state, v) { state.loading = v },
    SET_SKILL(state, v) { state.currentSkill = v },
    SET_MARKETPLACE(state, list) { state.marketplace = list },
    SET_SKILL_MARKET(state, list) { state.skillMarket = list },
    SET_MCP_SERVERS(state, list) { state.mcpServers = list },
    SET_HISTORY_INFO(state, v) { state.historyInfo = v },
    SET_BUDGET_INFO(state, v) { state.budgetInfo = v },
    SET_APPROVAL_DIALOG(state, v) { state.approvalDialog = { ...state.approvalDialog, ...v } },
    SET_WS_CONNECTING(state, v) { state.wsConnecting = v },
    SET_WS_READY_STATE(state, v) { state.wsReadyState = v },
  },
  actions: {
    loadMarketplace({ commit }) {
      getMarketplace().then(data => {
        const list = Array.isArray(data) ? data : []
        list.forEach(item => {
          const existing = this.state.marketplace.find(e => e.code === item.code)
          if (!existing) {
            commit('SET_MARKETPLACE', [...this.state.marketplace, { ...item, installed: false }])
          }
        })
      })
    },
    loadSkillMarket({ commit }) {
      getSkillMarket().then(list => {
        commit('SET_SKILL_MARKET', Array.isArray(list) ? list : [])
      })
    },
    loadMcpServers({ commit }) {
      getMcpServers().then(data => commit('SET_MCP_SERVERS', data))
    },
  }
})
