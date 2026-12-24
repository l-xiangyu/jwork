/**
 * ChatTopicService — 话题核心业务逻辑
 * 1:1 对齐原版 services/chat/topic/class.ts
 *
 * 核心流程（对齐原版）:
 * 1. initTopicList(conversation) — 切换对话时初始化话题列表
 * 2. fetchTopicList() — 从 API 拉取话题列表
 * 3. createTopic(topicName?) — 创建话题（乐观更新 + API）
 * 4. removeTopic(topicId) — 删除话题（乐观删除 + 自动切换）
 * 5. updateTopic(topicId, topicName) — 更新话题名
 * 6. getAndSetMagicTopicName(topicId, force) — AI 自动生成话题名
 * 7. setCurrentConversationTopic(topicId) — 切换当前话题
 *
 * 数据流: API → Store → Cache → IndexedDB
 */
import Topic from '@/models/chat/topic'
import TopicCacheService from './TopicCacheService'
import TopicDbService from './TopicDbService'
import { genRequestId } from '@/utils/random'

// ChatApi — 对齐原版 apis/modules/chat
// 注意: ChatApi 需 WebSocket 连接就绪后由 generateChatApi(http, socket) 实例化
// 当前阶段 ChatApi 可能为 undefined，服务方法内已做降级处理
let ChatApi
try {
  // eslint-disable-next-line
  ChatApi = require('@/api/modules/chat').ChatApi
} catch (e) { /* ChatApi 未实例化，使用本地降级模式 */ }

class ChatTopicService {
  constructor() {
    /** @type {string|undefined} 当前用户 magicId */
    this.magicId = undefined
    /** @type {string|undefined} 组织编码 */
    this.organizationCode = undefined
    /** @type {string|undefined} 最后初始化的话题列表的会话ID */
    this.lastConversationId = undefined
  }

  /**
   * 初始化服务
   * 对齐原版 init(magicId, organizationCode)
   * @param {string} magicId
   * @param {string} organizationCode
   */
  init(magicId, organizationCode) {
    this.magicId = magicId
    this.organizationCode = organizationCode
  }

  /**
   * 初始化话题列表（切换对话时调用）
   * 对齐原版 initTopicList(conversation)
   * @param {Object} conversation — 对话对象
   * @param {import('vuex').Store} store — Vuex store 实例
   */
  async initTopicList(conversation, store) {
    // 如果会话ID相同，不重复初始化
    if (this.lastConversationId === conversation.id) return

    // 缓存当前会话列表
    if (this.lastConversationId) {
      TopicCacheService.setTopicCache(
        this.lastConversationId,
        store.getters['topic/topicList']
      )
    }

    this.lastConversationId = conversation.id

    // 优先使用内存缓存
    if (TopicCacheService.hasTopicCache(conversation.id)) {
      const cached = TopicCacheService.getTopicCache(conversation.id) || []
      store.dispatch('topic/setTopicList', cached)

      if (conversation.isAiConversation && !conversation.current_topic_id) {
        this._switchToFirstTopic(conversation.id, cached, store)
      }
    } else {
      // 从 IndexedDB 加载
      try {
        const topics = await TopicDbService.loadTopicsFromDB(conversation.id)
        store.dispatch('topic/setTopicList', topics)
        TopicCacheService.setTopicCache(conversation.id, topics)

        if (conversation.isAiConversation && !conversation.current_topic_id && topics.length) {
          this._switchToFirstTopic(conversation.id, topics, store)
        }
      } catch (e) {
        console.warn('[TopicService] loadTopicsFromDB failed:', e)
      }
    }

    // 从 API 拉取最新列表
    await this.fetchTopicList(store)

    // 如果没有话题，自动创建默认话题
    if (!store.state.topic.currentTopic) {
      await this.createTopic(undefined, store)
    }
  }

  /**
   * 切换到第一个话题
   * @private
   */
  _switchToFirstTopic(conversationId, topics, store) {
    if (topics.length > 0) {
      store.dispatch('conversation/updateConversationCurrentTopicId', {
        conversationId,
        topicId: topics[0].id,
      })
    }
  }

