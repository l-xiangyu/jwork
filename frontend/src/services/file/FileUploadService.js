/**
 * 项目文件上传服务（dataId / parentId）
 */

import {
  listWorkspaceFiles,
  uploadWorkspaceFile,
  copyWorkspaceNodes,
  ensureWorkspaceDirPath,
} from '@/services/file/WorkspaceFileApi'
import { validateUploadFiles, formatUploadRejectMessage } from '@/services/file/UploadSuffixApi'

/**
 * 上传单个文件到指定父目录。
 * @param {File} file
 * @param {{ dataId: string, parentId?: string|null, fileName?: string }} opts
 */
export async function uploadFileToParent(file, opts) {
  const dataId = opts && opts.dataId
  if (!dataId) throw new Error('缺少 dataId')
  const fileName = opts.fileName || (file && file.name) || ''
  const check = await validateUploadFiles([{ name: fileName }])
  if (!check.ok) {
    throw new Error(formatUploadRejectMessage(check))
  }
  return uploadWorkspaceFile(dataId, opts.parentId || null, file, fileName)
}

/**
 * @deprecated 兼容旧调用名；请改用 uploadFileToParent
 */
export async function uploadFileToPath(file, targetPath, opts = {}) {
  // 旧签名已废弃：若传入对象则按新契约处理
  if (targetPath && typeof targetPath === 'object') {
    return uploadFileToParent(file, targetPath)
  }
  if (!opts.dataId) throw new Error('uploadFileToPath 需提供 opts.dataId')
  return uploadFileToParent(file, {
    dataId: opts.dataId,
    parentId: opts.parentId,
    fileName: file && file.name,
  })
}

/**
 * 列出目录下的直接子文件夹。
 * @param {string} dataId
 * @param {string|null|undefined} parentId
 */
export async function listChildFolders(dataId, parentId) {
  const entries = await listWorkspaceFiles(dataId, parentId || undefined)
  return entries
    .filter((e) => e.fileType === 'folder')
    .map((e) => ({
      id: e.id,
      name: e.name,
      parentId: e.parentId || null,
      dir: true,
      path: e.name,
    }))
    .sort((a, b) => a.name.localeCompare(b.name))
}

/**
 * 列出目录下的直接子项。
 */
export async function listDirectoryEntries(dataId, parentId) {
  const entries = await listWorkspaceFiles(dataId, parentId || undefined)
  return entries.map((e) => ({
    id: e.id,
    name: e.name,
    parentId: e.parentId || null,
    path: e.name,
    dir: e.fileType === 'folder',
    size: e.sizes || 0,
  }))
}

/**
 * 批量上传到目标父目录。
 * @param {File[]} files
 * @param {{ dataId: string, parentId?: string|null, isFolder?: boolean }} options
 */
export async function uploadFilesToDirectory(files, options = {}) {
  const dataId = options.dataId
  if (!dataId) throw new Error('缺少 dataId')
  const rootParentId = options.parentId || null
  const isFolder = !!options.isFolder
  const results = []
  const errors = []

  const check = await validateUploadFiles(files || [])
  if (!check.ok) {
    throw new Error(formatUploadRejectMessage(check))
  }

  for (let i = 0; i < files.length; i += 1) {
    const file = files[i]
    try {
      let parentId = rootParentId
      let fileName = file.name
      if (isFolder && file.webkitRelativePath) {
        const parts = String(file.webkitRelativePath).split('/').filter(Boolean)
        fileName = parts.pop() || file.name
        const dirRel = parts.join('/')
        if (dirRel) {
          parentId = await ensureWorkspaceDirPath(dataId, rootParentId, dirRel)
        }
      }
      const created = await uploadWorkspaceFile(dataId, parentId, file, fileName)
      results.push({ name: fileName, id: created && created.id })
    } catch (e) {
      errors.push({ name: file.name, error: e.message || '上传失败' })
    }
  }

  return { results, errors }
}

/**
 * 从其他项目复制文件到当前项目目录。
 * @param {string[]} sourceIds
 * @param {string|null|undefined} targetParentId
 */
export async function copyFilesToDirectory(sourceIds, targetParentId) {
  const data = await copyWorkspaceNodes(sourceIds, targetParentId)
  const failed = (data && data.failed) || []
  if (failed.length) {
    throw new Error((failed[0] && failed[0].error) || '导入失败')
  }
  return data
}

/**
 * 拼接逻辑子路径（仅 UI）。
 */
export function joinWorkspacePath(parent, childName) {
  const base = String(parent || '').replace(/\/+$/, '')
  const name = String(childName || '').replace(/^\/+/, '')
  return base ? `${base}/${name}` : name
}
