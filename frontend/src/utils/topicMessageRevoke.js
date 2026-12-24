import { MESSAGE_STATUS, UNDO_TURN_LIMIT } from '@/constants/messageStatus'
import { isUserMessage } from '@/utils/userMessage'

export function isRevokedMessage(message) {
  return !!(message && message.status === MESSAGE_STATUS.REVOKED)
}

export function hasReferMessage(message) {
  const ref = message && message.refer_message_id
  return ref != null && ref !== ''
}

export function getMessageUndoId(message) {
  if (!message) return ''
  // 后端撤回键为消息表 id（UUID）；勿优先用 seq_id（数字序号）
  return message.id || message.app_message_id || message.seq_id || ''
}

export function canShowUserMessageUndo(message, allowRevoke = true) {
  if (!isUserMessage(message)) return false
  if (!allowRevoke) return false
  if (isRevokedMessage(message)) return false
  if (hasReferMessage(message)) return false
  return !!getMessageUndoId(message)
}

export function splitActiveAndRevokedMessages(messages) {
  const active = []
  const revoked = []
  ;(messages || []).forEach((message) => {
    if (isRevokedMessage(message)) revoked.push(message)
    else active.push(message)
  })
  return { active, revoked }
}

export function findFirstRevokedUserMessageIndex(messages) {
  return (messages || []).findIndex((message) => isUserMessage(message))
}

export function canRollbackWithinTurnLimit(messages, targetMessageId, limit = UNDO_TURN_LIMIT) {
  const list = messages || []
  const userMessages = list.filter(isUserMessage)
  const targetIndex = userMessages.findIndex(
    (message) => getMessageUndoId(message) === targetMessageId,
  )
  if (targetIndex < 0) return false
  return userMessages.length - targetIndex <= limit
}

export function applyRevokeFromMessage(messages, targetMessageId) {
  const list = Array.isArray(messages) ? messages.slice() : []
  const idx = list.findIndex((message) => getMessageUndoId(message) === targetMessageId)
  if (idx < 0) {
    return { messages: list, snapshot: null, revokedCount: 0 }
  }
  const snapshot = JSON.parse(JSON.stringify(list))
  const updated = list.map((message, index) => {
    if (index < idx) return message
    return { ...message, status: MESSAGE_STATUS.REVOKED }
  })
  return {
    messages: updated,
    snapshot,
    revokedCount: updated.length - idx,
  }
}

export function restoreFromUndoSnapshot(snapshot) {
  if (!snapshot) return null
  return JSON.parse(JSON.stringify(snapshot))
}
