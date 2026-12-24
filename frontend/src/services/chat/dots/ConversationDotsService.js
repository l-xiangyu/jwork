/**
 * ConversationDotsService — 会话/话题红点服务
 * 1:1 对齐原版 services/chat/dots/ConversationDotsService.ts (131行)
 *
 * 核心逻辑：
 * - shouldAddUnreadDots: 当前正在查看的对话+话题不增加红点
 * - addUnreadDots: 增加 conv/topic 红点 + 更新 DB
 * - reduceUnreadDots: 减少 conv/topic 红点 + 更新 DB
 * - resetUnreadDots: 重置指定对话所有红点
 */

import store from '@/store'
import ConversationDbServices from '@/services/chat/conversation/ConversationDbService'

/**
 * 判断是否应该增加未读数
 * 对齐原版 ConversationDotsService.shouldAddUnreadDots
 *
 * 如果用户当前正在查看对应对话和话题，则不增加红点
 *
 * @param {string} conversationId 消息所属对话 ID
 * @param {string} topicId 消息所属话题 ID
 * @returns {boolean}
 */
function shouldAddUnreadDots(conversationId, topicId) {
  const state = store.state.conversation
  const currentConversation = state.currentConversation
  if (!currentConversation) return true

  return currentConversation.id !== conversationId || currentConversation.current_topic_id !== topicId
}

class ConversationDotsService {
  /**
   * 增加未读消息数量（会话 + 话题）
   * 对齐原版 addUnreadDots(conversationId, topicId, dots)
   *
   * @param {string} conversationId 会话 ID
   * @param {string} topicId 话题 ID
   * @param {number} dots 增加数量
   */
  async addUnreadDots(conversationId, topicId, dots) {
    if (!conversationId) return

    if (shouldAddUnreadDots(conversationId, topicId)) {
      // 先尝试从 store 中获取会话
      const conversation = store.state.conversation.conversations[conversationId]

      if (conversation) {
        store.dispatch('conversation/addConversationDots', { conversationId, dots })
        store.dispatch('conversation/addTopicUnreadDots', { conversationId, topicId, dots })

        setTimeout(() => {
          const count = conversation.unread_dots
          console.log(
            'ConversationDotsService addUnreadDots',
            conversationId,
            topicId,
            dots,
            count,
          )

          // 更新数据库
          const topicUnreadDots = conversation.topic_unread_dots
            ? Object.fromEntries(
              Array.from(conversation.topic_unread_dots.entries())
            )
            : {}

          ConversationDbServices.updateUnreadDots(conversationId, count, topicUnreadDots)
        }, 0)
      } else {
        // 会话不在 store 中，从 DB 加载后更新
        ConversationDbServices.getConversation(conversationId).then((dbConv) => {
          if (dbConv) {
            const topicUnreadDots = {}
            if (dbConv.topic_unread_dots) {
              Object.assign(topicUnreadDots, dbConv.topic_unread_dots)
            }
            topicUnreadDots[topicId] = (topicUnreadDots[topicId] || 0) + dots

            ConversationDbServices.updateUnreadDots(
              conversationId,
              (dbConv.unread_dots || 0) + dots,
              topicUnreadDots,
            )
          }
        })
      }
    }
  }

  /**
   * 减少话题未读数量
   * 对齐原版 reduceUnreadDots(conversationId, topicId, dots)
   *
   * @param {string} conversationId 会话 ID
   * @param {string} topicId 话题 ID
   * @param {number} dots 减少数量
   */
  reduceUnreadDots(conversationId, topicId, dots) {
    if (!conversationId) return

    store.dispatch('conversation/reduceTopicUnreadDots', { conversationId, topicId, dots })
    store.dispatch('conversation/reduceConversationDots', { conversationId, dots })

    // 更新数据库
    const conversation = store.state.conversation.conversations[conversationId]
    if (conversation) {
      ConversationDbServices.updateUnreadDots(
        conversationId,
        conversation.unread_dots,
        Object.fromEntries(
          Array.from(conversation.topic_unread_dots.entries()),
        ),
      )
    }
  }

  /**
   * 重置话题未读数量
   * 对齐原版 resetUnreadDots(conversationId)
   *
   * @param {string} conversationId 会话 ID
   */
  resetUnreadDots(conversationId) {
    if (!conversationId) return

    store.dispatch('conversation/resetConversationDots', conversationId)

    const conversation = store.state.conversation.conversations[conversationId]
    if (conversation) {
      conversation.resetAllTopicUnreadDots()
      ConversationDbServices.updateConversation(conversationId, {
        unread_dots: 0,
        topic_unread_dots: {},
      })
    }
  }
}

export default new ConversationDotsService()
