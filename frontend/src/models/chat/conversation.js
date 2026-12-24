/**
 * Conversation 模型
 * 1:1 对齐原版 models/chat/conversation/index.ts (339行)
 *
 * 核心属性：id, receive_type, receive_id, is_top, is_not_disturb,
 *   last_receive_message, unread_dots, topic_unread_dots, receive_inputting
 *
 * 核心方法：setLastReceiveMessageAndLastReceiveTime, setCurrentTopicId,
 *   addUnreadDots/reduceUnreadDots/resetUnreadDots,
 *   addTopicUnreadDots/reduceTopicUnreadDots,
 *   setReceiveInputting, updateFromRemote, toObject
 *
 * 计算属性：isAiConversation, isGroupConversation, isReceiveInputting
 */

import { isAiConversation } from '@/utils/chat'
import { MessageReceiveType } from '@/constants/chat'

export default class Conversation {
  /**
   * @param {import('./types').ConversationObject|import('./types').ConversationFromService} data
   */
  constructor(data = {}) {
    /** @type {string} 会话ID */
    this.id = data.id || ''
    /** @type {string} 用户ID */
    this.user_id = data.user_id || ''
    /** @type {number} 接收类型 (1=User, 2=Group, 3=Ai) */
    this.receive_type = data.receive_type || 0
    /** @type {string} 接收者ID */
    this.receive_id = data.receive_id || ''
    /** @type {string} 接收组织编码 */
    this.receive_organization_code = data.receive_organization_code || ''
    /** @type {0|1} 是否免打扰 */
    this.is_not_disturb = data.is_not_disturb || 0
    /** @type {0|1} 是否置顶 */
    this.is_top = data.is_top || 0
    /** @type {number} 是否标记 */
    this.is_mark = data.is_mark || 0
    /** @type {*} 额外信息 */
    this.extra = data.extra || null
    /** @type {number} 状态 */
    this.status = data.status || 1
    /** @type {import('./types').LastReceiveMessage|undefined} 最后一条消息 */
    this.last_receive_message = data.last_receive_message || undefined
    /** @type {boolean} 话题面板是否默认打开 */
    this.topic_default_open = data.topic_default_open !== undefined
      ? data.topic_default_open
      : isAiConversation(data.receive_type)
    /** @type {string} 用户组织编码 */
    this.user_organization_code = data.user_organization_code || ''
    /** @type {string} 当前话题ID */
    this.current_topic_id = data.current_topic_id || ''
    /** @type {number} 未读消息数量 */
    this.unread_dots = data.unread_dots || 0
    /** @type {Map<string, number>} 话题未读数量 */
    this.topic_unread_dots = data.topic_unread_dots
      ? new Map(Object.entries(data.topic_unread_dots))
      : new Map()
    /** @type {Map<string, boolean>} 会话输入状态 */
    this.receive_inputting = data.receive_inputting
      ? new Map(Object.entries(data.receive_inputting))
      : new Map()
    /** @type {number} 最后一条消息时间 */
    this.last_receive_message_time = data.last_receive_message_time || 0
  }

  // ============ 计算属性 ============

  /** 是否是AI会话 (对齐原版 isAiConversation getter) */
  get isAiConversation() {
    return isAiConversation(this.receive_type)
  }

  /** 是否是群聊 (对齐原版 isGroupConversation getter) */
  get isGroupConversation() {
    return this.receive_type === MessageReceiveType.Group
  }

  /** 是否正在输入 (对齐原版 isReceiveInputting getter) */
  get isReceiveInputting() {
    return this.receive_inputting.get(this.current_topic_id) || false
  }

  // ============ 操作方法 ============

  /** 置顶 (对齐原版 top()) */
  top() {
    this.is_top = 1
  }

  /** 取消置顶 (对齐原版 unTop()) */
  unTop() {
    this.is_top = 0
  }

  /** 设置话题面板默认打开 (对齐原版 setTopicDefaultOpen) */
  setTopicDefaultOpen(open) {
    this.topic_default_open = open
  }

  /** 获取最大消息时间 (对齐原版 getLastMessageTime) */
  getLastMessageTime(messageTime) {
    return Math.max(messageTime, this.last_receive_message_time)
  }

