/**
 * 话题阅读进度服务 — 本地游标（已取消 super-agent read-progress API）
 */
import { TOPIC_STATUS } from '@/constants/topicSendFlow'

/** @param {unknown} value */
export function normalizeMessageSendTimeToMs(value) {
  if (value === null || value === undefined) return null
  const numericValue = typeof value === 'number' ? value : typeof value === 'string' ? Number(value) : NaN
  if (!Number.isFinite(numericValue) || numericValue <= 0) return null
  if (numericValue < 1e11) return Math.floor(numericValue * 1000)
  if (numericValue < 1e14) return Math.floor(numericValue)
  if (numericValue < 1e17) return Math.floor(numericValue / 1000)
  return Math.floor(numericValue / 1e6)
}

function formatReadAt(value) {
  const date = value ? new Date(value) : new Date()
  if (Number.isNaN(date.getTime())) return formatReadAt()
  const pad = (n) => String(n).padStart(2, '0')
  return (
    date.getFullYear() +
    '-' + pad(date.getMonth() + 1) +
    '-' + pad(date.getDate()) +
    ' ' + pad(date.getHours()) +
    ':' + pad(date.getMinutes()) +
    ':' + pad(date.getSeconds())
  )
}

function toCursorTimestamp(value) {
  if (!value) return 0
  const parsed = new Date(value.replace(' ', 'T'))
  return Number.isNaN(parsed.getTime()) ? 0 : parsed.getTime()
}

function areSameCursor(previousValue, nextValue) {
  return (
    previousValue.lastReadAtMs === nextValue.lastReadAtMs &&
    (previousValue.lastReadMessageId || '') === (nextValue.lastReadMessageId || '')
  )
}

function shouldSendCursorUpdate(previousValue, nextValue) {
  if (!previousValue) return true
  if (areSameCursor(previousValue, nextValue)) return false
  const previousMessageId = previousValue.lastReadMessageId || null
  const nextMessageId = nextValue.lastReadMessageId || null
  if (
    nextValue.lastReadAtMs === previousValue.lastReadAtMs &&
    previousMessageId &&
    !nextMessageId
  ) {
    return false
  }
  return true
}

export function isTopicTerminalTaskStatus(status) {
  if (!status) return false
  return status === TOPIC_STATUS.FINISHED || status === TOPIC_STATUS.ERROR
}

function normalizeCursor(payload) {
  if (!payload.topicId) return null
  if (!payload.lastReadAt && !payload.lastReadMessageId) return null
  const normalizedReadAt = formatReadAt(payload.lastReadAt)
  return {
    topicId: payload.topicId,
    lastReadAt: normalizedReadAt,
    lastReadMessageId: payload.lastReadMessageId || null,
    lastReadAtMs: toCursorTimestamp(normalizedReadAt),
    allowWithoutUnreadCheck: payload.allowWithoutUnreadCheck === true,
  }
}

function getCursorKey(cursor) {
  return cursor.topicId + '|' + cursor.lastReadAt + '|' + (cursor.lastReadMessageId || '')
}

/**
 * @param {Array<{ send_time?: unknown, app_message_id?: unknown }>} messages
 */
export function resolveReadProgressPayloadFromMessages(messages) {
  if (!Array.isArray(messages) || messages.length === 0) {
    return {
      lastReadAt: formatReadAt(),
      lastReadMessageId: undefined,
    }
  }
  const latestMessage = messages[messages.length - 1]
  const normalizedSendTimeMs = normalizeMessageSendTimeToMs(latestMessage && latestMessage.send_time)
  return {
    lastReadAt:
      normalizedSendTimeMs && normalizedSendTimeMs > 0
        ? formatReadAt(new Date(normalizedSendTimeMs).toISOString())
        : formatReadAt(),
    lastReadMessageId:
      typeof latestMessage.app_message_id === 'string' ? latestMessage.app_message_id : undefined,
  }
}

class TopicReadProgressService {
  constructor(store) {
    this.store = store
    this.topicStateMap = new Map()
  }

