import Dexie from 'dexie'
import chatDb from '@/database/chat'

/**
 * 消息 IndexedDB 持久化服务
 * 对应原版 services/chat/message/MessageDbService.ts
 *
 * 每个对话一个独立的 IndexedDB 表：conversation_message/{conversationId}
 * 使用复合索引 [message.topic_id+message.send_time] 加速查询
 */
class MessageDbService {
  constructor() {
    /** @type {Map<string, Promise<any>>} */
    this.messageTableCreatingMap = new Map()
  }

  /**
   * 获取待发送消息表
   * @returns {Table|undefined}
   */
  getPendingMessagesTable() {
    return chatDb.getPendingMessagesTable()
  }

  /**
   * 创建消息表
   * @param {string} conversationId
   */
  async createMessageTable(conversationId) {
    return chatDb.createMessageTable(conversationId)
  }

  /**
   * 批量创建消息表
   * @param {string[]} conversationIds
   */
  async createMessageTables(conversationIds) {
    await chatDb.changeSchema(
      conversationIds.reduce((acc, id) => {
        acc[chatDb.getMessageTableName(id)] = chatDb.getMessageTableSchema()
        return acc
      }, {})
    )
  }

  /**
   * 获取消息表（带创建防抖）
   * @param {string} conversationId
   * @returns {Promise<Table|undefined>}
   */
  async getMessageTable(conversationId) {
    if (!conversationId) return undefined

    const creatingTask = this.messageTableCreatingMap.get(conversationId)
    if (creatingTask) return creatingTask

    const nextTask = (async () => {
      try {
        const existedTable = chatDb.getMessageTable(conversationId)
        if (existedTable) return existedTable
      } catch (error) {
        console.warn(`获取消息表失败，准备尝试创建: ${conversationId}`, error)
      }

      try {
        const createdTable = await this.createMessageTable(conversationId)
        if (createdTable) return createdTable
      } catch (createErr) {
        console.warn(`创建消息表失败: ${conversationId}`, createErr)
      }

      return undefined
    })()

    this.messageTableCreatingMap.set(conversationId, nextTask)
    try {
      return await nextTask
    } finally {
      this.messageTableCreatingMap.delete(conversationId)
    }
  }

  /**
   * 添加单条消息
   * @param {string} conversationId
   * @param {Object} message
   */
  async addMessage(conversationId, message) {
    const table = await this.getMessageTable(conversationId)
    if (table) {
      table.put(message).catch((err) => {
        console.error('addMessage error', err)
      })
    }
  }

  /**
   * 批量添加消息
   * @param {string} conversationId
   * @param {Object[]} messages
   * @returns {Promise<{success: boolean, count?: number, error?: string}>}
   */
  async addMessages(conversationId, messages) {
    try {
      const messageList = messages.map((message) => ({
        ...message,
        conversation_id: conversationId
      }))

      const table = await this.getMessageTable(conversationId)
      if (!table) {
        throw new Error('Failed to get message table')
      }

      await Promise.all(
        messageList.map((message) =>
          table.add(message).catch(() => undefined)
        )
      )
      return { success: true, count: messageList.length }
    } catch (error) {
      const errorMessage = error instanceof Error ? error.message : 'Unknown error'
      return { success: false, error: errorMessage }
    }
  }

  /**
   * 分页获取消息
   * @param {string} conversationId
   * @param {string} topicId
   * @param {number} page
   * @param {number} pageSize
   * @returns {Promise<{messages: Array, total: number, page: number, pageSize: number, totalPages: number}>}
   */
  async getMessagesByPage(conversationId, topicId = '', page = 1, pageSize = 10) {
    const table = await this.getMessageTable(conversationId)

    if (!table) {
      return {
        messages: [],
        total: 0,
        page,
        pageSize,
        totalPages: 1
      }
    }

    try {
      // 使用复合索引优化查询
      const query = table
        .where('[message.topic_id+message.send_time]')
        .between([topicId, Dexie.minKey], [topicId, Dexie.maxKey])
        .filter(function (message) { return !(message.message && message.message.is_local_deleted) })

      const total = await query.count()
      const offset = (page - 1) * pageSize

      const messages = await query
        .reverse()
        .offset(offset)
        .limit(pageSize)
        .toArray()

      return {
        messages,
        total,
        page,
        pageSize,
        totalPages: Math.ceil(total / pageSize)
      }
    } catch (indexError) {
      // 复合索引查询失败，回退到简单索引
      console.warn('复合索引查询失败，回退到简单索引', indexError)
      const fallbackQuery = table
        .where('message.topic_id')
        .equals(topicId || '')
        .filter(function (message) { return !(message.message && message.message.is_local_deleted) })

      const total = await fallbackQuery.count()
      const offset = (page - 1) * pageSize

      const messages = await fallbackQuery
        .reverse()
        .offset(offset)
        .limit(pageSize)
        .toArray()

      return {
        messages,
        total,
        page,
        pageSize,
        totalPages: Math.ceil(total / pageSize)
      }
    }
  }