  /**
   * 从 API 拉取话题列表
   * 对齐原版 fetchTopicList
   * @param {import('vuex').Store} store
   * @returns {Promise<Topic[]>}
   */
  async fetchTopicList(store) {
    const conversationId = this.lastConversationId
    store.dispatch('topic/setLoading', true)

    if (!conversationId) {
      store.dispatch('topic/setLoading', false)
      return Promise.reject(new Error('conversationId not found'))
    }

    const conv = store.state.conversation.currentConversation
    if (!conv || !conv.isAiConversation) {
      store.dispatch('topic/setLoading', false)
      return Promise.resolve([])
    }

    try {
      let topicsData = []
      if (ChatApi && ChatApi.getTopicList) {
        const res = await ChatApi.getTopicList(conversationId)
        topicsData = (res && res.reverse()) || []
      }

      const topics = topicsData.map((d) => new Topic(d))
      const primary = conv.current_topic_id
        ? topics.find((t) => t.id === conv.current_topic_id) || topics[0] || null
        : topics[0] || null

      store.dispatch('topic/setCurrentTopic', primary)
      TopicCacheService.setTopicCache(conversationId, primary ? [primary] : [])
      await TopicDbService.saveTopicsToDB(conversationId, primary ? [primary] : [])

      // 如果当前话题ID不存在或无效，自动选择默认话题
      if (
        conv.isAiConversation &&
        primary &&
        (!conv.current_topic_id || conv.current_topic_id !== primary.id)
      ) {
        store.dispatch('conversation/updateConversationCurrentTopicId', {
          conversationId,
          topicId: primary.id,
        })
      }

      return primary ? [primary] : []
    } finally {
      store.dispatch('topic/setLoading', false)
    }
  }

  /**
   * 生成新话题临时数据
   * 对齐原版 genNewTopicData
   * @param {string} conversationId
   * @param {string} id
   * @returns {Topic}
   */
  static genNewTopicData(conversationId, id) {
    const now = Date.now()
    return new Topic({
      id,
      name: '新话题',
      description: '新话题',
      conversation_id: conversationId,
      created_at: now,
      updated_at: now,
    })
  }

  /**
   * 创建话题（乐观更新）
   * 对齐原版 createTopic
   * @param {string} [topicName] — 话题名称
   * @param {import('vuex').Store} store
   * @returns {Promise<Topic[]>}
   */
  async createTopic(topicName, store) {
    const conv = store.state.conversation.currentConversation
    const conversationId = conv ? conv.id : this.lastConversationId

    if (!conversationId) {
      console.warn('[TopicService] createTopic: no conversationId')
      return Promise.reject(new Error('conversationId not found'))
    }

    // 单话题模型：已有话题时不再创建
    const existing = store.state.topic.currentTopic
    if (existing && existing.id) {
      return [existing]
    }

    const tempId = 'temp_' + genRequestId(12)
    const tempTopic = ChatTopicService.genNewTopicData(conversationId, tempId)

    // 乐观更新 UI
    store.dispatch('topic/setCurrentTopic', tempTopic)
    TopicCacheService.addTopicToCache(conversationId, tempTopic)

    // 尝试通过 API 创建
    try {
      if (ChatApi && ChatApi.createTopic) {
        const res = await ChatApi.createTopic(topicName, conversationId)
        if (res && res.data && res.data.seq && res.data.seq.message) {
          const createdTopicData = res.data.seq.message.create_topic
          if (createdTopicData) {
            const newTopicId = createdTopicData.id
            const newTopic = new Topic(createdTopicData)

            // 替换临时话题
            store.dispatch('topic/replaceTopic', { oldTopicId: tempId, newTopic })
            store.dispatch('conversation/updateConversationCurrentTopicId', {
              conversationId,
              topicId: newTopicId,
            })

            await TopicDbService.addTopicToDB(newTopic)
          }
        }
      } else {
        // 降级：本地模式 — 保留临时话题在列表
        store.dispatch('topic/updateTopic', {
          topicId: tempId,
          updates: { name: topicName || '新话题' },
        })
        store.dispatch('conversation/updateConversationCurrentTopicId', {
          conversationId,
          topicId: tempId,
        })
        await TopicDbService.addTopicToDB(tempTopic)
      }
    } catch (e) {
      console.warn('[TopicService] createTopic API failed, using local mode:', e)
      // API 失败时保留临时话题
      store.dispatch('conversation/updateConversationCurrentTopicId', {
        conversationId,
        topicId: tempId,
      })
    }

    return this.fetchTopicList(store)
  }

