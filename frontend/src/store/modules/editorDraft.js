/**
 * EditorDraftStore — 编辑器草稿状态
 * 1:1 对齐原版 stores/chatNew/editorDraft/index.ts
 *
 * draftMap: Map<`${conversationId}-${topicId}`, EditorDraft>
 * 每个对话+话题组合存一份草稿
 */

/**
 * @typedef {Object} EditorDraft
 * @property {JSONContent|undefined} content - TipTap JSON 内容
 * @property {Array} files - 已上传文件数据(不含 error/cancel)
 */

export default {
  namespaced: true,

  state: () => ({
    /** @type {Map<string, EditorDraft>} */
    draftMap: new Map(),
  }),

  getters: {
    /**
     * 检查是否有草稿
     * @param {object} state
     * @returns {function(string, string): boolean}
     */
    hasDraft: (state) => (conversationId, topicId) => {
      return state.draftMap.has(`${conversationId}-${topicId}`)
    },

    /**
     * 获取草稿
     * @param {object} state
     * @returns {function(string, string): EditorDraft|undefined}
     */
    getDraft: (state) => (conversationId, topicId) => {
      return state.draftMap.get(`${conversationId}-${topicId}`)
    },

    /**
     * 获取所有草稿
     * @param {object} state
     * @returns {Array<[string, EditorDraft]>}
     */
    getAllDrafts: (state) => {
      return Array.from(state.draftMap.entries())
    },
  },

  mutations: {
    INIT_DRAFTS(state, drafts) {
      state.draftMap.clear()
      drafts.forEach((draft) => {
        state.draftMap.set(draft.key, draft)
      })
    },

    SET_DRAFT(state, { key, draft }) {
      state.draftMap.set(key, draft)
    },

    DELETE_DRAFT(state, key) {
      state.draftMap.delete(key)
    },

    RESET(state) {
      state.draftMap.clear()
    },
  },

  actions: {
    initDrafts({ commit }, drafts) {
      commit('INIT_DRAFTS', drafts)
    },

    setDraft({ commit }, { conversationId, topicId, draft }) {
      commit('SET_DRAFT', { key: `${conversationId}-${topicId}`, draft })
    },

    deleteDraft({ commit }, { conversationId, topicId }) {
      commit('DELETE_DRAFT', `${conversationId}-${topicId}`)
    },

    reset({ commit }) {
      commit('RESET')
    },
  },
}
