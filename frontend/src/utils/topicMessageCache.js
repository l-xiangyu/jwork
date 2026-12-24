/**
 * 话题消息本地缓存 — 复制话题后在新话题路由加载前暂存消息切片
 */
const PREFIX = 'topic_messages_cache:'

/** @param {string} topicId @param {object[]} messages */
export function setTopicMessagesCache(topicId, messages) {
  if (!topicId) return
  try {
    sessionStorage.setItem(PREFIX + topicId, JSON.stringify(messages || []))
  } catch (e) {
    // ignore quota errors
  }
}

/** @param {string} topicId @returns {object[]|null} */
export function getTopicMessagesCache(topicId) {
  if (!topicId) return null
  try {
    const raw = sessionStorage.getItem(PREFIX + topicId)
    if (!raw) return null
    const parsed = JSON.parse(raw)
    return Array.isArray(parsed) ? parsed : null
  } catch (e) {
    return null
  }
}

/** @param {string} topicId */
export function clearTopicMessagesCache(topicId) {
  if (!topicId) return
  try {
    sessionStorage.removeItem(PREFIX + topicId)
  } catch (e) {
    // ignore
  }
}
