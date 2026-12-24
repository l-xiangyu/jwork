/**
 * GroupSeenPanel Store — 群聊已读面板状态管理
 * 1:1 对齐原版 stores/chatNew/groupSeenPanel/index.tsx (MobX → Vuex)
 *
 * 核心功能：
 *   - 打开/关闭群消息已读面板
 *   - 获取消息接收者列表（unseen_list / seen_list）
 *   - 自适应位置（四边界防溢出）
 *   - Hover 检测自动关闭
 */

import request from '@/api/request'

export default {
  namespaced: true,

  state: () => ({
    /** @type {string|null} 消息 ID */
    messageId: null,

    /** @type {{ unseen_list: string[], seen_list: string[], read_list: string[] }|null} 消息接收者列表 */
    messageReceiveList: null,

    /** @type {number} 边距大小 */
    marginSize: 20,

    /** @type {{ x: number, y: number }} 面板位置 */
    position: { x: 0, y: 0 },

    /** @type {{ width: number, height: number }} 面板大小 */
    size: { width: 360, height: 300 },

    /** @type {boolean} 是否打开 */
    open: false,

    /** @type {boolean} 是否加载中 */
    loading: false,

    /** @type {boolean} 是否悬停 */
    isHover: false,
  }),

  mutations: {
    /**
     * 打开面板
     * 对齐原版 openPanel(messageId, position)
     */
    OPEN_PANEL(state, { messageId, position }) {
      state.open = true
      state.messageId = messageId
      state.position = {
        x: position.x - state.size.width - 20,
        y: position.y,
      }
    },

    /**
     * 关闭面板
     * 对齐原版 closePanel(force)
     */
    CLOSE_PANEL(state) {
      state.open = false
      state.messageId = null
      state.messageReceiveList = null
    },

    /**
     * 设置面板位置
     * 对齐原版 setPosition(position)
     */
    SET_POSITION(state, position) {
      state.position = {
        x: position.x - state.size.width - 20,
        y: position.y,
      }
    },

    /**
     * 设置面板大小
     * 对齐原版 setSize(size)
     */
    SET_SIZE(state, size) {
      state.size = size
    },

    /**
     * 设置是否悬停
     * 对齐原版 setIsHover(isHover)
     */
    SET_IS_HOVER(state, isHover) {
      state.isHover = isHover
    },

    /**
     * 设置消息 ID
     */
    SET_MESSAGE_ID(state, messageId) {
      state.messageId = messageId
    },

    /**
     * 设置消息接收者列表
     */
    SET_MESSAGE_RECEIVE_LIST(state, list) {
      state.messageReceiveList = list
    },

    /**
     * 设置加载状态
     */
    SET_LOADING(state, loading) {
      state.loading = loading
    },

    /**
     * 调整面板位置（防止超出屏幕）
     * 对齐原版 adjustPosition()
     */
    ADJUST_POSITION(state) {
      const windowWidth = typeof window !== 'undefined' ? window.innerWidth - state.marginSize * 2 : 0
      const windowHeight = typeof window !== 'undefined' ? window.innerHeight - state.marginSize * 2 : 0

      if (!windowWidth || !windowHeight) return

      // 确保卡片右边界不超出屏幕
      if (state.position.x + state.size.width + state.marginSize > windowWidth) {
        state.position.x = windowWidth - state.size.width - state.marginSize
      }

      // 确保卡片不超出左边界
      if (state.position.x < 0) {
        state.position.x = state.marginSize
      }

      // 确保卡片底部不超出屏幕
      if (state.position.y + state.size.height > windowHeight) {
        state.position.y = windowHeight - state.size.height - state.marginSize
      }

      // 确保卡片不超出顶部边界
      if (state.position.y < 0) {
        state.position.y = state.marginSize
      }
    },
  },

  actions: {
    /**
     * 打开面板并获取数据
     * 对齐原版 openPanel(messageId, position)
     */
    openPanel({ commit, dispatch }, { messageId, position }) {
      commit('OPEN_PANEL', { messageId, position })
      commit('ADJUST_POSITION')
      dispatch('fetchMessageReceiveList', messageId)
    },

    /**
     * 关闭面板
     * 对齐原版 closePanel(force)
     * @param {boolean} force - 强制关闭，忽略 hover 状态
     */
    closePanel({ commit, state }, force = false) {
      if (state.isHover && !force) return
      commit('CLOSE_PANEL')
    },

    /**
     * 获取消息接收者列表
     * 对齐原版 fetchMessageReceiveList(messageId)
     */
    async fetchMessageReceiveList({ commit }, messageId) {
      if (!messageId) return

      commit('SET_LOADING', true)
      try {
        const response = await request.get(`/v1/im/messages/${encodeURIComponent(messageId)}/recipients`)
        commit('SET_MESSAGE_RECEIVE_LIST', response)
      } catch (e) {
        console.warn('Failed to fetch message receive list:', e)
        commit('SET_MESSAGE_RECEIVE_LIST', null)
      } finally {
        commit('SET_LOADING', false)
      }
    },

    /**
     * 调整位置（尺寸变化后调用）
     */
    adjustPosition({ commit }) {
      commit('ADJUST_POSITION')
    },

    /**
     * 更新面板尺寸并调整位置
     */
    updateSize({ commit }, size) {
      commit('SET_SIZE', size)
      commit('ADJUST_POSITION')
    },

    /**
     * 设置 hover 状态
     */
    setHover({ commit }, isHover) {
      commit('SET_IS_HOVER', isHover)
    },
  },

  getters: {
    /** 未读人数 */
    unseenCount: (state) => {
      return state.messageReceiveList ? state.messageReceiveList.unseen_list.length : 0
    },

    /** 已读人数 */
    seenCount: (state) => {
      return state.messageReceiveList ? state.messageReceiveList.seen_list.length : 0
    },

    /** 面板样式 */
    panelStyle: (state) => ({
      left: state.position.x + 'px',
      top: state.position.y + 'px',
      width: state.size.width + 'px',
      maxHeight: '400px',
      minHeight: '200px',
    }),
  },
}
