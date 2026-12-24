import Dexie from 'dexie'
import { platformKey } from '@/utils/storage'

export const ChatDbSchemaStorageKey = (magicId) => platformKey(`chat-db-schema/${magicId}`)

/**
 * 聊天数据库
 * 对应原版 database/chat/class-new.ts
 * 适配为 Vue 2 + JavaScript
 */
class ChatDatabase {
  constructor() {
    this.db = null
    this.magicId = undefined
    this.isAvailable = true

    try {
      this.db = new Dexie(this.getLocalSchemaKey('default'))
      const { version, schema } = this.getLocalDbSchema('default')
      this.db.version(version).stores(schema)
      this.checkAvailability()
    } catch (error) {
      console.warn('IndexedDB initialization failed:', error)
      this.isAvailable = false
      this.db = null
    }
  }

  /**
   * 检查 IndexedDB 是否可用
   */
  async checkAvailability() {
    if (!this.db) {
      this.isAvailable = false
      return
    }

    try {
      const fn = async () => {
        await this.db.open()
      }
      const timeoutPromise = new Promise((_, reject) => {
        setTimeout(() => {
          reject(new Error('indexedDB connection failed'))
        }, 5000)
      })
      await Promise.race([fn(), timeoutPromise])
      this.isAvailable = true
    } catch (error) {
      console.warn('IndexedDB availability check failed:', error)
      this.isAvailable = false
      this.db = null
    }
  }

  /**
   * 数据库是否可用
   */
  isDbAvailable() {
    return this.isAvailable && this.db !== null
  }

  /**
   * 重试初始化
   */
  async retryInitialization() {
    try {
      if (!this.magicId) {
        console.warn('Cannot retry initialization without magicId')
        return false
      }

      this.db = new Dexie(this.getLocalSchemaKey(this.magicId))
      const { version, schema } = this.getLocalDbSchema(this.magicId)
      this.db.version(version).stores(schema)
      await this.checkAvailability()
      return this.isAvailable
    } catch (error) {
      console.warn('Database retry initialization failed:', error)
      this.isAvailable = false
      this.db = null
      return false
    }
  }

  /**
   * 获取数据库状态
   */
  getStatus() {
    return {
      isAvailable: this.isAvailable,
      hasDb: this.db !== null,
      magicId: this.magicId
    }
  }

  /**
   * 切换数据库（切换 magicId）
   */
  switchDb(magicId) {
    try {
      // 关闭旧的连接
      if (this.db && this.db.isOpen()) {
        this.db.close()
      }

      this.magicId = magicId
      this.db = new Dexie(this.getLocalSchemaKey(magicId))
      const { version, schema } = this.getLocalDbSchema(magicId)
      this.db.version(version).stores(schema)
      this.checkAvailability()
    } catch (error) {
      console.warn(`Failed to switch database for magicId: ${magicId}`, error)
      this.isAvailable = false
      this.db = null
    }
  }

  /**
   * 更新数据库 schema
   * @param {Record<string, string>} schemaChanges
   * @returns
   */
  async changeSchema(schemaChanges) {
    if (!this.isDbAvailable() || !this.magicId) return undefined

    try {
      const oldDb = this.db
      if (!oldDb) throw new Error('Database instance is null')
      const newDb = new Dexie(oldDb.name)

      newDb.on('blocked', () => false)

      // 如果 DB 表为空，需要重建
      if (oldDb.tables.length === 0) {
        await oldDb.delete()
        newDb.version(1).stores(schemaChanges)
        return await newDb.open()
      }

      // 提取当前 schema（dexie 格式）
      const currentSchema = oldDb.tables.reduce((result, { name, schema }) => {
        result[name] = [
          `&${schema.primKey.src}`,
          ...schema.indexes.map((idx) => idx.src)
        ].join(', ')
        return result
      }, {})

      const previousDb = oldDb

      try {
        // 告诉 Dexie 当前 schema
        newDb.version(previousDb.verno).stores(currentSchema)
        // 告诉 Dexie 新 schema
        newDb.version(previousDb.verno + 1).stores({
          ...currentSchema,
          ...schemaChanges
        })

        await newDb.open()
        oldDb.close()

        this.setLocalDbSchema(
          {
            version: previousDb.verno + 1,
            schema: {
              ...currentSchema,
              ...schemaChanges
            }
          },
          this.magicId
        )

        this.db = newDb
        return this.db
      } catch (error) {
        await newDb.close()
        throw error
      }
    } catch (error) {
      console.error('Schema change failed:', error)
      this.isAvailable = false
      this.db = null
      throw new Error('Failed to update database schema')
    }
  }

  /**
   * 本地数据库 schema 的 key
   */
  getLocalSchemaKey(magicId) {
    return ChatDbSchemaStorageKey(magicId)
  }

