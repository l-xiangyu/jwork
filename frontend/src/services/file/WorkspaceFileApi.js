/**
 * 工作区文件 API（dataId + id，AjaxResult 解包）
 */

import { apiFetch } from '@/utils/ajaxResult'

/**
 * 解包后端 AjaxResult；非 200 抛错。
 * @param {any} json
 * @returns {any} data
 */
export function unwrapAjax(json) {
  if (json && typeof json === 'object' && Object.prototype.hasOwnProperty.call(json, 'code')) {
    if (json.code !== 200) {
      throw new Error(json.msg || '请求失败')
    }
    return json.data
  }
  return json
}

/**
 * 当前对话对应的文件 dataId（项目 ID）。
 * @param {{ conversationId?: string, projectFolder?: string }} ctx
 */
export function resolveWorkspaceDataId(ctx = {}) {
  return ctx.projectFolder || ctx.conversationId || ''
}

/**
 * 列子节点。
 * @param {string} dataId
 * @param {string} [parentId]
 */
export async function listWorkspaceFiles(dataId, parentId) {
  if (!dataId) throw new Error('缺少 dataId')
  let url = '/api/ws/files?dataId=' + encodeURIComponent(dataId)
  if (parentId) url += '&parentId=' + encodeURIComponent(parentId)
  const resp = await apiFetch(url)
  const json = await resp.json().catch(() => ({}))
  if (!resp.ok) throw new Error(json.msg || '读取目录失败')
  const data = unwrapAjax(json)
  return Array.isArray(data) ? data : []
}

/**
 * 递归加载文件树（节点含 id；path 为逻辑路径仅供 UI）。
 * @param {string} dataId
 * @param {string|null} parentId
 * @param {string} logicalBase
 */
export async function fetchWorkspaceFileTree(dataId, parentId = null, logicalBase = '') {
  const entries = await listWorkspaceFiles(dataId, parentId || undefined)
  const nodes = []
  for (const entry of entries) {
    const name = entry.name
    const logicalPath = logicalBase ? `${logicalBase}/${name}` : name
    const dir = entry.fileType === 'folder'
    if (dir) {
      const children = await fetchWorkspaceFileTree(dataId, entry.id, logicalPath)
      nodes.push({
        id: entry.id,
        parentId: entry.parentId || null,
        name,
        path: logicalPath,
        dir: true,
        children,
        dataId,
        fileType: 'folder',
      })
    } else {
      nodes.push({
        id: entry.id,
        parentId: entry.parentId || null,
        name,
        path: logicalPath,
        dir: false,
        size: entry.sizes || 0,
        sizes: entry.sizes || 0,
        suffix: entry.suffix,
        dataId,
        fileType: 'file',
      })
    }
  }
  nodes.sort((a, b) => {
    if (a.dir !== b.dir) return a.dir ? -1 : 1
    return a.name.localeCompare(b.name)
  })
  return nodes
}

/**
 * multipart 上传到指定父目录。
 * @param {string} dataId
 * @param {string|null|undefined} parentId
 * @param {File|Blob} file
 * @param {string} [fileName]
 */
export async function uploadWorkspaceFile(dataId, parentId, file, fileName) {
  if (!dataId) throw new Error('缺少 dataId')
  let url = '/api/ws/upload?dataId=' + encodeURIComponent(dataId)
  if (parentId) url += '&parentId=' + encodeURIComponent(parentId)
  const fd = new FormData()
  const name = fileName || (file && file.name) || 'upload.bin'
  fd.append('file', file, name)
  const resp = await apiFetch(url, { method: 'POST', body: fd })
  const json = await resp.json().catch(() => ({}))
  if (!resp.ok) throw new Error(json.msg || '上传失败')
  return unwrapAjax(json)
}

/**
 * 按文件 id 覆盖内容。
 * @param {string} fileId
 * @param {string|Blob|ArrayBuffer} content
 */
export async function saveWorkspaceFileById(fileId, content) {
  if (!fileId) throw new Error('缺少文件 id')
  const body = typeof content === 'string' ? new Blob([content], { type: 'text/plain' }) : content
  const resp = await apiFetch('/api/ws/file/content?id=' + encodeURIComponent(fileId), {
    method: 'PUT',
    body,
  })
  const json = await resp.json().catch(() => ({}))
  if (!resp.ok) throw new Error(json.msg || '保存失败')
  return unwrapAjax(json)
}

/**
 * 创建文件夹。
 */
export async function mkdirWorkspaceFolder(dataId, parentId, name) {
  const resp = await apiFetch('/api/ws/file/mkdir', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ dataId, parentId: parentId || null, name }),
  })
  const json = await resp.json().catch(() => ({}))
  if (!resp.ok) throw new Error(json.msg || '创建文件夹失败')
  return unwrapAjax(json)
}

/**
 * 重命名。
 */
export async function renameWorkspaceNode(id, name) {
  const resp = await apiFetch('/api/ws/file/rename', {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ id, name }),
  })
  const json = await resp.json().catch(() => ({}))
  if (!resp.ok) throw new Error(json.msg || '重命名失败')
  return unwrapAjax(json)
}

/**
 * 移动。
 * @param {string[]} ids
 * @param {string|null|undefined} targetParentId
 */
export async function moveWorkspaceNodes(ids, targetParentId) {
  const resp = await apiFetch('/api/ws/file/move', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ ids, targetParentId: targetParentId || null }),
  })
  const json = await resp.json().catch(() => ({}))
  if (!resp.ok) throw new Error(json.msg || '移动失败')
  return unwrapAjax(json)
}

/**
 * 复制。
 */
export async function copyWorkspaceNodes(ids, targetParentId) {
  const resp = await apiFetch('/api/ws/file/copy', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ ids, targetParentId: targetParentId || null }),
  })
  const json = await resp.json().catch(() => ({}))
  if (!resp.ok) throw new Error(json.msg || '复制失败')
  return unwrapAjax(json)
}

/**
 * 删除节点。
 */
export async function deleteWorkspaceNode(id) {
  const resp = await apiFetch('/api/ws/file/delete?id=' + encodeURIComponent(id), {
    method: 'DELETE',
  })
  const json = await resp.json().catch(() => ({}))
  if (!resp.ok) throw new Error(json.msg || '删除失败')
  unwrapAjax(json)
}

/**
 * 文件下载/预览 URL（按 id）。
 * @param {string} fileId
 * @param {{ download?: boolean }} [opts]
 */
export function workspaceFileUrl(fileId, opts = {}) {
  if (!fileId) return ''
  let url = '/api/files/' + encodeURIComponent(fileId)
  if (opts.download) url += '?download=1'
  return url
}

/**
 * 确保相对逻辑路径上的文件夹链存在，返回最内层 parentId。
 * @param {string} dataId
 * @param {string|null} rootParentId 起始父（通常 null）
 * @param {string} relativeDir 如 "a/b/c"（不含文件名）
 */
export async function ensureWorkspaceDirPath(dataId, rootParentId, relativeDir) {
  const parts = String(relativeDir || '')
    .split('/')
    .map((s) => s.trim())
    .filter(Boolean)
  let parentId = rootParentId || null
  for (const part of parts) {
    const children = await listWorkspaceFiles(dataId, parentId || undefined)
    let found = children.find((c) => c.fileType === 'folder' && c.name === part)
    if (!found) {
      found = await mkdirWorkspaceFolder(dataId, parentId, part)
    }
    parentId = found.id
  }
  return parentId
}
