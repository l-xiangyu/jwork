/**
 * 文件树内联编辑 API（按节点 id）
 */

import {
  renameWorkspaceNode,
  mkdirWorkspaceFolder,
  uploadWorkspaceFile,
} from '@/services/file/WorkspaceFileApi'

/**
 * @param {string} id 节点 id
 * @param {string} newName 新名称
 */
export async function renameWorkspaceFile(id, newName) {
  return renameWorkspaceNode(id, newName)
}

/**
 * @param {string} dataId
 * @param {string|null|undefined} parentId
 * @param {string} name
 */
export async function createWorkspaceFolder(dataId, parentId, name) {
  return mkdirWorkspaceFolder(dataId, parentId, name)
}

/**
 * @param {string} dataId
 * @param {string|null|undefined} parentId
 * @param {string} fileName
 * @param {string} content
 */
export async function createWorkspaceFile(dataId, parentId, fileName, content) {
  const body = typeof content === 'string' ? content : ''
  const blob = new Blob([body], { type: 'text/plain' })
  return uploadWorkspaceFile(dataId, parentId, blob, fileName)
}
