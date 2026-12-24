/**
 * 工作区文件内容保存 — 按文件 id 覆盖（PUT /api/ws/file/content）
 */

import { saveWorkspaceFileById } from '@/services/file/WorkspaceFileApi'

/**
 * @param {string} fileId 文件节点 id
 * @param {string|Blob|ArrayBuffer} content
 */
export async function saveWorkspaceFileContent(fileId, content) {
  if (!fileId) throw new Error('缺少文件 id')
  return saveWorkspaceFileById(fileId, content)
}
