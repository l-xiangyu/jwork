/**
 * 文件树拖拽工具 — 对齐原版 useDragMove + useAutoExpandFolder（路径版）
 */

import { getPathParent } from '@/utils/fileTreeInlineEdit'

export const DRAG_TYPE_FILE_MOVE = 'file-move'
export const AUTO_EXPAND_DELAY_MS = 800

export function setFileMoveDragData(dataTransfer, paths) {
  const data = { type: DRAG_TYPE_FILE_MOVE, paths }
  dataTransfer.setData('application/json', JSON.stringify(data))
  // 兼容部分内核：仅写自定义 MIME 时不会触发拖拽流程
  dataTransfer.setData('text/plain', (paths || []).join('\n'))
  dataTransfer.effectAllowed = 'copyMove'
}

export function getFileMoveDragData(dataTransfer) {
  try {
    const raw = dataTransfer.getData('application/json')
    if (!raw) return null
    const parsed = JSON.parse(raw)
    if (parsed && parsed.type === DRAG_TYPE_FILE_MOVE && Array.isArray(parsed.paths)) {
      return parsed
    }
    return null
  } catch (e) {
    return null
  }
}

export function isExternalFileDrag(dataTransfer) {
  if (!dataTransfer || !dataTransfer.types) return false
  const types = Array.from(dataTransfer.types)
  return types.includes('Files') && !types.includes('application/json')
}

export function isInRootDirectory(node, rootDir) {
  if (!node || !node.path) return false
  return getPathParent(node.path) === rootDir
}

function isTargetChildOfDraggingItems(targetNode, draggingNodes) {
  if (!targetNode || !targetNode.dir) return false
  const targetPath = targetNode.path
  return (draggingNodes || []).some((item) => {
    if (!item || !item.dir || !item.path) return false
    return targetPath.startsWith(`${item.path}/`) || targetPath === item.path
  })
}

function getUniqueParentPaths(nodes) {
  const parents = (nodes || []).map((n) => getPathParent(n.path))
  return Array.from(new Set(parents))
}

/**
 * @param {string[]} draggingPaths
 * @param {object|null} targetNode — null 表示根目录
 * @param {object[]} draggingNodes
 * @param {string} rootDir
 */
export function canMoveToTarget(draggingPaths, targetNode, draggingNodes, rootDir) {
  if (!draggingPaths || draggingPaths.length === 0) return false

  if (!targetNode) {
    return (draggingNodes || []).every((item) => !isInRootDirectory(item, rootDir))
  }

  if (!targetNode.dir) {
    if (isInRootDirectory(targetNode, rootDir)) {
      return (draggingNodes || []).every((item) => !isInRootDirectory(item, rootDir))
    }
    return false
  }

  if (draggingPaths.includes(targetNode.path)) return false

  const targetParent = targetNode.path
  const parentPaths = getUniqueParentPaths(draggingNodes)
  if (parentPaths.includes(targetParent)) return false

  if (isTargetChildOfDraggingItems(targetNode, draggingNodes)) return false

  return true
}

export function resolveDropTargetNode(targetNode, rootDir) {
  if (!targetNode) return null
  if (!targetNode.dir && isInRootDirectory(targetNode, rootDir)) return null
  return targetNode
}

export function resolveTargetDirectory(targetNode, rootDir) {
  if (!targetNode) return rootDir
  if (targetNode.dir) return targetNode.path
  return rootDir
}

async function readDirectoryEntries(dirEntry, parentPath = '') {
  const files = []
  const dirReader = dirEntry.createReader()

  const readBatch = () => new Promise((resolve, reject) => {
    dirReader.readEntries(async (entries) => {
      if (!entries.length) {
        resolve(files)
        return
      }
      try {
        for (const entry of entries) {
          const fullPath = parentPath ? `${parentPath}/${entry.name}` : entry.name
          if (entry.isFile) {
            const file = await new Promise((res, rej) => {
              entry.file((f) => {
                const enhanced = new File([f], f.name, {
                  type: f.type,
                  lastModified: f.lastModified,
                })
                Object.defineProperty(enhanced, 'webkitRelativePath', {
                  value: fullPath,
                  writable: false,
                  enumerable: true,
                  configurable: true,
                })
                res(enhanced)
              }, rej)
            })
            files.push(file)
          } else if (entry.isDirectory) {
            const sub = await readDirectoryEntries(entry, fullPath)
            files.push(...sub)
          }
        }
        const more = await readBatch()
        files.push(...more)
        resolve(files)
      } catch (err) {
        reject(err)
      }
    }, reject)
  })

  return readBatch()
}

/**
 * 从 DataTransfer 提取外部拖入文件（含文件夹递归）
 * @returns {Promise<{ files: File[], isFolder: boolean }>}
 */
export async function extractExternalDropFiles(dataTransfer) {
  const fileList = dataTransfer.files ? Array.from(dataTransfer.files) : []
  if (!fileList.length) return { files: [], isFolder: false }

  const hasRelative = fileList.some((f) => f.webkitRelativePath && f.webkitRelativePath.trim())
  if (hasRelative) {
    return { files: fileList, isFolder: true }
  }

  if (dataTransfer.items && dataTransfer.items.length) {
    for (let i = 0; i < dataTransfer.items.length; i += 1) {
      const item = dataTransfer.items[i]
      if (!item.webkitGetAsEntry) continue
      const entry = item.webkitGetAsEntry()
      if (entry && entry.isDirectory) {
        const folderFiles = await readDirectoryEntries(entry, entry.name)
        if (folderFiles.length) {
          return { files: folderFiles, isFolder: true }
        }
      }
    }
  }

  return { files: fileList, isFolder: false }
}
