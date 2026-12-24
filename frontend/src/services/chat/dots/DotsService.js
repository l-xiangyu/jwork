/**
 * DotsService — 红点服务协调器
 * 1:1 对齐原版 services/chat/dots/DotsService.ts (28行)
 *
 * 统一管理三级红点（组织级 + 对话级 + 话题级）的增减操作
 * 对外暴露两个接口：addConversationUnreadDots / reduceTopicUnreadDots
 */

import ConversationDotsService from './ConversationDotsService'
import OrganizationDotsService from './OrganizationDotsService'

export default {
  /**
   * 增加会话未读数量（组织级 + 对话级 + 话题级）
   * 对齐原版 DotsService.addConversationUnreadDots
   *
   * @param {string} organizationId 组织编码
   * @param {string} conversationId 会话 ID
   * @param {string} topicId 话题 ID
   * @param {string} seqId 消息序列号（用于去重）
   * @param {number} dots 增加数量
   */
  addConversationUnreadDots(organizationId, conversationId, topicId, seqId, dots) {
    ConversationDotsService.addUnreadDots(conversationId, topicId, dots)
    OrganizationDotsService.addOrganizationDot(organizationId, seqId, dots)
  },

  /**
   * 减少话题未读数量（组织级 + 对话级 + 话题级）
   * 对齐原版 DotsService.reduceTopicUnreadDots
   *
   * @param {string} organizationId 组织编码
   * @param {string} conversationId 会话 ID
   * @param {string} topicId 话题 ID
   * @param {number} dots 减少数量
   */
  reduceTopicUnreadDots(organizationId, conversationId, topicId, dots) {
    ConversationDotsService.reduceUnreadDots(conversationId, topicId, dots)
    OrganizationDotsService.reduceOrganizationDot(organizationId, dots)
  },
}
