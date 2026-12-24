import { apiFetch } from '@/utils/ajaxResult'

/**
 * 项目消息撤回 API — POST /api/projects/{projectId}/checkpoints/rollback/*
 * （D20：按项目，无话题；入参名仍可用 topicId，实际传 projectId）
 */

/**
 * @param {Response} res
 * @param {string} fallback
 */
async function readApiData(res, fallback) {
  const text = await res.text()
  let body = {}
  try {
    body = text ? JSON.parse(text) : {}
  } catch (e) {
    throw new Error((fallback || '响应解析失败') + ': ' + e.message)
  }
  if (!res.ok) {
    throw new Error((body && (body.msg || body.error)) || (fallback || '请求失败') + ': ' + res.status)
  }
  if (body && typeof body === 'object' && Object.prototype.hasOwnProperty.call(body, 'code')) {
    if (body.code !== 200 && body.code !== 0) {
      throw new Error(body.msg || fallback || '请求失败')
    }
    return body.data
  }
  return body
}

async function postJson(url, body) {
  const res = await apiFetch(url, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body || {}),
  })
  return readApiData(res, '撤回请求失败')
}

function rollbackBase(projectId) {
  return `/api/projects/${encodeURIComponent(projectId)}/checkpoints/rollback`
}

/**
 * @param {string} projectId 业务项目 ID
 * @param {string} messageId 目标消息 id
 * @returns {Promise<{ can_rollback: boolean }>}
 */
export function checkCanUndoMessage(projectId, messageId) {
  return postJson(`${rollbackBase(projectId)}/check`, {
    target_message_id: messageId,
  })
}

/**
 * @param {string} projectId
 * @param {string} messageId
 * @returns {Promise<{ status: string }>}
 */
export function undoMessage(projectId, messageId) {
  return postJson(`${rollbackBase(projectId)}/start`, {
    target_message_id: messageId,
  })
}

/**
 * @param {string} projectId
 * @returns {Promise<{ status: string }>}
 */
export function cancelUndoMessage(projectId) {
  return postJson(`${rollbackBase(projectId)}/undo`, {})
}
