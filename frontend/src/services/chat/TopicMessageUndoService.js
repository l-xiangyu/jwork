import {
  applyRevokeFromMessage,
  canRollbackWithinTurnLimit,
  restoreFromUndoSnapshot,
} from '@/utils/topicMessageRevoke'
import {
  cancelUndoMessage,
  checkCanUndoMessage,
  undoMessage,
} from '@/api/topicMessageUndo'

const pendingSnapshots = new Map()

/** 会话键：优先 projectId（D20），兼容旧 topicId */
function sessionKey({ projectId, topicId }) {
  return projectId || topicId || ''
}

export function getPendingUndoSnapshot(topicId) {
  return pendingSnapshots.get(topicId) || null
}

export function clearPendingUndoSnapshot(topicId) {
  pendingSnapshots.delete(topicId)
}

export async function requestUndoMessage({
  projectId,
  topicId,
  messageId,
  messages,
  onInterrupt,
}) {
  const id = sessionKey({ projectId, topicId })
  const canRollbackLocal = canRollbackWithinTurnLimit(messages, messageId)
  let canRollback = canRollbackLocal

  try {
    const res = await checkCanUndoMessage(id, messageId)
    if (res && typeof res.can_rollback === 'boolean') {
      canRollback = res.can_rollback
    }
  } catch (error) {
    if (!canRollbackLocal) throw error
  }

  if (!canRollback) {
    const err = new Error('CANNOT_ROLLBACK')
    err.code = 'CANNOT_ROLLBACK'
    throw err
  }

  if (onInterrupt) await onInterrupt()
  await undoMessage(id, messageId)

  const result = applyRevokeFromMessage(messages, messageId)
  if (!result.revokedCount) {
    const err = new Error('REVOKE_APPLY_FAILED')
    err.code = 'REVOKE_APPLY_FAILED'
    throw err
  }
  if (result.snapshot) pendingSnapshots.set(id, result.snapshot)
  return result.messages
}

export async function requestCancelUndo({ projectId, topicId }) {
  const id = sessionKey({ projectId, topicId })
  await cancelUndoMessage(id)
  const snapshot = pendingSnapshots.get(id)
  pendingSnapshots.delete(id)
  return restoreFromUndoSnapshot(snapshot)
}
