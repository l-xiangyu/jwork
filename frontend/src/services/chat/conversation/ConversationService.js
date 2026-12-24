/**
 * ConversationService — 对话核心服务
 * 1:1 对齐原版 services/chat/conversation/ConversationService.ts (876行)
 *
 * 核心职责：
 *   - init (从缓存/DB/API 初始化对话数据)
 *   - switchConversation (切换对话 + 副作用)
 *   - refreshConversationData (从API刷新)
 *   - updateTopStatus / notDisturbConversation
 *   - createConversation
 *   - deleteConversation / deleteConversations
 *   - updateLastReceiveMessage
 *   - switchTopic
 *   - cacheConversationSiderbarGroups
 */

import store from '@/store'
import Conversation from '@/models/chat/conversation'
import ConversationCacheService from './ConversationCacheService'
import ConversationDbService from './ConversationDbService'
import { getConversationGroupKey } from '@/utils/chat'
import { ConversationGroupKey, ConversationStatus } from '@/constants/chat'

class ConversationService {
  constructor() {
    /** @type {string|undefined} */
    this.magicId = undefined
    /** @type {string|undefined} */
    this.organizationCode = undefined
    /** @type {boolean} */
    this.switching = false
  }

  /**
   * 初始化对话数据
   * 对齐原版 init(userInfo)
   */
  async init(userInfo) {
    this.magicId = userInfo.magic_id
    this.organizationCode = userInfo.organization_code

    // 尝试从 localStorage 缓存加载
    const cache = ConversationCacheService.getCacheConversationSiderbarGroups(
      userInfo.magic_id,
      userInfo.organization_code,
    )

    if (cache) {
      store.dispatch('conversationSidebar/setConversationSidebarGroups', cache)
      try {
        await this.loadConversationsFromDB(userInfo.user_id)
      } catch (error) {
        console.error('loadConversationsFromDB error', error)
        await this.refreshConversationData()
      }
    } else {
      await this.refreshConversationData()
    }
  }

  /**
   * 从 IndexedDB 加载对话
   * 对齐原版 loadConversationsFromDB
   */
  async loadConversationsFromDB(userId) {
    if (!this.organizationCode || !userId) return

    const conversations = await ConversationDbService.loadNormalConversationsFromDB(
      this.organizationCode,
      userId,
    )

    if (conversations && conversations.length) {
      const conversationList = conversations.map((item) => new Conversation(item))
      store.dispatch('conversation/setConversations', conversationList)

      // 设置当前对话（上次会话或第一个）
      const lastId = localStorage.getItem(`last_conversation_${this.magicId}_${this.organizationCode}`)
      const lastConv = lastId && store.state.conversation.conversations[lastId]
      const firstConv = conversationList[0]

      if (lastConv) {
        store.dispatch('conversation/setCurrentConversation', lastConv)
      } else if (firstConv) {
        store.dispatch('conversation/setCurrentConversation', firstConv)
      }

      this.calcSidebarConversations()

      // 后台刷新最新数据
      this.refreshConversationData(conversationList)
    }
  }

  /**
   * 刷新对话数据
   * 对齐原版 refreshConversationData
   */
  async refreshConversationData(conversationList) {
    // TODO: 调用真实 API — ChatApi.getConversationList
    // 当前对接真实后端前，返回空数组
    console.log('[ConversationService] refreshConversationData — 待接入 API')
    return
  }

  /**
   * 计算侧边栏分组并缓存
   * 对齐原版 calcSidebarConversations
   */
  calcSidebarConversations() {
    const { conversations } = store.state.conversation
    const result = store.dispatch('conversation/calcSidebarConversations', {
      ids: Object.keys(conversations),
      conversations,
    })

    // 将结果设置到 sidebar store
    if (result) {
      Object.entries(result).forEach(([key, value]) => {
        store.dispatch('conversationSidebar/updateConversationSiderbarGroups', {
          groupKey: key,
          ids: value,
        })
      })
    }

    ConversationCacheService.cacheConversationSiderbarGroups(
      this.magicId,
      this.organizationCode,
      store.state.conversationSidebar.conversationSiderbarGroups,
    )
  }

