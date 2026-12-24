/**
 * 对话（项目）API — POST/GET /api/projects
 * 裸 fetch + readFetchJson 解包 AjaxResult / TableDataInfo。
 */

import { readFetchJson, apiFetch } from '@/utils/ajaxResult'

export async function createProject(payload) {
  const res = await apiFetch('/api/projects', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload || {}),
  })
  return readFetchJson(res, '创建对话失败')
}

/**
 * 项目列表。
 * - 无分页参数：返回数组（兼容旧调用）
 * - 有 pageNum/pageSize：返回 { rows, total }
 * @param {{ name?: string, pageNum?: number, pageSize?: number }} [query]
 */
export async function fetchProjects(query) {
  const params = new URLSearchParams()
  if (query && query.name) {
    params.set('name', String(query.name).trim())
  }
  if (query && query.pageNum != null && query.pageNum !== '') {
    params.set('pageNum', String(query.pageNum))
  }
  if (query && query.pageSize != null && query.pageSize !== '') {
    params.set('pageSize', String(query.pageSize))
  }
  const qs = params.toString()
  const res = await apiFetch('/api/projects' + (qs ? '?' + qs : ''))
  const data = await readFetchJson(res, '获取对话列表失败')
  if (data && Array.isArray(data.rows)) {
    return { rows: data.rows, total: Number(data.total) || 0 }
  }
  if (Array.isArray(data)) {
    return data
  }
  if (data && Array.isArray(data.projects)) {
    return data.projects
  }
  return []
}

export async function renameProject(projectId, name) {
  const res = await apiFetch('/api/projects/' + encodeURIComponent(projectId), {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ name }),
  })
  return readFetchJson(res, '重命名失败')
}

export async function deleteProject(projectId) {
  const res = await apiFetch('/api/projects/' + encodeURIComponent(projectId), {
    method: 'DELETE',
  })
  return readFetchJson(res, '删除失败')
}

export async function autoRenameProject(projectId, userQuestion) {
  const res = await apiFetch(
    '/api/projects/' + encodeURIComponent(projectId) + '/auto-rename',
    {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ question: userQuestion || '' }),
    },
  )
  return readFetchJson(res, '智能重命名失败')
}

/** GET /api/projects/:id/last-file-updated-time（兼容保留，前端不作轮询主依赖，D21） */
export async function getLastFileUpdateTime(projectId) {
  const res = await apiFetch(
    '/api/projects/' + encodeURIComponent(projectId) + '/last-file-updated-time',
  )
  return readFetchJson(res, '获取文件更新时间失败')
}
