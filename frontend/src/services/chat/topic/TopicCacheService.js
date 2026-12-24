/**
 * 话题内存缓存服务
 * 对应原版 services/chat/topic/TopicCacheServices.ts
 *
 * 使用 Map 在内存中缓存话题列表，避免重复查询 IndexedDB
 */
class TopicCacheService {
  constructor() {
    /** @type {Map<string, Array>} */
    this.topicCache = new Map()
  }

  /**
   * 获取话题缓存
   * @param {string} conversationId
   * @returns {Array|undefined}
   */
  getTopicCache(conversationId) {
    return this.topicCache.get(conversationId)
  }

  /**
   * 判断是否存在缓存
   * @param {string} conversationId
   * @returns {boolean}
   */
  hasTopicCache(conversationId) {
    return this.topicCache.has(conversationId)
  }

  /**
   * 设置话题缓存
   * @param {string} conversationId
   * @param {Array} topicList
   */
  setTopicCache(conversationId, topicList) {
    this.topicCache.set(conversationId, topicList)
  }

  /**
   * 清除指定会话的话题缓存
   * @param {string} conversationId
   */
  clearTopicCache(conversationId) {
    this.topicCache.delete(conversationId)
  }

  /**
   * 清除所有话题缓存
   */
  clearAllTopicCache() {
    this.topicCache.clear()
  }

  /**
   * 更新话题缓存中的特定话题
   * @param {string} conversationId
   * @param {string} topicId
   * @param {Object} updates
   */
  updateTopicInCache(conversationId, topicId, updates) {
    const topicList = this.getTopicCache(conversationId)
    if (!topicList) return

    const updatedTopicList = topicList.map((topic) => {
      if (topic.id === topicId) {
        return { ...topic, ...updates, updated_at: Date.now() }
      }
      return topic
    })

    this.setTopicCache(conversationId, updatedTopicList)
  }

  /**
   * 从缓存中删除话题
   * @param {string} conversationId
   * @param {string} topicId
   */
  deleteTopicFromCache(conversationId, topicId) {
    const topicList = this.getTopicCache(conversationId)
    if (!topicList) return

    const filteredTopicList = topicList.filter((topic) => topic.id !== topicId)
    this.setTopicCache(conversationId, filteredTopicList)
  }

  /**
   * 添加话题到缓存
   * @param {string} conversationId
   * @param {Object} topic
   */
  addTopicToCache(conversationId, topic) {
    const topicList = this.getTopicCache(conversationId) || []
    this.setTopicCache(conversationId, [...topicList, topic])
  }

  /**
   * 根据 ID 从缓存中获取话题
   * @param {string} conversationId
   * @param {string} topicId
   * @returns {Object|undefined}
   */
  getTopicById(conversationId, topicId) {
    const topicList = this.getTopicCache(conversationId)
    if (!topicList) return undefined
    return topicList.find((topic) => topic.id === topicId)
  }
}

export default new TopicCacheService()