  get defaultSchema() {
    return {
      conversation: '&id, user_organization_code',
      conversation_dots: '&conversation_id',
      organization_dots: '&organization_code',
      topic_dots: '&conversation_topic_id',
      pending_messages: '&message_id',
      disband_group_unconfirm: '&conversation_id',
      file_urls: '&file_id',
      current_conversation_id: '&organization_code',
      record_summary_message_queue: '&send_time',
      text_avatar_cache: '&text',
      topic_list: '&conversation_id',
      editor_draft: '&key, topic_id, conversation_id',
      knowledge_file_urls: '&file_key, expires, cached_at'
    }
  }

  /**
   * 获取消息表的默认 schema
   * @param {string} conversationId
   * @returns {string}
   */
  getMessageTableSchema() {
    return '&seq_id, message.topic_id, [message.topic_id+message.send_time], message.send_time, message.type, [message.type+message.topic_id], message.magic_message_id'
  }

  /**
   * 获取本地数据库的 schema
   */
  getLocalDbSchema(magicId) {
    try {
      return JSON.parse(
        localStorage.getItem(this.getLocalSchemaKey(magicId)) ||
        JSON.stringify({ version: 1, schema: this.defaultSchema })
      )
    } catch (e) {
      return { version: 1, schema: this.defaultSchema }
    }
  }

  /**
   * 缓存本地数据库的 schema
   */
  setLocalDbSchema(schema, magicId) {
    try {
      localStorage.setItem(this.getLocalSchemaKey(magicId), JSON.stringify(schema))
    } catch (e) {
      console.warn('Failed to save local db schema:', e)
    }
  }

  /**
   * 获取会话表
   */
  getConversationTable() {
    if (!this.isDbAvailable()) return undefined

    if (!this.db.conversation) {
      try {
        this.changeSchema({
          conversation: this.defaultSchema.conversation
        })
      } catch (error) {
        console.warn('Failed to create conversation table:', error)
        return undefined
      }
    }
    return this.db.conversation
  }

  getTopicListTable() {
    if (!this.isDbAvailable()) return undefined

    if (!this.db.topic_list) {
      try {
        this.changeSchema({
          topic_list: this.defaultSchema.topic_list
        })
      } catch (error) {
        console.warn('Failed to create topic_list table:', error)
        return undefined
      }
    }
    return this.db.topic_list
  }

  getFileUrlsTable() {
    if (!this.isDbAvailable()) return undefined

    if (!this.db.file_urls) {
      try {
        this.changeSchema({
          file_urls: this.defaultSchema.file_urls
        })
      } catch (error) {
        console.warn('Failed to create file_urls table:', error)
        return undefined
      }
    }
    return this.db.file_urls
  }

  getEditorDraftTable() {
    if (!this.isDbAvailable()) return undefined

    if (!this.db.editor_draft) {
      try {
        this.changeSchema({
          editor_draft: this.defaultSchema.editor_draft
        })
      } catch (error) {
        console.warn('Failed to create editor_draft table:', error)
        return undefined
      }
    }
    return this.db.editor_draft
  }

  /**
   * 获取消息表的表名
   * @param {string} conversationId
   * @returns {string}
   */
  getMessageTableName(conversationId) {
    return `conversation_message/${conversationId}`
  }

  /**
   * 获取待发送消息表
   */
  getPendingMessagesTable() {
    if (!this.isDbAvailable()) return undefined

    if (!this.db.pending_messages) {
      try {
        this.changeSchema({
          pending_messages: this.defaultSchema.pending_messages
        })
      } catch (error) {
        console.warn('Failed to create pending_messages table:', error)
        return undefined
      }
    }
    return this.db.pending_messages
  }

  /**
   * 创建消息表
   * @param {string} conversationId
   */
  async createMessageTable(conversationId) {
    const tableName = this.getMessageTableName(conversationId)

    if (!this.isDbAvailable()) {
      return undefined
    }

    try {
      return this.db.table(tableName)
    } catch (err) {
      // 表不存在，创建
      const schema = {
        [tableName]: this.getMessageTableSchema()
      }

      await this.changeSchema(schema)
      return this.db.table(tableName)
    }
  }

  /**
   * 获取消息表
   * @param {string} conversationId
   */
  getMessageTable(conversationId) {
    if (!this.isDbAvailable()) return undefined

    const tableName = this.getMessageTableName(conversationId)
    if (!this.db.table(tableName)) {
      try {
        this.createMessageTable(conversationId)
      } catch (error) {
        console.warn('Failed to create message table:', error)
        return undefined
      }
    }
    return this.db.table(tableName)
  }

  /**
   * 获取录音总结消息队列表
   */
  getRecordSummaryMessageQueueTable() {
    if (!this.isDbAvailable()) return undefined

    if (!this.db.record_summary_message_queue) {
      return undefined
    }
    return this.db.record_summary_message_queue
  }

  /**
   * 关闭数据库
   */
  close() {
    if (this.db && this.db.isOpen()) {
      this.db.close()
    }
  }
}

export default ChatDatabase