  /**
   * 获取会话全部消息（不分页）
   * @param {string} conversationId
   * @param {string} topicId
   * @returns {Promise<Array>}
   */
  async getMessages(conversationId, topicId = '') {
    const table = await this.getMessageTable(conversationId)
    if (!table) return []

    try {
      return table
        .where('[message.topic_id+message.send_time]')
        .between([topicId, Dexie.minKey], [topicId, Dexie.maxKey])
        .toArray()
    } catch (e) {
      return table.where('message.topic_id').equals(topicId || '').toArray()
    }
  }

  /**
   * 删除消息
   * @param {string} conversationId
   * @param {string} messageId
   */
  async removeMessage(conversationId, messageId) {
    const table = await this.getMessageTable(conversationId)
    if (table) {
      table.delete(messageId)
    }
  }

  /**
   * 添加待发送消息
   * @param {Object} message
   */
  async addPendingMessage(message) {
    const table = this.getPendingMessagesTable()
    if (!table) {
      throw new Error('Failed to get pending messages table')
    }
    return table.put(message)
  }

  /**
   * 获取待发送消息
   * @param {string} messageId
   */
  async getPendingMessage(messageId) {
    const table = this.getPendingMessagesTable()
    if (!table) return null
    return table.get(messageId)
  }

  /**
   * 删除待发送消息
   * @param {string} messageId
   */
  async deletePendingMessage(messageId) {
    const table = this.getPendingMessagesTable()
    if (!table) return null
    return table.delete(messageId)
  }

  /**
   * 更新待发送消息状态
   * @param {string} messageId
   * @param {number|string} status
   */
  async updatePendingMessageStatus(messageId, status) {
    const table = this.getPendingMessagesTable()
    if (!table) return null

    const existingMessage = await table.get(messageId)
    if (existingMessage) {
      return table.put({
        ...existingMessage,
        status
      })
    }
    return null
  }

  /**
   * 标记消息已撤回
   * @param {string} conversationId
   * @param {string} messageId
   */
  async flagMessageRevoked(conversationId, messageId) {
    const table = await this.getMessageTable(conversationId)
    if (table) {
      const existingMessage = await table.get(messageId)
      if (existingMessage) {
        table.update(messageId, {
          'message.revoked': true
        })
      }
    }
  }

  /**
   * 替换消息
   * @param {string} conversationId
   * @param {Object} message
   */
  async replaceMessage(conversationId, message) {
    const table = await this.getMessageTable(conversationId)
    if (table) {
      table.update(message.message_id, message)
    }
  }

  /**
   * 更新消息状态（已读/未读）
   * @param {string} conversationId
   * @param {string} messageId
   * @param {Object} message - { message: { unread_count, status } }
   */
  updateMessageStatus(conversationId, messageId, message) {
    this.getMessageTable(conversationId)
      .then((table) => {
        if (!table) return
        const status = message.message.unread_count > 0
          ? message.message.status
          : 1 // ConversationMessageStatus.Read
        return table
          .update(messageId, {
            'message.status': status,
            'message.unread_count': message.message.unread_count
          })
          .catch((err) => {
            console.error('updateMessageStatus error', err)
          })
      })
      .catch((error) => {
        console.error('updateMessageStatus getMessageTable error', error)
      })
  }

  /**
   * 更新消息未读数
   * @param {string} conversationId
   * @param {string} messageId
   * @param {number} unreadCount
   */
  updateMessageUnreadCount(conversationId, messageId, unreadCount) {
    this.getMessageTable(conversationId)
      .then((table) => {
        if (!table) return
        return table
          .update(messageId, {
            'message.unread_count': unreadCount
          })
          .catch((err) => {
            console.error('updateMessageUnreadCount error', err)
          })
      })
      .catch((error) => {
        console.error('updateMessageUnreadCount getMessageTable error', error)
      })
  }

  /**
   * 更新消息（通用）
   * @param {string} localMessageId
   * @param {string} conversationId
   * @param {Object} changes
   */
  async updateMessage(localMessageId, conversationId, changes) {
    const table = await this.getMessageTable(conversationId)
    if (table) {
      table.update(localMessageId, changes).catch((err) => {
        console.error('updateMessage error', err)
      })
    }
  }

  /**
   * 删除话题消息
   * @param {string} conversationId
   * @param {string} deleteTopicId
   */
  async removeTopicMessages(conversationId, deleteTopicId) {
    const table = await this.getMessageTable(conversationId)
    if (table) {
      table.where('message.topic_id').equals(deleteTopicId).delete()
    }
  }

  /**
   * 通过 magic_message_id 获取消息
   * @param {string} conversationId
   * @param {string} magicMessageId
   * @returns {Promise<Object|null>}
   */
  async getMessageByMagicMessageId(conversationId, magicMessageId) {
    const table = await this.getMessageTable(conversationId)
    if (table) {
      return table.get({
        'message.magic_message_id': magicMessageId
      })
    }
    return null
  }
}

export default new MessageDbService()