  markTopicReadProgress(payload) {
    const normalizedCursor = normalizeCursor(payload)
    if (!normalizedCursor) return

    const state = this.ensureTopicState(normalizedCursor.topicId)
    const skipLatestDedup = payload.immediate === true
    if (!skipLatestDedup && !shouldSendCursorUpdate(state.latestCursor, normalizedCursor)) return
    if (!shouldSendCursorUpdate(state.lastAckCursor, normalizedCursor)) return
    state.latestCursor = normalizedCursor

    void this.flushTopicReadProgress({
      topicId: normalizedCursor.topicId,
      reason: payload.reason,
    })
  }

  async flushTopicReadProgress({ topicId, reason }) {
    if (!topicId) return
    await this.executeFlush(topicId, reason)
  }

  async flushCurrentTopicReadProgress(reason, currentTopicId) {
    await this.flushTopicReadProgress({
      topicId: currentTopicId,
      reason,
    })
  }

  resetForTest() {
    this.topicStateMap.clear()
  }

  async executeFlush(topicId, reason) {
    const state = this.ensureTopicState(topicId)
    const targetCursor = state.latestCursor
    if (!targetCursor) return
    if (state.inFlight) return
    if (!this.canReportReadProgress(topicId, targetCursor)) return
    if (!shouldSendCursorUpdate(state.lastAckCursor, targetCursor)) return
    const cursorKey = getCursorKey(targetCursor)
    if (state.lastSentCursorKey === cursorKey) return

    state.inFlight = true
    state.lastSentCursorKey = cursorKey

    try {
      // 本地确认游标，不再请求 /api/v1/super-agent/topics/*/read-progress
      state.lastAckCursor = {
        topicId,
        lastReadAt: targetCursor.lastReadAt,
        lastReadMessageId: targetCursor.lastReadMessageId || null,
        lastReadAtMs: toCursorTimestamp(targetCursor.lastReadAt),
      }

      if (this.store) {
        this.store.dispatch('topic/updateTopic', {
          topicId,
          updates: {
            last_read_at: targetCursor.lastReadAt,
            last_read_message_id: targetCursor.lastReadMessageId,
            has_unread: false,
          },
        })
      }
    } catch (error) {
      console.warn('[topicReadProgressService:' + reason + '] 已读进度更新失败', error)
      if (state.lastSentCursorKey === cursorKey) state.lastSentCursorKey = null
    } finally {
      state.inFlight = false
      const latestCursor = state.latestCursor
      const hasNewCursor = Boolean(latestCursor && !areSameCursor(latestCursor, targetCursor))
      if (
        hasNewCursor &&
        latestCursor &&
        this.canReportReadProgress(topicId, latestCursor) &&
        shouldSendCursorUpdate(state.lastAckCursor, latestCursor)
      ) {
        await this.executeFlush(topicId, reason)
      }
    }
  }

  ensureTopicState(topicId) {
    const existing = this.topicStateMap.get(topicId)
    if (existing) return existing
    const initialState = {
      latestCursor: null,
      lastAckCursor: null,
      lastSentCursorKey: null,
      inFlight: false,
    }
    this.topicStateMap.set(topicId, initialState)
    return initialState
  }

  canReportReadProgress(topicId, targetCursor) {
    if (!this.store) return false
    const allowWithoutUnreadCheck = targetCursor && targetCursor.allowWithoutUnreadCheck === true
    const currentTopicId = this.store.state.editor && this.store.state.editor.topicId
    const selectedTopic = this.store.getters['topic/getTopic'](currentTopicId)
    if (selectedTopic && selectedTopic.id === topicId) {
      const status = selectedTopic.task_status || selectedTopic.status
      return isTopicTerminalTaskStatus(status) && (selectedTopic.has_unread === true || allowWithoutUnreadCheck)
    }

    const targetTopic = this.store.getters['topic/getTopic'](topicId)
    if (!targetTopic) return false
    const status = targetTopic.task_status || targetTopic.status
    return isTopicTerminalTaskStatus(status) && (targetTopic.has_unread === true || allowWithoutUnreadCheck)
  }
}

export function createTopicReadProgressService(store) {
  return new TopicReadProgressService(store)
}

export default TopicReadProgressService