  /**
   * 更新话题名称
   * 对齐原版 updateTopic
   * @param {string} topicId
   * @param {string} topicName
   * @param {import('vuex').Store} store
   */
  async updateTopic(topicId, topicName, store) {
    const conv = store.state.conversation.currentConversation
    const conversationId = conv ? conv.id : this.lastConversationId

    if (!conversationId) {
      console.error('[TopicService] updateTopic: no conversationId')
      return Promise.reject(new Error('conversationId not found'))
    }

    // 乐观更新 UI
    store.dispatch('topic/updateTopic', {
      topicId,
      updates: { name: topicName },
    })

    try {
      if (ChatApi && ChatApi.updateTopic) {
        await ChatApi.updateTopic(conversationId, topicId, topicName)
      }
    } catch (e) {
      console.warn('[TopicService] updateTopic API failed:', e)
    }

    // 更新 IndexedDB
    await TopicDbService.updateTopic(topicId, conversationId, { name: topicName })

    return this.fetchTopicList(store)
  }

  /**
   * AI 自动生成话题名
   * 对齐原版 getAndSetMagicTopicName
   * @param {string} topicId
   * @param {boolean} force — 是否强制更新
   * @param {import('vuex').Store} store
   */
  async getAndSetMagicTopicName(topicId, force, store) {
    const conv = store.state.conversation.currentConversation
    const conversationId = conv ? conv.id : this.lastConversationId

    if (!conversationId) {
      return Promise.reject(new Error('conversationId not found'))
    }

    // 非 AI 会话不调用
    if (conv && !conv.isAiConversation) return Promise.resolve()

    // 已有名字且非强制 → 跳过
    const existingTopic = store.getters['topic/getTopic'](topicId)
    if (existingTopic && existingTopic.name !== '新话题' && !force) {
      return Promise.resolve()
    }

    try {
      if (ChatApi && ChatApi.getMagicTopicName) {
        const res = await ChatApi.getMagicTopicName(conversationId, topicId)
        if (res && res.name) {
          return this.updateTopic(topicId, res.name, store)
        }
      }
    } catch (e) {
      console.warn('[TopicService] getMagicTopicName failed:', e)
    }

    return Promise.resolve()
  }

  /**
   * 删除话题
   * 对齐原版 removeTopic
   * @param {string} deleteTopicId
   * @param {import('vuex').Store} store
   */
  async removeTopic(deleteTopicId, store) {
    const conv = store.state.conversation.currentConversation
    const conversationId = conv ? conv.id : this.lastConversationId

    if (!conversationId) {
      console.error('[TopicService] removeTopic: no conversationId')
      return
    }

    // 获取删除前的索引和下一个话题
    const currentTopic = store.state.topic.currentTopic
    const nextTopicId = currentTopic && currentTopic.id !== deleteTopicId
      ? currentTopic.id
      : undefined

    // 如果当前话题是被删除的，切换话题
    if (conv.current_topic_id === deleteTopicId) {
      if (nextTopicId && nextTopicId !== deleteTopicId) {
        store.dispatch('conversation/updateConversationCurrentTopicId', {
          conversationId,
          topicId: nextTopicId,
        })
      } else {
        // 清空当前话题
        store.dispatch('conversation/updateConversationCurrentTopicId', {
          conversationId,
          topicId: undefined,
        })
      }
    }

    // 乐观删除 UI
    store.dispatch('topic/removeTopic', deleteTopicId)
    await TopicDbService.deleteTopic(deleteTopicId, conversationId)

    // 尝试调用 API
    try {
      if (ChatApi && ChatApi.deleteTopic) {
        await ChatApi.deleteTopic(conversationId, deleteTopicId)
      }
    } catch (e) {
      console.warn('[TopicService] deleteTopic API failed:', e)
    }

    return this.fetchTopicList(store)
  }

  /**
   * 切换当前话题
   * 对齐原版 setCurrentConversationTopic
   * @param {string} topicId
   * @param {import('vuex').Store} store
   */
  setCurrentConversationTopic(topicId, store) {
    const conv = store.state.conversation.currentConversation
    const conversationId = conv ? conv.id : this.lastConversationId

    if (!conversationId) {
      console.warn('[TopicService] setCurrentConversationTopic: no conversationId')
      return
    }

    store.dispatch('conversation/updateConversationCurrentTopicId', {
      conversationId,
      topicId,
    })
  }

  /**
   * 获取话题名称
   * @param {string} topicId
   * @param {import('vuex').Store} store
   * @returns {string|undefined}
   */
  getTopicName(topicId, store) {
    const topic = store.getters['topic/getTopic'](topicId)
    return topic ? topic.name : undefined
  }

  /**
   * 重置服务状态
   */
  reset(store) {
    this.lastConversationId = undefined
    store.dispatch('topic/reset')
  }
}

export default new ChatTopicService()
