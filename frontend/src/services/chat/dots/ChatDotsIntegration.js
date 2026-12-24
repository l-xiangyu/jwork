/**
 * ChatDotsIntegration — 红点系统集成适配器
 *
 * 提供三个钩子函数，供已完成的子功能（WebSocket、消息列表、对话切换）调用，
 * 将红点逻辑接入现有消息管道，无需重构已完成代码。
 *
 * 集成点：
 * 1. onNewMessageReceive → WebSocket 消息接收时调用（增加红点）
 * 2. onConversationSwitch → 切换对话/话题时调用（清除红点）
 * 3. onMessageRead → 消息已读时调用（减少红点）
 */

import DotsService from './DotsService'
import ConversationDotsService from './ConversationDotsService'
import store from '@/store'

export const ChatDotsIntegration = {
  /**
   * 新消息到达时的红点处理
   * 在 WebSocket 消息处理器中调用
   *
   * 对齐原版 MessagePullService.applyMessages 中的红点逻辑：
   * - 消息所属组织非当前组织 → 增加组织红点
   * - 非当前对话或非当前话题 → 增加对话/话题红点
   *
   * @param {Object} message 新消息对象
   * @param {string} message.organization_code 消息所属组织编码
   * @param {string} message.conversation_id 消息所属对话 ID
   * @param {string} [message.topic_id] 消息所属话题 ID
   * @param {string} message.seq_id 消息序列号（用于组织红点去重）
   */
  onNewMessageReceive(message) {
    if (!message || !message.conversation_id) return

    const currentState = store.state.conversation
    const currentConv = currentState.currentConversation

    // 判断是否需要增加红点：不是当前对话或不是当前话题
    const isCurrentConversation = currentConv && currentConv.id === message.conversation_id
    const isCurrentTopic = isCurrentConversation &&
      currentConv.current_topic_id === (message.topic_id || '')

    if (!isCurrentConversation || !isCurrentTopic) {
      DotsService.addConversationUnreadDots(
        message.organization_code || '',
        message.conversation_id,
        message.topic_id || '',
        message.seq_id || '',
        1,
      )
    }
  },

  /**
   * 切换对话/话题时的红点处理
   * 在对话切换逻辑中调用
   *
   * 对齐原版 ConversationService 中的红点清除逻辑：
   * - 切换到某对话 → 清除该对话下所有话题的未读
   *
   * @param {string} conversationId 切换到的对话 ID
   * @param {Object} [options] 选项
   * @param {boolean} [options.resetAll=false] 是否重置所有话题未读
   */
  onConversationSwitch(conversationId, options = {}) {
    if (!conversationId) return

    const { resetAll = false } = options

    if (resetAll) {
      ConversationDotsService.resetUnreadDots(conversationId)
    } else {
      // 只清除对话级红点（保留话题级以便在不同话题间区分）
      store.dispatch('conversation/resetConversationDots', conversationId)
    }
  },

  /**
   * 消息已读/撤回时的红点处理
   * 在消息状态变更逻辑中调用
   *
   * 对齐原版 MessageService.flagMessageRevoked 中的红点逻辑：
   * - 消息从 Unread → Read 时减少红点
   *
   * @param {Object} options
   * @param {string} options.organizationCode 组织编码
   * @param {string} options.conversationId 对话 ID
   * @param {string} options.topicId 话题 ID
   * @param {number} [options.count=1] 减少数量
   */
  onMessageRead({ organizationCode, conversationId, topicId, count = 1 } = {}) {
    if (!conversationId) return

    DotsService.reduceTopicUnreadDots(
      organizationCode || '',
      conversationId,
      topicId || '',
      count,
    )
  },
}

export default ChatDotsIntegration
