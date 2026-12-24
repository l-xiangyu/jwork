/**
 * ConversationSidebar Store — 侧边栏对话分组
 * 1:1 对齐原版 stores/chatNew/conversationSidebar/index.ts (187行)
 *
 * 分组: Top | Single | User | AI | Group | Other
 * Top → 置顶对话
 * Single → 所有单人对话 (= User + AI 去重)
 * User → 用户对话 (receive_type=1)
 * AI → AI对话 (receive_type=3)
 * Group → 群聊 (receive_type=2)
 * Other → 其他
 */

import { ConversationGroupKey } from '@/constants/chat'

/** 初始空分组 */
const EMPTY_GROUPS = () => ({
  [ConversationGroupKey.Top]: [],
  [ConversationGroupKey.Single]: [],
  [ConversationGroupKey.User]: [],
  [ConversationGroupKey.AI]: [],
  [ConversationGroupKey.Group]: [],
  [ConversationGroupKey.Other]: [],
})

export default {
  namespaced: true,

  state: () => ({
    conversationSiderbarGroups: EMPTY_GROUPS(),
  }),

  mutations: {
    SET_GROUPS(state, groups) {
      state.conversationSiderbarGroups = { ...EMPTY_GROUPS(), ...groups }
    },
    UPDATE_GROUP(state, { groupKey, ids }) {
      state.conversationSiderbarGroups[groupKey] = [...new Set(ids)]
    },
    RESET(state) {
      state.conversationSiderbarGroups = EMPTY_GROUPS()
    },
  },

  actions: {
    /**
     * 添加对话到分组
     * 原版 addConversationToGroup
     */
    addConversationToGroup({ commit, state, rootGetters }, { groupKey, conversationId }) {
      const groups = { ...state.conversationSiderbarGroups }
      const list = [...(groups[groupKey] || [])]
      // 移除已存在的
      const idx = list.indexOf(conversationId)
      if (idx !== -1) list.splice(idx, 1)
      // 添加到顶部
      list.unshift(conversationId)
      groups[groupKey] = list

      // 如果是 User 或 AI 组，也添加到 Single 组
      if ([ConversationGroupKey.User, ConversationGroupKey.AI].includes(groupKey)) {
        const singleList = [...(groups[ConversationGroupKey.Single] || [])]
        const sIdx = singleList.indexOf(conversationId)
        if (sIdx !== -1) singleList.splice(sIdx, 1)
        singleList.unshift(conversationId)
        groups[ConversationGroupKey.Single] = singleList
      }

      commit('SET_GROUPS', groups)
    },

    /**
     * 从分组中移除对话
     * 原版 removeConversationFromGroup — 返回下一个对话ID
     */
    removeConversationFromGroup({ commit, state }, { groupKey, conversationId }) {
      const groups = { ...state.conversationSiderbarGroups }
      const list = [...(groups[groupKey] || [])]
      const index = list.indexOf(conversationId)
      let nextId = undefined

      if (index !== -1) {
        list.splice(index, 1)
        nextId = index > list.length - 1
          ? list[list.length - 1]
          : list[index]
      } else {
        nextId = list[0]
      }

      groups[groupKey] = list

      // 同步移除 Single 组
      if ([ConversationGroupKey.User, ConversationGroupKey.AI].includes(groupKey)) {
        const singleList = [...(groups[ConversationGroupKey.Single] || [])]
        const sIdx = singleList.indexOf(conversationId)
        if (sIdx !== -1) {
          singleList.splice(sIdx, 1)
          nextId = sIdx > singleList.length - 1
            ? singleList[singleList.length - 1]
            : singleList[sIdx]
        } else {
          nextId = singleList[0]
        }
        groups[ConversationGroupKey.Single] = singleList
      }

      commit('SET_GROUPS', groups)
      return nextId
    },

    /**
     * 移动对话到指定分组顶部
     * 原版 moveConversationFirst
     */
    moveConversationFirst({ commit, state }, { conversationId, groupKey }) {
      if (!conversationId) return
      const groups = { ...state.conversationSiderbarGroups }
      const list = [...(groups[groupKey] || [])]
      const idx = list.indexOf(conversationId)
      if (idx !== -1) list.splice(idx, 1)
      list.unshift(conversationId)
      groups[groupKey] = list
      commit('SET_GROUPS', groups)
    },

    /**
     * 移动对话到所有置顶对话之后
     * 原版 moveAfterTopConversations
     */
    moveAfterTopConversations({ commit, state, rootState }, { conversationId, groupKey }) {
      if (!conversationId) return
      const groups = { ...state.conversationSiderbarGroups }
      const list = [...(groups[groupKey] || [])]
      const idx = list.indexOf(conversationId)
      if (idx !== -1) list.splice(idx, 1)

      // 找到第一个非置顶对话的位置
      const conversations = (rootState.conversation && rootState.conversation.conversations) || {}
      const firstNotTopIdx = list.findIndex((id) => !(conversations[id] && conversations[id].is_top))
      if (firstNotTopIdx !== -1) {
        list.splice(firstNotTopIdx, 0, conversationId)
      } else {
        list.push(conversationId)
      }
      groups[groupKey] = list
      commit('SET_GROUPS', groups)
    },

    /**
     * 更新指定分组的对话列表
     * 原版 updateConversationSiderbarGroups
     */
    updateConversationSiderbarGroups({ commit }, { groupKey, ids }) {
      commit('UPDATE_GROUP', { groupKey, ids })
    },

    /**
     * 设置全部分组
     * 原版 setConversationSidebarGroups
     */
    setConversationSidebarGroups({ commit }, groups) {
      commit('SET_GROUPS', groups)
    },

    /**
     * 重置所有分组
     */
    resetConversationSidebarGroups({ commit }) {
      commit('RESET')
    },
  },
}
