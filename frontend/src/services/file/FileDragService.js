/**
 * 文件树拖拽服务 — 移动 + 外部拖入上传（id + dataId）
 */

import { moveFilesToDirectory } from '@/services/file/FileMoveService'
import { uploadFilesToDirectory } from '@/services/file/FileUploadService'
import {
  canMoveToTarget,
  extractExternalDropFiles,
  getFileMoveDragData,
  resolveDropTargetNode,
  resolveTargetDirectory,
} from '@/utils/fileTreeDrag'

/**
 * 内部拖拽：移动文件/文件夹到目标目录
 */
export async function handleInternalFileDrop({
  dataTransfer,
  targetNode,
  draggingNodes,
  draggingPaths,
  rootDir,
}) {
  const dragData = getFileMoveDragData(dataTransfer)
  if (!dragData) return { handled: false }

  const actualTarget = resolveDropTargetNode(targetNode, rootDir)
  if (!canMoveToTarget(dragData.paths, actualTarget, draggingNodes, rootDir)) {
    throw new Error('无法移动到此位置')
  }

  const ids = (draggingNodes || [])
    .map((n) => n && n.id)
    .filter(Boolean)
  if (!ids.length) {
    throw new Error('缺少文件 id，无法移动')
  }

  const targetParentId = actualTarget && actualTarget.dir ? actualTarget.id : null
  await moveFilesToDirectory(ids, targetParentId)
  const targetDir = resolveTargetDirectory(actualTarget, rootDir)
  return { handled: true, targetDir }
}

/**
 * 外部拖拽：上传文件到目标目录
 */
export async function handleExternalFileDrop({
  dataTransfer,
  targetNode,
  rootDir,
  dataId,
}) {
  const actualTarget = resolveDropTargetNode(targetNode, rootDir)
  if (actualTarget && !actualTarget.dir) {
    return { handled: false }
  }

  const { files, isFolder } = await extractExternalDropFiles(dataTransfer)
  if (!files.length) return { handled: false }
  if (!dataId) throw new Error('缺少 dataId')

  const parentId = actualTarget && actualTarget.dir ? actualTarget.id : null
  const result = await uploadFilesToDirectory(files, {
    dataId,
    parentId,
    isFolder,
  })
  if (result.errors && result.errors.length) {
    const first = result.errors[0]
    throw new Error(first.error || '部分文件上传失败')
  }
  const targetDir = resolveTargetDirectory(actualTarget, rootDir)
  return { handled: true, targetDir, uploaded: result.results.length }
}
