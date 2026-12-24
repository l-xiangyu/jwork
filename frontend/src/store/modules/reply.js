/**
 * ReplyStore — 引用回复 UI 状态
 * 1:1 对齐原版 stores/chatNew/messageUI/Reply.ts
 */

export default {
  namespaced: true,

  state: () => ({
    /** @type {string|null} 引用回复的消息ID */
    replyMessageId: null,
  }),

  mutations: {
    SET_REPLY_MESSAGE_ID(state, messageId) {
      state.replyMessageId = messageId
    },

    RESET(state) {
      state.replyMessageId = null
    },
  },

  actions: {
    setReplyMessageId({ commit }, messageId) {
      commit('SET_REPLY_MESSAGE_ID', messageId)
    },

    reset({ commit }) {
      commit('RESET')
    },
  },
}
