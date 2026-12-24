/**
 * EditorStore — 编辑器值状态管理
 * 1:1 对齐原版 stores/chatNew/messageUI/editor.ts
 *
 * 核心状态：
 *   - value: JSONContent | undefined — TipTap 编辑器当前 JSON 内容
 *   - isValidContent: boolean — 当前内容是否有效
 *   - lastConversationId/lastTopicId — 用于草稿切换
 */

export default {
  namespaced: true,

  state: () => ({
    /** @type {import('@tiptap/core').JSONContent|string|undefined} 编辑器当前值 */
    value: undefined,
    /** @type {string} 上一次的会话ID(用于草稿切换) */
    lastConversationId: '',
    /** @type {string} 上一次的话题ID */
    lastTopicId: '',
    /** @type {string} 当前会话ID */
    conversationId: '',
    /** @type {string} 当前话题ID */
    topicId: '',
  }),

  getters: {
    /**
     * 当前值是否是有效的 TipTap JSON 内容
     * 对齐原版 isValidContent getter
     */
    isValidContent(state) {
      const v = state.value
      if (v === undefined || v === null) return false
      // 简单检查是否有type属性（TipTap JSON doc节点）
      if (typeof v === 'object' && 'type' in v) return true
      return false
    },
  },

  mutations: {
    SET_VALUE(state, value) {
      state.value = value
    },

    SET_LAST_CONVERSATION_ID(state, id) {
      state.lastConversationId = id
    },

    SET_LAST_TOPIC_ID(state, id) {
      state.lastTopicId = id
    },

    SET_CONVERSATION_ID(state, id) {
      state.conversationId = id
    },

    SET_TOPIC_ID(state, id) {
      state.topicId = id
    },

    RESET(state) {
      state.value = undefined
      state.lastConversationId = ''
      state.lastTopicId = ''
      state.conversationId = ''
      state.topicId = ''
    },
  },

  actions: {
    setValue({ commit }, value) {
      commit('SET_VALUE', value)
    },

    setLastConversationId({ commit }, id) {
      commit('SET_LAST_CONVERSATION_ID', id)
    },

    setLastTopicId({ commit }, id) {
      commit('SET_LAST_TOPIC_ID', id)
    },

    setConversationId({ commit }, id) {
      commit('SET_CONVERSATION_ID', id)
    },

    setTopicId({ commit }, id) {
      commit('SET_TOPIC_ID', id)
    },

    reset({ commit }) {
      commit('RESET')
    },
  },
}
