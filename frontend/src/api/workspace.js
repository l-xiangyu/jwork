/**
 * 工作区遗留 API — 分享等；项目列表请用 @/api/project.fetchProjects。
 */

import { fetchProjects } from '@/api/project'
import { readFetchJson, apiFetch } from '@/utils/ajaxResult'

/** @deprecated 使用 fetchProjects（项目 API） */
export async function fetchWorkspaceProjects() {
  return fetchProjects()
}

/** POST /api/ws/project/share — 创建项目分享（分享页范围外，保留兼容） */
export async function createProjectShare(workspace, project, payload) {
  const qs =
    'workspace=' +
    encodeURIComponent(workspace || 'default') +
    '&project=' +
    encodeURIComponent(project)
  const res = await apiFetch('/api/ws/project/share?' + qs, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload || {}),
  })
  return readFetchJson(res, '创建分享失败')
}
