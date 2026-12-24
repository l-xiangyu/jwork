/**
 * 话题页 /api/chat SSE 中止注册表 — 按 projectId:topicId 隔离
 */

let activeSessionKey = null
let activeAbortController = null

export function registerTopicChatAbort(sessionKey, controller) {
  activeSessionKey = sessionKey || null
  activeAbortController = controller || null
}

export function clearTopicChatAbort(sessionKey) {
  if (sessionKey && activeSessionKey !== sessionKey) return
  activeSessionKey = null
  activeAbortController = null
}

export function abortTopicChat(sessionKey) {
  if (!sessionKey || sessionKey !== activeSessionKey || !activeAbortController) {
    return false
  }
  activeAbortController.abort()
  return true
}