  /**
   * 切换对话
   * 对齐原版 switchConversation
   */
  switchConversation(conversation) {
    if (!conversation) {
      store.dispatch('conversation/setCurrentConversation', undefined)
      return
    }

    const currentConv = store.state.conversation.currentConversation
    if ((currentConv && currentConv.id) === conversation.id) {
      return // 已是当前对话
    }

    if (this.switching) return
    this.switching = true

    try {
      store.dispatch('conversation/setCurrentConversation', conversation)

      // 保存最后对话
      if (this.magicId && this.organizationCode) {
        localStorage.setItem(
          `last_conversation_${this.magicId}_${this.organizationCode}`,
          conversation.id,
        )
      }
    } catch (error) {
      console.error('switchConversation error', error)
    } finally {
      this.switching = false
    }
  }

  /**
   * 更新置顶状态
   * 对齐原版 updateTopStatus / setTopStatus
   */
  async setTopStatus(conversationId, isTop) {
    // TODO: ChatApi.topConversation(conversationId, isTop)
    store.dispatch('conversation/updateTopStatus', { conversationId, isTop })
    await ConversationDbService.updateTopStatus(conversationId, isTop)
    this.cacheSiderbarGroups()
  }

  /**
   * 设置免打扰
   * 对齐原版 setNotDisturbStatus
   */
  async setNotDisturbStatus(conversationId, isNotDisturb) {
    // TODO: ChatApi.muteConversation(conversationId, isNotDisturb)
    store.dispatch('conversation/updateConversationDisturbStatus', {
      conversationId,
      isNotDisturb,
    })
    await ConversationDbService.updateNotDisturbStatus(conversationId, isNotDisturb)
  }

  /**
   * 添加新对话
   * 对齐原版 addNewConversation
   */
  addNewConversation(conversationData) {
    const newConv = store.dispatch('conversation/addNewConversation', conversationData)
    this.cacheSiderbarGroups()
    ConversationDbService.addConversationsToDB([newConv])
    return newConv
  }

  /**
   * 删除对话
   * 对齐原版 deleteConversation
   */
  deleteConversation(conversationId) {
    if (!conversationId) return
    const nextId = store.dispatch('conversation/removeConversation', conversationId)

    // 如果删除的是当前对话，切换到下一个
    const currentConv = store.state.conversation.currentConversation
    if (!(currentConv && currentConv.id) || currentConv.id === conversationId) {
      if (nextId) {
        const nextConv = store.state.conversation.conversations[nextId]
        if (nextConv) {
          this.switchConversation(nextConv)
        }
      }
    }

    this.cacheSiderbarGroups()
    ConversationDbService.deleteConversation(conversationId)
  }

  /**
   * 批量删除
   * 对齐原版 deleteConversations
   */
  deleteConversations(conversationIds) {
    if (!conversationIds.length) return
    store.dispatch('conversation/removeConversations', conversationIds)
    this.cacheSiderbarGroups()
    ConversationDbService.deleteConversations(conversationIds)
  }

  /**
   * 更新最后一条消息
   * 对齐原版 updateLastReceiveMessage
   */
  updateLastReceiveMessage(conversationId, message) {
    if (!conversationId || !(message && message.text)) return

    const conv = store.state.conversation.conversations[conversationId]
    if (!conv) return

    // 如果 seq_id 更小，不更新
    var lrm = conv.last_receive_message
    if (lrm && lrm.seq_id && message.seq_id && lrm.seq_id >= message.seq_id) {
      return
    }

    store.dispatch('conversation/updateConversationLastMessage', {
      conversationId,
      message,
    })

    // 更新数据库
    ConversationDbService.updateConversation(conversationId, {
      last_receive_message: message,
      last_receive_message_time: Math.max(message.time, conv.last_receive_message_time),
    })
  }

  /**
   * 更新对话状态
   * 对齐原版 updateConversationStatus
   */
  updateConversationStatus(conversationId, status) {
    if (!conversationId) return
    store.dispatch('conversation/updateConversationStatus', { conversationId, status })
    ConversationDbService.updateStatus(conversationId, status)
  }

  /**
   * 缓存侧边栏分组
   */
  cacheSiderbarGroups() {
    ConversationCacheService.cacheConversationSiderbarGroups(
      this.magicId,
      this.organizationCode,
      store.state.conversationSidebar.conversationSiderbarGroups,
    )
  }

  /**
   * 重置
   * 对齐原版 reset
   */
  reset() {
    store.dispatch('conversationSidebar/resetConversationSidebarGroups')
    store.dispatch('conversation/reset')
    this.magicId = undefined
    this.organizationCode = undefined
  }
}

// 单例导出 (对齐原版 export default new ConversationService())
export default new ConversationService()
