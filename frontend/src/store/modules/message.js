/**
 * Message Store — 消息状态管理
 * 1:1 对齐原版 stores/chatNew/message/index.ts (311行, MobX → Vuex)
 *
 * 核心状态：
 *   - messages: FullMessage[]          — 消息队列 (oldest → newest)
 *   - conversationId / topicId         — 当前过滤键
 *   - sendStatusMap / seenStatusMap    — 消息发送/已读状态
 *   - lastSeqId / firstSeqId           — 分页游标
 *   - isLastMessageStreaming           — 最后一条消息是否正在流式输出
 *
 * 消息身份：temp_id (本地) → message_id (服务端分配)
 * 消息按时间顺序排列（老消息在前），历史消息 unshift 到头部
 */

import Vue from 'vue'

/** 提取消息时间戳（秒），用于 chronological 排序 */
function getMessageTime(message) {
  if (!message) return 0
  if (message.send_time) return Number(message.send_time)
  if (message.createdAt) {
    var t = Number(message.createdAt)
    return t > 1e12 ? Math.floor(t / 1000) : t
  }
  return 0
}

/** 按时间升序排列（老消息在前），相同时间时用户消息优先 */
function sortMessagesChronologically(messages) {
  return messages.slice().sort(function (a, b) {
    var ta = getMessageTime(a)
    var tb = getMessageTime(b)
    if (ta !== tb) return ta - tb
    var aSelf = a.is_self ? 0 : 1
    var bSelf = b.is_self ? 0 : 1
    return aSelf - bSelf
  })
}

/** 消息发送状态 (对齐原版 SendStatus) */
export const SendStatus = Object.freeze({
  Pending: 1,
  Success: 2,
  Failed: 3,
})

/** 消息已读状态 (对齐原版 ConversationMessageStatus) */
export const ConversationMessageStatus = Object.freeze({
  Unread: 'unread',
  Read: 'read',
  Seen: 'seen',
  Revoked: 'revoked',
})

