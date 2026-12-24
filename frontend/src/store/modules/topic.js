/**
 * Topic Store — 单话题状态管理
 * 一个对话（项目）仅保留一个默认话题，无多话题列表。
 */
import Topic from '@/models/chat/topic'

function normalizeTopic(topic) {
  if (!topic) return null
  return topic instanceof Topic ? topic : new Topic(topic)
}

export default {
  namespaced: true,

  state: () => ({
    /** @type {Topic|null} 当前对话的唯一话题 */
    currentTopic: null,
    /** @type {boolean} 是否正在加载 */
    isLoading: false,
  }),

  getters: {
    /** 兼容层：旧代码通过 topicList 读取当前话题 */
    topicList: (state) => (state.currentTopic ? [state.currentTopic] : []),

    currentTopicId: (state) => (state.currentTopic ? state.currentTopic.id : ''),

    timeTaskTopicList: (state) => {
      if (!state.currentTopic) return []
      return [{
        label: state.currentTopic.name || '新话题',
        value: state.currentTopic.id,
      }]
    },

    topicCount: (state) => (state.currentTopic ? 1 : 0),

    hasTopics: (state) => !!state.currentTopic,

    getTopicName: (state) => (topicId) => {
      if (!state.currentTopic || state.currentTopic.id !== topicId) return undefined
      return state.currentTopic.name
    },

    getTopic: (state) => (topicId) => {
      if (!state.currentTopic || state.currentTopic.id !== topicId) return null
      return state.currentTopic
    },
  },

  mutations: {
    SET_CURRENT_TOPIC(state, topic) {
      state.currentTopic = normalizeTopic(topic)
    },

    SET_LOADING(state, loading) {
      state.isLoading = loading
    },

    UPDATE_TOPIC(state, { topicId, updates }) {
      if (!state.currentTopic || state.currentTopic.id !== topicId) return
      Object.entries(updates).forEach(([key, value]) => {
        state.currentTopic[key] = value
      })
      if (updates.name) state.currentTopic.updateName(updates.name)
      if (updates.description) state.currentTopic.updateDescription(updates.description)
    },

    REPLACE_TOPIC(state, { oldTopicId, newTopic }) {
      if (!state.currentTopic || state.currentTopic.id !== oldTopicId) return
      state.currentTopic = normalizeTopic(newTopic)
    },

    RESET(state) {
      state.currentTopic = null
      state.isLoading = false
    },
  },

  actions: {
    setCurrentTopic({ commit }, topic) {
      commit('SET_CURRENT_TOPIC', topic)
    },

    /** 兼容旧接口：仅保留列表中的第一个话题 */
    setTopicList({ commit }, topicList) {
      const first = Array.isArray(topicList) && topicList.length > 0 ? topicList[0] : null
      commit('SET_CURRENT_TOPIC', first)
    },

    setLoading({ commit }, loading) {
      commit('SET_LOADING', loading)
    },

    /** 兼容旧接口：替换当前话题 */
    unshiftTopic({ commit }, topic) {
      commit('SET_CURRENT_TOPIC', topic)
    },

    addTopic({ commit }, topic) {
      commit('SET_CURRENT_TOPIC', topic)
    },

    updateTopic({ commit }, { topicId, updates }) {
      commit('UPDATE_TOPIC', { topicId, updates })
    },

    replaceTopic({ commit }, { oldTopicId, newTopic }) {
      commit('REPLACE_TOPIC', { oldTopicId, newTopic })
    },

    removeTopic({ commit, state }, topicId) {
      if (state.currentTopic && state.currentTopic.id === topicId) {
        commit('SET_CURRENT_TOPIC', null)
      }
    },

    clearTopicList({ commit }) {
      commit('SET_CURRENT_TOPIC', null)
    },

    reset({ commit }) {
      commit('RESET')
    },
  },
}
