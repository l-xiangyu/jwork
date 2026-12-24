/**
 * 消息内存缓存（LRU + 优先级淘汰）
 * 对应原版 stores/chatNew/messageCache/index.ts
 *
 * 最大缓存 10 个对话，每个对话最多 50 条消息
 * 淘汰策略：先按优先级（低优先级的先淘汰），同优先级按 LRU（最久未使用的先淘汰）
 */
class MessageCache {
  constructor(maxSize = 10, maxMessages = 50) {
    /** @type {Map<string, {cacheData: Object, lastUpdated: number, priority: number}>} */
    this.cache = new Map()
    this.maxSize = maxSize
    this.maxMessages = maxMessages
  }

  /**
   * 生成缓存 key
   * @param {string} conversationId
   * @param {string} topicId
   * @returns {string}
   */
  cacheKey(conversationId, topicId = '') {
    return `${conversationId}-${topicId}`
  }

  /**
   * 设置会话消息，支持优先级
   * @param {string} conversationId
   * @param {string} topicId
   * @param {Object} cacheData - { page, pageSize, totalPages, messages }
   * @param {number} priority
   */
  set(conversationId, topicId, cacheData, priority = 0) {
    const key = this.cacheKey(conversationId, topicId)

    if (this.cache.size >= this.maxSize && !this.cache.has(key)) {
      this.removeLowestPriorityLRU()
    }

    const limitedMessages = (cacheData.messages || []).slice(0, this.maxMessages)

    this.cache.set(key, {
      cacheData: {
        ...cacheData,
        messages: limitedMessages
      },
      lastUpdated: Date.now(),
      priority
    })
  }

  /**
   * 获取会话消息
   * @param {string} conversationId
   * @param {string} topicId
   * @returns {{ messages: Array }}
   */
  get(conversationId, topicId = '') {
    const entry = this.cache.get(this.cacheKey(conversationId, topicId))
    if (entry) {
      entry.lastUpdated = Date.now()
      return entry.cacheData
    }
    return { messages: [] }
  }

  /**
   * 分页获取会话消息
   * @param {string} conversationId
   * @param {string} topicId
   * @param {number} page
   * @param {number} pageSize
   * @returns {{ messages: Array, page?: number, pageSize?: number, totalPages?: number }}
   */
  getPage(conversationId, topicId, page, pageSize) {
    const entry = this.cache.get(this.cacheKey(conversationId, topicId))
    if (entry) {
      const { messages } = entry.cacheData
      entry.lastUpdated = Date.now()
      return {
        messages: messages.slice((page - 1) * pageSize, page * pageSize),
        page,
        pageSize,
        totalPages: entry.cacheData.totalPages
      }
    }
    return { messages: [] }
  }

  /**
   * 追加多条消息
   * @param {string} conversationId
   * @param {string} topicId
   * @param {Object} data
   */
  addMessages(conversationId, topicId, data) {
    const entry = this.cache.get(this.cacheKey(conversationId, topicId))
    if (entry) {
      entry.cacheData.messages.push(...data.messages)
      entry.cacheData.totalPages = data.totalPages
      entry.cacheData.page = data.page
      entry.lastUpdated = Date.now()
    }
  }

  /**
   * 添加或替换单条消息
   * @param {string} conversationId
   * @param {string} topicId
   * @param {Object} message
   */
  addOrReplaceMessage(conversationId, topicId, message) {
    const key = this.cacheKey(conversationId, topicId)
    const entry = this.cache.get(key)

    if (entry) {
      const cacheMessages = entry.cacheData.messages
      const index = cacheMessages.findIndex(
        (item) => item.message_id === message.message_id
      )
      if (index !== -1) {
        cacheMessages[index] = message
      } else {
        cacheMessages.unshift(message)
        entry.cacheData.messages = cacheMessages.slice(0, this.maxMessages)
      }
      entry.lastUpdated = Date.now()
    } else {
      this.set(conversationId, topicId, {
        page: 1,
        pageSize: 10,
        totalPages: 1,
        messages: [message]
      })
    }
  }

  /**
   * 删除优先级最低且最久未使用的条目
   */
  removeLowestPriorityLRU() {
    let targetKey = null
    let lowestPriority = Infinity
    let oldestTimestamp = Infinity

    for (const [key, entry] of this.cache.entries()) {
      const isLowerPriority = entry.priority < lowestPriority
      const isSamePriorityButOlder =
        entry.priority === lowestPriority && entry.lastUpdated < oldestTimestamp

      if (isLowerPriority || isSamePriorityButOlder) {
        targetKey = key
        lowestPriority = entry.priority
        oldestTimestamp = entry.lastUpdated
      }
    }

    if (targetKey) {
      this.cache.delete(targetKey)
    }
  }

  /**
   * 清除指定会话的缓存
   * @param {string} conversationId
   * @param {string} topicId
   */
  clear(conversationId, topicId) {
    this.cache.delete(this.cacheKey(conversationId, topicId))
  }

  /**
   * 清除所有缓存
   */
  clearAll() {
    this.cache.clear()
  }

  /**
   * 获取缓存大小
   * @returns {number}
   */
  size() {
    return this.cache.size
  }

  /**
   * 检查是否存在缓存
   * @param {string} conversationId
   * @param {string} topicId
   * @returns {boolean}
   */
  has(conversationId, topicId) {
    return this.cache.has(this.cacheKey(conversationId, topicId))
  }

  /**
   * 获取所有缓存的 key
   * @returns {string[]}
   */
  getConversationIds() {
    return Array.from(this.cache.keys())
  }

  /**
   * 更新会话优先级
   * @param {string} conversationId
   * @param {string} topicId
   * @param {number} priority
   */
  updatePriority(conversationId, topicId, priority) {
    const entry = this.cache.get(this.cacheKey(conversationId, topicId))
    if (entry) {
      entry.priority = priority
      entry.lastUpdated = Date.now()
    }
  }
}

// 单例导出
export default new MessageCache()