export default {
  namespaced: true,

  state: () => ({
    /** @type {string} 当前对话 ID */
    conversationId: '',

    /** @type {string} 当前话题 ID */
    topicId: '',

    /** @type {Array} 消息队列 (oldest → newest) */
    messages: [],

    /** @type {Map<string, string>} 临时消息 ID → 真实消息 ID */
    messageIdMap: {},

    /** @type {boolean} 是否还有更多历史消息 */
    hasMoreHistoryMessage: true,

    /** @type {Object<string, string>} 消息已读状态映射 */
    seenStatusMap: {},

    /** @type {Object<string, number>} 消息发送状态映射 */
    sendStatusMap: {},

    /** @type {string} 最新一条消息的 seq_id */
    lastSeqId: '',

    /** @type {string} 最早一条消息的 seq_id */
    firstSeqId: '',

    /** @type {number} 当前页 */
    page: 1,

    /** @type {number} 每页大小 */
    pageSize: 10,

    /** @type {number} 总页数 */
    totalPages: 1,

    /** @type {string|null} 需要滚动定位的消息 ID */
    focusMessageId: null,

    /** @type {boolean} 当前会话最后一条消息是否正在流式输出 */
    isLastMessageStreaming: false,
  }),

  getters: {
    /** 最后一条消息 */
    lastMessage: (state) => {
      if (state.messages.length) {
        return state.messages[state.messages.length - 1]
      }
      return null
    },

    /** 消息总数 */
    messageCount: (state) => state.messages.length,

    /** 是否为空 */
    isEmpty: (state) => state.messages.length === 0,

    /** 获取当前对话最后一条消息 */
    currentConversationLastMessage: (state, getters) => {
      return getters.lastMessage
    },
  },

  mutations: {
    /**
     * 重置所有状态
     * 对齐原版 reset()
     */
    RESET(state) {
      state.conversationId = ''
      state.topicId = ''
      state.messages = []
      state.hasMoreHistoryMessage = true
      state.lastSeqId = ''
      state.firstSeqId = ''
      state.sendStatusMap = {}
      state.seenStatusMap = {}
      state.messageIdMap = {}
      state.page = 1
      state.totalPages = 1
      state.focusMessageId = null
      state.isLastMessageStreaming = false
    },

    /**
     * 设置消息列表 (初始化)
     * 对齐原版 setMessages(conversationId, topicId, messages)
     * @param {Object} payload - { conversationId, topicId, messages }
     */
    SET_MESSAGES(state, { conversationId, topicId, messages }) {
      state.conversationId = conversationId
      state.topicId = topicId
      state.messages = []
      state.hasMoreHistoryMessage = true
      state.lastSeqId = ''
      state.firstSeqId = ''
      state.sendStatusMap = {}
      state.seenStatusMap = {}
      state.messageIdMap = {}
      state.page = 1

      if (messages && messages.length) {
        messages.forEach((message) => {
          const id = message.message_id || message.temp_id
          if (id) {
            Vue.set(state.sendStatusMap, id, message.send_status)
            Vue.set(state.seenStatusMap, id, message.seen_status)
          }
        })

        // 确保消息按时间顺序排列，老消息在前（兼容 API 倒序与本地正序两种输入）
        state.messages = sortMessagesChronologically(messages)
        const lastMsg = state.messages[state.messages.length - 1]
        state.lastSeqId = (lastMsg && lastMsg.seq_id) || ''
        const firstMsg = state.messages[0]
        state.firstSeqId = (firstMsg && firstMsg.seq_id) || ''
      }
    },

    /**
     * 添加发送消息 (用户发出的消息)
     * 对齐原版 addSendMessage(message, send_status, seen_status)
     * 新消息添加到数组末尾
     */
    ADD_SEND_MESSAGE(state, { message, sendStatus = SendStatus.Pending, seenStatus = ConversationMessageStatus.Unread }) {
      state.messages.push(message)

      const id = message.message_id || message.temp_id || ''
      if (id) {
        Vue.set(state.sendStatusMap, id, sendStatus)
        Vue.set(state.seenStatusMap, id, seenStatus)
        if (message.message_id) {
          Vue.set(state.messageIdMap, message.temp_id || id, message.message_id)
        }
      }

      state.lastSeqId = message.seq_id || state.lastSeqId
      if (state.messages.length === 1) {
        state.firstSeqId = message.seq_id || ''
      }
    },

    /**
     * 添加接收消息 (AI 回复等)
     * 对齐原版 addReceivedMessage(message)
     */
    ADD_RECEIVED_MESSAGE(state, message) {
      // 如果消息已存在，则不添加
      if (message.message_id && state.messages.find((m) => m.message_id === message.message_id)) {
        return
      }

      // 如果 temp_id 匹配，替换本地消息
      const messageIndex = message.temp_id
        ? state.messages.findIndex((m) => m.temp_id === message.temp_id)
        : -1

      if (message.temp_id && messageIndex !== -1) {
        // 替换本地发送的消息
        Vue.set(state.messages, messageIndex, { ...message })
        if (message.temp_id) {
          Vue.set(state.seenStatusMap, message.temp_id, message.seen_status)
        }
        if (message.message_id) {
          Vue.set(state.seenStatusMap, message.message_id, message.seen_status)
        }
      } else {
        // 新消息添加到数组末尾
        state.messages.push(message)
      }

      state.lastSeqId = message.seq_id || state.lastSeqId
      if (state.messages.length === 1) {
        state.firstSeqId = message.seq_id || ''
      }
    },

    /**
     * 更新消息发送状态
     * 对齐原版 updateMessageSendStatus(id, status)
     */
    UPDATE_SEND_STATUS(state, { id, status }) {
      Vue.set(state.sendStatusMap, id, status)
    },

    /**
     * 更新消息 ID 映射 (temp_id → message_id)
     * 对齐原版 updateMessageId(tempId, messageId)
     */
    UPDATE_MESSAGE_ID(state, { tempId, messageId }) {
      Vue.set(state.messageIdMap, tempId, messageId)
      const message = state.messages.find((m) => m.temp_id === tempId)
      if (message) {
        message.message_id = messageId
      }
    },

    /**
     * 更新消息已读状态
     * 对齐原版 updateMessageSeenStatus(messageIdOrTempId, status)
     */
    UPDATE_SEEN_STATUS(state, { id, status }) {
      const message = state.messages.find(
        (m) => m.message_id === id || m.temp_id === id
      )
      if (message) {
        message.seen_status = status
      }
      Vue.set(state.seenStatusMap, id, status)
    },

    /**
     * 添加历史消息 (加载更早的消息)
     * 对齐原版 addMessages(messages)
     * 历史消息添加到数组开头
     */
    ADD_HISTORY_MESSAGES(state, messages) {
      if (!messages || !messages.length) return

      // 历史消息按时间顺序插入头部（需要 reverse 因为服务端返回的是 newest→oldest）
      state.messages.unshift(...messages.slice().reverse())

      messages.forEach((message) => {
        const id = message.message_id || ''
        if (id) {
          Vue.set(state.sendStatusMap, id, message.send_status)
          Vue.set(state.seenStatusMap, id, message.seen_status)
        }
      })

      const firstHistoryMsg = state.messages[0]
      state.firstSeqId = (firstHistoryMsg && firstHistoryMsg.seq_id) || ''
    },

    /**
     * 设置是否还有更多历史消息
     * 对齐原版 setHasMoreHistoryMessage(hasMore)
     */
    SET_HAS_MORE_HISTORY(state, hasMore) {
      state.hasMoreHistoryMessage = hasMore
    },

    /**
     * 设置分页配置
     * 对齐原版 setPageConfig(page, totalPages)
     */
    SET_PAGE_CONFIG(state, { page, totalPages }) {
      state.page = page
      state.totalPages = totalPages
    },

    /**
     * 标记消息为已撤回
     * 对齐原版 flagMessageRevoked(message_id)
     */
    FLAG_MESSAGE_REVOKED(state, messageId) {
      const message = state.messages.find((m) => m.message_id === messageId)
      if (message) {
        message.revoked = true
        if (message.message) {
          message.message.revoked = true
        }
      }
    },

    /**
     * 删除消息
     * 对齐原版 removeMessage(messageId)
     */
    REMOVE_MESSAGE(state, messageId) {
      state.messages = state.messages.filter((m) => m.message_id !== messageId)
    },

    /**
     * 更新消息 (替换或函数式更新)
     * 对齐原版 updateMessage(messageId, replace)
     */
    UPDATE_MESSAGE(state, { messageId, replace }) {
      const messageIndex = state.messages.findIndex((m) => m.message_id === messageId)
      if (messageIndex !== -1) {
        const updated = typeof replace === 'function'
          ? replace(state.messages[messageIndex])
          : replace
        Vue.set(state.messages, messageIndex, updated)
      }
    },

    /**
     * 更新消息未读数
     * 对齐原版 updateMessageUnreadCount(targetMessageId, unreadCount)
     */
    UPDATE_MESSAGE_UNREAD_COUNT(state, { messageId, unreadCount }) {
      const messageIndex = state.messages.findIndex((m) => m.message_id === messageId)
      if (messageIndex !== -1) {
        const message = state.messages[messageIndex]
        message.unread_count = unreadCount
        if (message.message) {
          message.message.unread_count = unreadCount
        }
        if (unreadCount === 0) {
          message.seen_status = ConversationMessageStatus.Read
          if (message.message) {
            message.message.status = ConversationMessageStatus.Read
          }
        }
      }
    },

    /**
     * 设置焦点消息 ID (滚动到指定消息)
     * 对齐原版 setFocusMessageId(messageId)
     */
    SET_FOCUS_MESSAGE_ID(state, messageId) {
      state.focusMessageId = messageId
    },

    /**
     * 重置焦点消息 ID
     * 对齐原版 resetFocusMessageId()
     */
    RESET_FOCUS_MESSAGE_ID(state) {
      state.focusMessageId = null
    },

    /**
     * 设置最后一条消息是否正在流式输出
     * 对齐原版 setIsLastMessageStreaming(isStreaming)
     */
    SET_IS_LAST_MESSAGE_STREAMING(state, isStreaming) {
      state.isLastMessageStreaming = isStreaming
    },

    /**
     * 设置当前对话 ID
     */
    SET_CONVERSATION_ID(state, conversationId) {
      state.conversationId = conversationId
    },

    /**
     * 设置当前话题 ID
     */
    SET_TOPIC_ID(state, topicId) {
      state.topicId = topicId
    },

    /**
     * 追加流式内容到消息
     * 用于流式输出时增量更新消息内容
     * @param {Object} payload - { messageId, path (如 'text.content'), value }
     */
    APPEND_STREAM_CONTENT(state, { messageId, path, value }) {
      const message = state.messages.find((m) => m.message_id === messageId || m.temp_id === messageId)
      if (!message) return

      const keys = path.split('.')
      let target = message.message || message

      // 遍历到倒数第二层
      for (let i = 0; i < keys.length - 1; i++) {
        if (!target[keys[i]]) {
          Vue.set(target, keys[i], {})
        }
        target = target[keys[i]]
      }

      const lastKey = keys[keys.length - 1]
      if (typeof target[lastKey] === 'string') {
        target[lastKey] += value
      } else if (Array.isArray(target[lastKey])) {
        // 数组类型：合并
        if (Array.isArray(value)) {
          target[lastKey] = [...target[lastKey], ...value]
        } else {
          target[lastKey] = [...target[lastKey], value]
        }
      } else if (target[lastKey] === undefined || target[lastKey] === null) {
        Vue.set(target, lastKey, value)
      }
    },
  },

  actions: {
    /**
     * 初始化消息 (从缓存/DB 加载)
     * 对齐原版 MessageService.initMessages()
     */
    initMessages({ commit }, { conversationId, topicId, messages }) {
      commit('SET_MESSAGES', { conversationId, topicId, messages })
    },

    /**
     * 发送消息
     * 对齐原版 MessageService.formatAndSendMessage()
     */
    sendMessage({ commit, state }, { message, tempId }) {
      const fullMessage = {
        ...message,
        temp_id: tempId,
        conversation_id: state.conversationId,
        message: {
          ...message.message,
          topic_id: state.topicId || '',
        },
        send_status: SendStatus.Pending,
        seen_status: ConversationMessageStatus.Unread,
        is_self: true,
      }
      commit('ADD_SEND_MESSAGE', {
        message: fullMessage,
        sendStatus: SendStatus.Pending,
        seenStatus: ConversationMessageStatus.Unread,
      })
      return fullMessage
    },

    /**
     * 接收消息
     */
    receiveMessage({ commit }, message) {
      commit('ADD_RECEIVED_MESSAGE', message)
    },

    /**
     * 更新发送状态
     */
    updateSendStatus({ commit }, { id, status }) {
      commit('UPDATE_SEND_STATUS', { id, status })
    },

    /**
     * 加载历史消息
     */
    loadHistoryMessages({ commit }, messages) {
      commit('ADD_HISTORY_MESSAGES', messages)
    },

    /**
     * 切换对话/话题
     */
    switchConversation({ commit, dispatch }, { conversationId, topicId }) {
      commit('RESET')
      commit('SET_CONVERSATION_ID', conversationId)
      commit('SET_TOPIC_ID', topicId || '')
    },

    /**
     * 重置消息列表
     */
    reset({ commit }) {
      commit('RESET')
    },
  },
}
