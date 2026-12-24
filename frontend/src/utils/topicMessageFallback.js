import { getUserName } from '@/utils/chat'

/** 对齐原版 superMagicMessageListFallback.description */
export const TOPIC_FALLBACK_DESCRIPTION =
  '您可以在这里随时与我对话或告知我需要执行的任务。'

/**
 * 解析当前登录用户显示名
 * 对齐原版 MessageListFallback：nickname || user_id
 */
export function resolveTopicFallbackUserName() {
  try {
    const raw = localStorage.getItem('user')
    if (raw) {
      const parsed = JSON.parse(raw)
      const name = getUserName(parsed)
      if (name && name !== '未知用户') return name
      if (parsed.user_id) return String(parsed.user_id)
    }
  } catch (e) {
    /* ignore */
  }
  return 'JAI'
}

/**
 * 构建空态问候语（打字机文本）
 * 对齐原版 superMagicMessageListFallback.greeting = "嗨，{{userName}}"
 */
export function buildTopicFallbackGreeting(userName) {
  const resolved = userName || resolveTopicFallbackUserName()
  return `嗨，${resolved}`
}
