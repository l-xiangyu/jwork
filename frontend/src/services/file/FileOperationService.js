/**
 * 当前项目内文件移动 / 复制（ids + targetParentId）
 */

import { moveFilesToDirectory } from '@/services/file/FileMoveService'
import { copyFilesToDirectory } from '@/services/file/FileUploadService'

/**
 * 批量移动到目标父目录。
 * @param {{ sourceIds: string[], targetParentId?: string|null, onProgress?: (n:number)=>void }} opts
 */
export async function moveFilesWithProgress({ sourceIds, targetParentId, onProgress }) {
  const ids = (sourceIds || []).filter(Boolean)
  if (!ids.length) throw new Error('缺少文件 id')
  if (onProgress) onProgress(20)
  await moveFilesToDirectory(ids, targetParentId || null)
  if (onProgress) onProgress(100)
  return ids
}

/**
 * 批量复制到目标父目录。
 * @param {{ sourceIds: string[], targetParentId?: string|null, onProgress?: (n:number)=>void }} opts
 */
export async function copyFilesWithProgress({ sourceIds, targetParentId, onProgress }) {
  const ids = (sourceIds || []).filter(Boolean)
  if (!ids.length) throw new Error('缺少文件 id')
  if (onProgress) onProgress(20)
  await copyFilesToDirectory(ids, targetParentId || null)
  if (onProgress) onProgress(100)
  return ids
}
