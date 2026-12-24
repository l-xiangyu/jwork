/**
 * 对话页按 project+topic 隔离的内存会话快照
 * 对齐原版 superMagicStore.messages Map + setActiveTopicId
 */

const MAX_SESSIONS = 20

/** @type {Map<string, object>} */
const sessions = new Map()

export function buildTopicSessionKey(projectId, topicId) {
  if (!projectId || !topicId) return ''
  return projectId + ':' + topicId
}

export function createEmptyTopicPageSession() {
  return {
    messages: [],
    isSending: false,
    isStreamActive: false,
    showMessageLoading: false,
    historyPageToken: '',
    hasMoreHistory: false,
    isTopicMessagesReady: false,
    updatedAt: 0,
  }
}

function evictOldestSessionIfNeeded() {
  if (sessions.size < MAX_SESSIONS) return
  let oldestKey = ''
  let oldestTime = Infinity
  sessions.forEach((entry, key) => {
    if (entry.updatedAt < oldestTime) {
      oldestTime = entry.updatedAt
      oldestKey = key
    }
  })
  if (oldestKey) sessions.delete(oldestKey)
}

/**
 * @param {string} projectId
 * @param {string} topicId
 * @returns {object|null}
 */
export function getTopicPageSession(projectId, topicId) {
  const key = buildTopicSessionKey(projectId, topicId)
  if (!key) return null
  return sessions.get(key) || null
}

/**
 * @param {string} projectId
 * @param {string} topicId
 * @param {object} snapshot
 */
export function saveTopicPageSession(projectId, topicId, snapshot) {
  const key = buildTopicSessionKey(projectId, topicId)
  if (!key || !snapshot) return
  if (!sessions.has(key)) evictOldestSessionIfNeeded()
  sessions.set(key, {
    messages: Array.isArray(snapshot.messages) ? snapshot.messages.slice() : [],
    isSending: !!snapshot.isSending,
    isStreamActive: !!snapshot.isStreamActive,
    showMessageLoading: !!snapshot.showMessageLoading,
    historyPageToken: snapshot.historyPageToken || '',
    hasMoreHistory: !!snapshot.hasMoreHistory,
    isTopicMessagesReady: !!snapshot.isTopicMessagesReady,
    updatedAt: Date.now(),
  })
}

/**
 * @param {string} projectId
 * @param {string} topicId
 * @param {object} patch
 */
export function patchTopicPageSession(projectId, topicId, patch) {
  const key = buildTopicSessionKey(projectId, topicId)
  if (!key || !patch) return
  const prev = sessions.get(key) || createEmptyTopicPageSession()
  saveTopicPageSession(projectId, topicId, { ...prev, ...patch })
}

export function clearTopicPageSession(projectId, topicId) {
  const key = buildTopicSessionKey(projectId, topicId)
  if (key) sessions.delete(key)
}

export function clearAllTopicPageSessions() {
  sessions.clear()
}

/** @internal test helper */
export function __getTopicPageSessionCountForTest() {
  return sessions.size
}
