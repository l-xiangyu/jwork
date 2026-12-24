/**
 * Conversation Store — 对话状态管理
 * 1:1 对齐原版 stores/chatNew/conversation/index.ts (640行)
 *
 * 核心状态：
 *   - conversations: Record<id, Conversation> — 所有对话的映射表
 *   - currentConversation: Conversation|undefined — 当前选中对话
 *   - topicOpen, settingOpen — 面板开关
 *
 * 核心方法：
 *   - addNewConversation / setConversations / initConversations
 *   - setCurrentConversation / switchConversation
 *   - updateTopStatus / updateConversationDisturbStatus
 *   - calcSidebarConversations — 计算侧边栏分组
 *   - sortConversations — 排序逻辑
 *   - addConversationDots / reduceConversationDots / resetConversationDots
 *   - removeConversation / removeConversations
 */

import Conversation from '@/models/chat/conversation'
import { getConversationGroupKey, isAiConversation } from '@/utils/chat'
import { ConversationGroupKey, ConversationStatus } from '@/constants/chat'

export default {
  namespaced: true,

  state: () => ({
    /** @type {Record<string, Conversation>} 所有对话 */
    conversations: {},
    /** @type {Conversation|undefined} 当前对话 */
    currentConversation: undefined,
    /** @type {Conversation|undefined} 当前AI助理对话(JAI页面) */
    currentAssistantConversation: undefined,
    /** @type {Array} 会话任务列表 */
    conversationTaskList: [],
    /** @type {boolean} 话题面板打开 */
    topicOpen: false,
    /** @type {boolean} 设置面板打开 */
    settingOpen: false,
    /** @type {boolean} 正在输入 */
    receiveInputting: false,
    /** @type {string} 选中文本 */
    selectText: '',
  }),

  getters: {
    /** 对话总数 */
    conversationCount: (state) => Object.keys(state.conversations).length,

    /** 是否有对话 */
    hasConversations: (state) => Object.keys(state.conversations).length > 0,

    /** 获取当前对话最后一条消息 */
    currentConversationLastMessage: (state) => {
      const conv = state.currentConversation
      if (!conv) return null
      return conv.last_receive_message
    },

    /** 当前对话是否是AI对话 */
    isCurrentAiConversation: (state) => {
      return (state.currentConversation && state.currentConversation.isAiConversation) || false
    },

    /** 当前对话是否是群聊 */
    isCurrentGroupConversation: (state) => {
      return (state.currentConversation && state.currentConversation.isGroupConversation) || false
    },
  },

  mutations: {
    SET_CURRENT_CONVERSATION(state, conversation) {
      state.currentConversation = conversation
      if ((conversation && conversation.isAiConversation)) {
        state.currentAssistantConversation = conversation
      }
      state.topicOpen = (conversation && conversation.topic_default_open) || false
      state.settingOpen = false
    },

    SET_CONVERSATIONS(state, conversations) {
      // conversations is an array of Conversation instances
      const map = {}
      conversations.forEach((c) => {
        map[c.id] = c
      })
      state.conversations = map
    },

    ADD_CONVERSATION(state, conversation) {
      state.conversations = { ...state.conversations, [conversation.id]: conversation }
    },

    REMOVE_CONVERSATION(state, id) {
      if ((state.currentConversation && state.currentConversation.id) === id) {
        state.currentConversation = undefined
        state.receiveInputting = false
      }
      const { [id]: removed, ...rest } = state.conversations
      state.conversations = rest
    },

    UPDATE_CONVERSATION(state, { id, data }) {
      const conv = state.conversations[id]
      if (conv) {
        Object.assign(conv, data)
      }
    },

    SET_TOPIC_OPEN(state, open) {
      state.topicOpen = open
    },

    TOGGLE_SETTING_OPEN(state) {
      state.settingOpen = !state.settingOpen
    },

    SET_SETTING_OPEN(state, open) {
      state.settingOpen = open
    },

    SET_CONVERSATION_TASK_LIST(state, items) {
      state.conversationTaskList = items
    },

    SET_SELECT_TEXT(state, text) {
      state.selectText = text
    },

    RESET(state) {
      state.conversations = {}
      state.currentConversation = undefined
      state.currentAssistantConversation = undefined
      state.conversationTaskList = []
      state.topicOpen = false
      state.settingOpen = false
      state.receiveInputting = false
      state.selectText = ''
    },
  },

  actions: {
    // ============ 对话管理 ============

    /**
     * 添加新对话
     * 对齐原版 addNewConversation
     */
    addNewConversation({ commit, dispatch }, conversationData) {
      const c = new Conversation(conversationData)
      commit('ADD_CONVERSATION', c)

      let menuKey = getConversationGroupKey(c)
      if (c.is_top) {
        menuKey = ConversationGroupKey.Top
      }

      if (conversationData.status === ConversationStatus.Normal) {
        dispatch('conversationSidebar/addConversationToGroup',
          { groupKey: menuKey, conversationId: c.id },
          { root: true }
        )
      }

      return c
    },

    /**
     * 设置当前对话
     * 对齐原版 setCurrentConversation
     */
    setCurrentConversation({ commit }, conversation) {
      commit('SET_CURRENT_CONVERSATION', conversation)
    },

    /**
     * 切换设置面板
     * 对齐原版 toggleSettingOpen
     */
    toggleSettingOpen({ commit }) {
      commit('TOGGLE_SETTING_OPEN')
    },

    /**
     * 设置对话列表
     * 对齐原版 setConversations
     */
    setConversations({ commit }, conversations) {
      commit('SET_CONVERSATIONS', conversations)
    },

    /**
     * 更新置顶状态
     * 对齐原版 updateTopStatus
     */
    updateTopStatus({ state, dispatch }, { conversationId, isTop }) {
      const conversation = state.conversations[conversationId]
      if (!conversation) return

      const conversationGroupKey = conversation.isGroupConversation
        ? ConversationGroupKey.Group
        : ConversationGroupKey.Single

      const oldGroupKey = isTop ? conversationGroupKey : ConversationGroupKey.Top
      const newGroupKey = isTop ? ConversationGroupKey.Top : conversationGroupKey

      // 从旧分组中移除
      dispatch('conversationSidebar/removeConversationFromGroup',
        { groupKey: oldGroupKey, conversationId },
        { root: true }
      )

      // 添加到新分组
      dispatch('conversationSidebar/addConversationToGroup',
        { groupKey: newGroupKey, conversationId },
        { root: true }
      )

      const actualGroupKey = getConversationGroupKey(conversation)
      if (isTop) {
        dispatch('conversationSidebar/moveConversationFirst',
          { conversationId, groupKey: actualGroupKey },
          { root: true }
        )
      } else {
        dispatch('conversationSidebar/moveAfterTopConversations',
          { conversationId, groupKey: actualGroupKey },
          { root: true }
        )
      }

      conversation.is_top = isTop
    },

    /**
     * 更新免打扰状态
     * 对齐原版 updateConversationDisturbStatus
     */
    updateConversationDisturbStatus({ state }, { conversationId, isNotDisturb }) {
      const conversation = state.conversations[conversationId]
      if (!conversation) return
      conversation.setNotDisturb(isNotDisturb)
    },

    /**
     * 更新对话状态
     * 对齐原版 updateConversationStatus
     */
    updateConversationStatus({ state }, { conversationId, status }) {
      const conversation = state.conversations[conversationId]
      if (!conversation) return
      conversation.setStatus(status)
    },

    /**
     * 更新话题默认打开
     * 对齐原版 updateConversationTopicDefaultOpen
     */
    updateConversationTopicDefaultOpen({ state, commit }, { conversationId, open }) {
      const conversation = state.conversations[conversationId]
      if (!conversation) return
      conversation.setTopicDefaultOpen(open)
    },

    /**
     * 更新当前话题ID
     * 对齐原版 updateConversationCurrentTopicId
     */
    updateConversationCurrentTopicId({ state }, { conversationId, topicId }) {
      const conversation = state.conversations[conversationId]
      if (!conversation) return
      if ((state.currentConversation && state.currentConversation.id) === conversationId) {
        state.currentConversation.setCurrentTopicId(topicId)
      }
      conversation.setCurrentTopicId(topicId)
    },

    /**
     * 更新项目显示标题
     * 对齐原版 updateProjectName / projectService.renameProject 乐观更新
     */
    updateConversationTitle({ state }, { conversationId, title, aiNamed }) {
      const conversation = state.conversations[conversationId]
      if (!conversation) return
      const extra = conversation.extra ? { ...conversation.extra, title } : { title }
      if (aiNamed) extra.aiNamed = true
      conversation.extra = extra
      if ((state.currentConversation && state.currentConversation.id) === conversationId) {
        state.currentConversation.extra = extra
      }
    },

    /**
     * 更新对话关联的 AI 员工 code（项目 agentSkill）
     */
    updateConversationAgentCode({ state }, { conversationId, agentCode }) {
      const conversation = state.conversations[conversationId]
      if (!conversation) return
      const code = agentCode || ''
      conversation.receive_id = code
      const extra = conversation.extra
        ? { ...conversation.extra, agentCode: code }
        : { agentCode: code }
      conversation.extra = extra
      if ((state.currentConversation && state.currentConversation.id) === conversationId) {
        state.currentConversation.receive_id = code
        state.currentConversation.extra = extra
      }
    },

    /**
     * 同步对话项目元数据（agentCode / projectFolder / title / workspace）
     */
    updateConversationProjectMeta(
      { state },
      { conversationId, agentCode, projectName, title, workspace },
    ) {
      const conversation = state.conversations[conversationId]
      if (!conversation) return
      const code = agentCode || (conversation.extra && conversation.extra.agentCode) || ''
      conversation.receive_id = code
      const extra = {
        ...(conversation.extra || {}),
        agentCode: code,
      }
      if (projectName) extra.projectName = projectName
      if (title) extra.title = title
      if (workspace) extra.workspace = workspace
      conversation.extra = extra
      if ((state.currentConversation && state.currentConversation.id) === conversationId) {
        state.currentConversation.receive_id = code
        state.currentConversation.extra = extra
      }
    },

    /**
     * 更新最后一条消息
     * 对齐原版 updateConversationLastMessage
     */
    updateConversationLastMessage({ state }, { conversationId, message }) {
      const conversation = state.conversations[conversationId]
      if (!conversation) return
      conversation.setLastReceiveMessageAndLastReceiveTime(message)
    },

    /**
     * 初始化对话列表
     * 对齐原版 initConversations
     */
    initConversations({ state, dispatch }, conversations) {
      conversations.forEach((conversation) => {
        state.conversations[conversation.id] = new Conversation(conversation)
      })

      const result = dispatch('calcSidebarConversations', {
        ids: Object.keys(state.conversations),
        conversations: state.conversations,
      })

      // 更新侧边栏分组
      Object.entries(result).forEach(([key, value]) => {
        dispatch('conversationSidebar/updateConversationSiderbarGroups',
          { groupKey: key, ids: value },
          { root: true }
        )
      })
    },

    // ============ 排序与会话组计算 ============

    /**
     * 排序对话
     * 对齐原版 sortConversations
     */
    sortConversations({ state }, { convA, convB }) {
      // 置顶对话排在最前面
      if (convA.is_top && !convB.is_top) return -1
      if (!convA.is_top && convB.is_top) return 1

      // 没有消息的排在最后
      if (!convA.last_receive_message && !convB.last_receive_message) return 0
      if (!convA.last_receive_message) return 1
      if (!convB.last_receive_message) return -1

      // 按最后消息时间排序
      return convB.last_receive_message.time - convA.last_receive_message.time
    },

    /**
     * 计算侧边栏对话分组
     * 对齐原版 calcSidebarConversations
     */
    calcSidebarConversations({ dispatch }, { ids, conversations }) {
      const top = new Set()

      // 按类型分组
      const groups = {
        [ConversationGroupKey.User]: [],
        [ConversationGroupKey.AI]: [],
        [ConversationGroupKey.Group]: [],
        [ConversationGroupKey.Other]: [],
      }

      ids.forEach((id) => {
        const conv = conversations[id]
        if (!conv) return
        if (conv.is_top) top.add(id)
        const key = getConversationGroupKey(conv)
        if (groups[key]) {
          groups[key].push(id)
        } else {
          groups[ConversationGroupKey.Other].push(id)
        }
      })

      // 合并单人对话（排除置顶）
      const singleConversations = [
        ...groups[ConversationGroupKey.User],
        ...groups[ConversationGroupKey.AI],
      ].filter((id) => !top.has(id))

      // 排序各组
      const sortFn = (a, b) => dispatch('sortConversations', {
        convA: conversations[a],
        convB: conversations[b],
      })

      return {
        [ConversationGroupKey.Top]: Array.from(top).sort(sortFn),
        [ConversationGroupKey.Single]: singleConversations.sort(sortFn),
        [ConversationGroupKey.User]: groups[ConversationGroupKey.User].sort(sortFn),
        [ConversationGroupKey.AI]: groups[ConversationGroupKey.AI].sort(sortFn),
        [ConversationGroupKey.Group]: groups[ConversationGroupKey.Group].sort(sortFn),
        [ConversationGroupKey.Other]: groups[ConversationGroupKey.Other].sort(sortFn),
      }
    },

    // ============ 移除对话 ============

    /**
     * 移除单个对话
     * 对齐原版 removeConversation
     */
    removeConversation({ state, commit, dispatch }, id) {
      if (!id) return undefined
      const conversation = state.conversations[id]
      if (!conversation) return undefined

      let menuKey = getConversationGroupKey(conversation)
      if (conversation.is_top) {
        menuKey = ConversationGroupKey.Top
      }

      const nextId = dispatch('conversationSidebar/removeConversationFromGroup',
        { groupKey: menuKey, conversationId: id },
        { root: true }
      )

      commit('REMOVE_CONVERSATION', id)
      return nextId
    },

    /**
     * 批量移除对话
     * 对齐原版 removeConversations
     */
    removeConversations({ dispatch }, ids) {
      ids.forEach((id) => dispatch('removeConversation', id))
    },

    // ============ 红点管理 ============

    /**
     * 增加对话红点
     * 对齐原版 addConversationDots
     */
    addConversationDots({ state }, { conversationId, dots = 1 }) {
      const conversation = state.conversations[conversationId]
      if (!conversation) return
      conversation.addUnreadDots(dots)
    },

    /**
     * 减少对话红点
     * 对齐原版 reduceConversationDots
     */
    reduceConversationDots({ state }, { conversationId, dots = 1 }) {
      const conversation = state.conversations[conversationId]
      if (!conversation) return
      conversation.reduceUnreadDots(dots)
    },

    /**
     * 重置对话红点
     * 对齐原版 resetConversationDots
     */
    resetConversationDots({ state }, conversationId) {
      const conversation = state.conversations[conversationId]
      if (!conversation) return
      conversation.resetUnreadDots()
    },

    /**
     * 增加话题未读数量
     * 对齐原版 addTopicUnreadDots
     */
    addTopicUnreadDots({ state }, { conversationId, topicId, dots = 1 }) {
      const conversation = state.conversations[conversationId]
      if (!conversation) return
      conversation.addTopicUnreadDots(topicId, dots)
    },

    /**
     * 减少话题未读数量
     * 对齐原版 reduceTopicUnreadDots
     */
    reduceTopicUnreadDots({ state }, { conversationId, topicId, dots = 1 }) {
      const conversation = state.conversations[conversationId]
      if (!conversation) return
      conversation.reduceTopicUnreadDots(topicId, dots)
    },

    // ============ 其他 ============

    /**
     * 更新对话输入状态
     * 对齐原版 updateConversationReceiveInputting
     */
    updateConversationReceiveInputting({ state }, { conversationId, topicId, status: inputting }) {
      const conversation = state.conversations[conversationId]
      if (!conversation) return
      conversation.setReceiveInputting(topicId, inputting)
    },

    /**
     * 移动对话到分组顶部
     * 对齐原版 moveConversationToGroupTop
     */
    moveConversationToGroupTop({ dispatch }, { groupKey, conversationId }) {
      dispatch('conversationSidebar/moveConversationFirst',
        { conversationId, groupKey },
        { root: true }
      )
    },

    /**
     * 跨组移动对话
     * 对齐原版 moveConversationBetweenGroups
     */
    moveConversationBetweenGroups({ dispatch }, { fromGroupKey, toGroupKey, conversationId }) {
      dispatch('conversationSidebar/removeConversationFromGroup',
        { groupKey: fromGroupKey, conversationId },
        { root: true }
      )
      dispatch('conversationSidebar/addConversationToGroup',
        { groupKey: toGroupKey, conversationId },
        { root: true }
      )
    },

    /**
     * 更新对话列表（从远程数据）
     * 对齐原版 updateConversations
     */
    updateConversations({ state }, filteredConversationList) {
      filteredConversationList.forEach((conversationData) => {
        if (state.conversations[conversationData.id]) {
          state.conversations[conversationData.id].updateFromRemote(conversationData)
        } else {
          state.conversations[conversationData.id] = new Conversation(conversationData)
        }
      })
    },

    /**
     * 替换对话列表（从远程数据，保留本地状态）
     * 对齐原版 replaceConversations
     */
    replaceConversations({ state }, filteredConversationList) {
      const newMap = {}
      filteredConversationList.forEach((conversationData) => {
        const existing = state.conversations[conversationData.id]
        newMap[conversationData.id] = new Conversation({
          ...(existing ? existing.toObject() : {}),
          ...conversationData,
        })
      })
      state.conversations = newMap
    },

    /**
     * 重置所有状态
     * 对齐原版 reset
     */
    reset({ commit }) {
      commit('RESET')
    },
  },
}
