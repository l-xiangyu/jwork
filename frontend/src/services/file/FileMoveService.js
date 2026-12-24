/**
 * 工作区文件移动 API（ids + targetParentId）
 */

import { moveWorkspaceNodes } from '@/services/file/WorkspaceFileApi'

/**
 * @param {string[]} ids 节点 id 列表
 * @param {string|null|undefined} targetParentId 目标父目录 id，空=项目根
 */
export async function moveFilesToDirectory(ids, targetParentId) {
  const data = await moveWorkspaceNodes(ids, targetParentId)
  const failed = (data && data.failed) || []
  if (failed.length) {
    throw new Error((failed[0] && failed[0].error) || '移动失败')
  }
  return data
}
