const STORAGE_KEY = 'magic_pending_send'

/** 同页内存兜底，避免 sessionStorage 读写时序问题 */
let memoryPending = null

function readPending(projectId, topicId) {
  void topicId
  if (memoryPending && memoryPending.projectId === projectId && memoryPending.text) {
    return memoryPending
  }
  try {
    const raw = sessionStorage.getItem(STORAGE_KEY)
    if (!raw) return null
    const pending = JSON.parse(raw)
    if (!pending || pending.projectId !== projectId || !pending.text) {
      return null
    }
    return pending
  } catch (e) {
    return null
  }
}

/**
 * 首页创建对话后暂存首条消息，项目聊天页加载后自动发送（D20：只认 projectId）
 * @param {{ projectId: string, topicId?: string, text: string, skill?: string, mentions?: object[], attachments?: object[] }} payload
 */
export function stashPendingTopicSend(payload) {
  if (!payload || !payload.projectId) return
  const normalized = {
    ...payload,
    topicId: payload.topicId || payload.projectId,
  }
  memoryPending = normalized
  try {
    sessionStorage.setItem(STORAGE_KEY, JSON.stringify(normalized))
  } catch (e) {
    console.warn('[pendingTopicSend] stash failed:', e)
  }
}

/**
 * 是否仍有待发送的首页消息（不消费）
 */
export function hasPendingTopicSend(projectId, topicId) {
  return !!readPending(projectId, topicId)
}

/**
 * @returns {object|null}
 */
export function consumePendingTopicSend(projectId, topicId) {
  const pending = readPending(projectId, topicId)
  if (!pending) return null
  memoryPending = null
  try {
    sessionStorage.removeItem(STORAGE_KEY)
  } catch (e) {
    // ignore
  }
  return pending
}