  /** 设置最后一条消息和时间 (对齐原版 setLastReceiveMessageAndLastReceiveTime) */
  setLastReceiveMessageAndLastReceiveTime(message) {
    this.last_receive_message = message
    this.last_receive_message_time = this.getLastMessageTime(message ? message.time : 0)
  }

  /** 设置当前话题ID (对齐原版 setCurrentTopicId) */
  setCurrentTopicId(topicId) {
    this.current_topic_id = topicId
  }

  /** 设置免打扰 (对齐原版 setNotDisturb) */
  setNotDisturb(isNotDisturb) {
    this.is_not_disturb = isNotDisturb
  }

  /** 隐藏会话 (对齐原版 hidden()) */
  hidden() {
    this.status = 2 // ConversationStatus.Hidden
  }

  /** 增加未读红点 (对齐原版 addUnreadDots) */
  addUnreadDots(dots = 1) {
    this.unread_dots += dots
  }

  /** 减少未读红点 (对齐原版 reduceUnreadDots) */
  reduceUnreadDots(dots = 1) {
    this.unread_dots = Math.max(this.unread_dots - dots, 0)
  }

  /** 重置未读红点 (对齐原版 resetUnreadDots) */
  resetUnreadDots() {
    this.unread_dots = 0
  }

  /** 设置状态 (对齐原版 setStatus) */
  setStatus(status) {
    this.status = status
  }

  /** 增加话题未读数量 (对齐原版 addTopicUnreadDots) */
  addTopicUnreadDots(topicId, dots = 1) {
    const current = this.topic_unread_dots.get(topicId) || 0
    this.topic_unread_dots.set(topicId, current + dots)
  }

  /** 减少话题未读数量 (对齐原版 reduceTopicUnreadDots) */
  reduceTopicUnreadDots(topicId, dots = 1) {
    const current = this.topic_unread_dots.get(topicId) || 0
    this.topic_unread_dots.set(topicId, Math.max(current - dots, 0))
  }

  /** 重置指定话题未读 (对齐原版 resetTopicUnreadDots) */
  resetTopicUnreadDots(topicId, num = 0) {
    this.topic_unread_dots.set(topicId, num)
  }

  /** 重置所有话题未读 (对齐原版 resetAllTopicUnreadDots) */
  resetAllTopicUnreadDots() {
    this.topic_unread_dots.clear()
  }

  /** 设置输入状态 (对齐原版 setReceiveInputting) */
  setReceiveInputting(topicId, inputting) {
    this.receive_inputting.set(topicId, inputting)
  }

  /** 从远程数据更新 (对齐原版 updateFromRemote) */
  updateFromRemote(data) {
    if (!data) return
    this.id = data.id || this.id
    this.user_id = data.user_id || this.user_id
    this.receive_type = data.receive_type !== undefined ? data.receive_type : this.receive_type
    this.receive_id = data.receive_id || this.receive_id
    this.receive_organization_code = data.receive_organization_code || this.receive_organization_code
    this.is_not_disturb = data.is_not_disturb !== undefined ? data.is_not_disturb : this.is_not_disturb
    this.is_top = data.is_top !== undefined ? data.is_top : this.is_top
    this.is_mark = data.is_mark !== undefined ? data.is_mark : this.is_mark
    this.extra = data.extra !== undefined ? data.extra : this.extra
    this.status = data.status !== undefined ? data.status : this.status
    this.user_organization_code = data.user_organization_code || this.user_organization_code
  }

  /** 导出为纯对象 (对齐原版 toObject()) */
  toObject() {
    return {
      id: this.id,
      user_id: this.user_id,
      receive_type: this.receive_type,
      receive_id: this.receive_id,
      receive_organization_code: this.receive_organization_code,
      is_not_disturb: this.is_not_disturb,
      is_top: this.is_top,
      is_mark: this.is_mark,
      extra: this.extra,
      status: this.status,
      last_receive_message: this.last_receive_message,
      topic_default_open: this.topic_default_open,
      user_organization_code: this.user_organization_code,
      current_topic_id: this.current_topic_id,
      unread_dots: this.unread_dots,
      topic_unread_dots: Object.fromEntries(this.topic_unread_dots),
      receive_inputting: Object.fromEntries(this.receive_inputting),
      last_receive_message_time: this.last_receive_message_time,
    }
  }
}
