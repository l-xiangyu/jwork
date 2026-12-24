import { apiFetch } from '@/utils/ajaxResult'

/**
 * 计划任务 API
 */

async function postJson(url, body) {
  const res = await apiFetch(url, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body || {}),
  })
  if (!res.ok) {
    const err = await res.text().catch(() => '')
    throw new Error(err || `请求失败: ${res.status}`)
  }
  return res.json().catch(() => ({}))
}

/** @param {object} data */
export function createScheduledTask(data) {
  return postJson('/api/v1/super-agent/message-schedule', data)
}
