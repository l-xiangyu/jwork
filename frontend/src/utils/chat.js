/**
 * 对话模块工具函数
 * 1:1 对齐原版:
 *   - stores/chatNew/helpers/conversation.ts (isAiConversation)
 *   - services/chat/conversation/utils.ts (getConversationGroupKey, getSlicedText)
 *   - utils/modules/chat.ts (titleWithCount)
 *   - pages/chatNew/components/ChatSubSider/utils.tsx (getLastMessage, getMessageText)
 */

import { MessageReceiveType, ConversationGroupKey } from '@/constants/chat'

/**
 * 判断是否是 AI 会话
 * 对齐原版 stores/chatNew/helpers/conversation.ts isAiConversation
 */
export function isAiConversation(receiveType) {
  return receiveType === MessageReceiveType.Ai
}

/**
 * 获取会话分组键
 * 对齐原版 services/chat/conversation/utils.ts getConversationGroupKey
 */
export function getConversationGroupKey(conversation) {
  if (!conversation) return ConversationGroupKey.Other
  switch (conversation.receive_type) {
    case MessageReceiveType.User:
      return ConversationGroupKey.User
    case MessageReceiveType.Ai:
      return ConversationGroupKey.AI
    case MessageReceiveType.Group:
      return ConversationGroupKey.Group
    default:
      return ConversationGroupKey.Other
  }
}

/**
 * 标题 + 数量格式化
 * 对齐原版 utils/modules/chat.ts titleWithCount
 */
export function titleWithCount(title, count) {
  if (!count) return title
  return `${title} (${count})`
}

/**
 * 格式化相对时间
 * 对齐原版 utils/string.ts formatRelativeTime
 * @param {number} timestamp Unix 秒
 */
export function formatRelativeTime(timestamp) {
  if (!timestamp) return ''
  const now = Date.now()
  const diff = now - timestamp * 1000
  const seconds = Math.floor(diff / 1000)
  const minutes = Math.floor(seconds / 60)
  const hours = Math.floor(minutes / 60)
  const days = Math.floor(hours / 24)

  if (seconds < 60) return '刚刚'
  if (minutes < 60) return `${minutes}分钟前`
  if (hours < 24) return `${hours}小时前`
  if (days < 7) return `${days}天前`

  const date = new Date(timestamp * 1000)
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  if (year === new Date().getFullYear()) {
    return `${month}-${day}`
  }
  return `${year}-${month}-${day}`
}

/** ISO 字符串或 Unix 时间戳 → Unix 秒 */
export function toUnixSeconds(value) {
  if (value == null || value === '') return 0
  if (typeof value === 'number') {
    return value > 1e12 ? Math.floor(value / 1000) : Math.floor(value)
  }
  const ms = Date.parse(String(value))
  return Number.isNaN(ms) ? 0 : Math.floor(ms / 1000)
}

/** 项目 updatedAt（ISO 或 Unix）→ 相对时间文案 */
export function formatRelativeTimeFromValue(value) {
  const ts = toUnixSeconds(value)
  return ts ? formatRelativeTime(ts) : ''
}

/**
 * 获取用户名（从 userInfo 对象）
 * 对齐原版 utils/modules/chat.ts getUserName
 */
export function getUserName(userInfo) {
  if (!userInfo) return '未知用户'
  return userInfo.nick_name || userInfo.name || userInfo.user_name || '未知用户'
}
