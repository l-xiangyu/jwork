import chatDb from '@/database/chat'

/**
 * 话题 IndexedDB 持久化服务
 * 对应原版 services/chat/topic/TopicDBServices.ts
 *
 * 按 conversation_id 存储话题列表到 IndexedDB 的 topic_list 表
 * 话题数据为 { conversation_id, topic_list: [...topics] }
 */
class TopicDbService {
  /**
   * 从数据库加载话题列表
   * @param {string} conversationId
   * @returns {Promise<Array>}
   */
  async loadTopicsFromDB(conversationId) {
    var table = chatDb.getTopicListTable()
    if (!table) return []

    var result = await table
      .where('conversation_id')
      .equals(conversationId)
      .first()

    return (result && result.topic_list) ? result.topic_list : []
  }

  /**
   * 保存话题列表到数据库
   * @param {string} conversationId
   * @param {Array} topics
   */
  saveTopicsToDB(conversationId, topics) {
    var table = chatDb.getTopicListTable()
    if (!table) return Promise.resolve(undefined)
    return table.put({
      conversation_id: conversationId,
      topic_list: topics
    })
  }

  /**
   * 添加单个话题
   * @param {Object} topic
   */
  async addTopicToDB(topic) {
    const topics = await this.loadTopicsFromDB(topic.conversation_id)
    // 去重
    const ids = new Set(topics.map((t) => t.id))
    if (!ids.has(topic.id)) {
      return this.saveTopicsToDB(topic.conversation_id, [...topics, topic])
    }
    return this.saveTopicsToDB(topic.conversation_id, topics)
  }

  /**
   * 更新话题
   * @param {string} topicId
   * @param {string} conversationId
   * @param {Object} data
   */
  async updateTopic(topicId, conversationId, data) {
    const topics = await this.loadTopicsFromDB(conversationId)
    const updatedTopics = topics.map((topic) => {
      if (topic.id === topicId) {
        return { ...topic, ...data, updated_at: Date.now() }
      }
      return topic
    })
    return this.saveTopicsToDB(conversationId, updatedTopics)
  }

  /**
   * 删除话题
   * @param {string} topicId
   * @param {string} conversationId
   */
  async deleteTopic(topicId, conversationId) {
    const topics = await this.loadTopicsFromDB(conversationId)
    const filteredTopics = topics.filter((topic) => topic.id !== topicId)
    return this.saveTopicsToDB(conversationId, filteredTopics)
  }

  /**
   * 根据 ID 获取话题
   * @param {string} topicId
   * @param {string} conversationId
   * @returns {Promise<Object|undefined>}
   */
  async getTopicById(topicId, conversationId) {
    const topics = await this.loadTopicsFromDB(conversationId)
    return topics.find((topic) => topic.id === topicId)
  }

  /**
   * 批量添加话题
   * @param {Array} topics
   */
  async bulkAddTopics(topics) {
    if (topics.length === 0) return

    // 按会话 ID 分组
    const topicsByConversation = topics.reduce((acc, topic) => {
      if (!acc[topic.conversation_id]) {
        acc[topic.conversation_id] = []
      }
      acc[topic.conversation_id].push(topic)
      return acc
    }, {})

    await Promise.all(
      Object.entries(topicsByConversation).map(async ([conversationId, topicsToAdd]) => {
        const existingTopics = await this.loadTopicsFromDB(conversationId)
        const existingIds = new Set(existingTopics.map((t) => t.id))
        const newTopics = topicsToAdd.filter((t) => !existingIds.has(t.id))
        const merged = [...existingTopics, ...newTopics]
        return this.saveTopicsToDB(conversationId, merged)
      })
    )
  }
}

export default new TopicDbService()
