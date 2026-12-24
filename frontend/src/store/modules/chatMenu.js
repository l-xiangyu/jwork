/**
 * ChatMenu Store — 右键菜单状态
 * 1:1 对齐原版 stores/chatNew/chatMenu/index.ts
 */

export default {
  namespaced: true,

  state: () => ({
    /** @type {string|null} 当前右键菜单的对话ID */
    currentConversationId: null,
    /** @type {string|null} 用于 getElementById 定位菜单的 DOM 元素 id */
    menuElementId: null,
    /** @type {'click'|'contextMenu'} 触发方式 */
    triggerType: 'click',
  }),

  getters: {
    isOpen: (state) => state.currentConversationId !== null,
  },

  mutations: {
    OPEN_MENU(state, { conversationId, triggerType = 'click', elementId }) {
      state.currentConversationId = conversationId
      state.menuElementId = elementId || conversationId
      state.triggerType = triggerType
    },
    CLOSE_MENU(state) {
      state.currentConversationId = null
      state.menuElementId = null
    },
  },

  actions: {
    openMenu({ commit }, { conversationId, triggerType, elementId }) {
      commit('OPEN_MENU', { conversationId, triggerType, elementId })
    },
    closeMenu({ commit }) {
      commit('CLOSE_MENU')
    },
  },
}
