/**
 * EditStore — 编辑消息 UI 状态
 * 1:1 对齐原版 stores/chatNew/messageUI/Edit.ts
 */

export default {
  namespaced: true,

  state: () => ({
    /** @type {Object|null} 正在编辑的消息对象 */
    editMessage: null,
  }),

  mutations: {
    SET_EDIT_MESSAGE(state, message) {
      state.editMessage = message
    },

    RESET(state) {
      state.editMessage = null
    },
  },

  actions: {
    setEditMessage({ commit }, message) {
      commit('SET_EDIT_MESSAGE', message)
    },

    reset({ commit }) {
      commit('RESET')
    },
  },
}
