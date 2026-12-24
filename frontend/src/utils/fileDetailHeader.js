/**
 * 详情面板通用头部工具栏 — 对齐原版 CommonHeaderV2 + ActionButtons 可见性规则
 */

/** @typedef {'code'|'desktop'|'phone'} ViewMode */

const COPY_TYPES = new Set(['text', 'markdown', 'code'])
const DOWNLOAD_TYPES = new Set([
  'slides', 'html', 'image', 'video', 'audio', 'pdf',
  'text', 'markdown', 'code', 'download', 'notSupport',
])
const BASIC_ACTION_TYPES = new Set([
  'slides', 'html', 'image', 'video', 'audio', 'pdf',
  'text', 'markdown', 'code', 'download', 'notSupport',
])

/**
 * 扁平化文件树，仅保留文件节点（跳过文件夹）
 * @param {Array} nodes
 * @returns {Array}
 */
export function flattenFileTree(nodes) {
  if (!Array.isArray(nodes)) return []
  const result = []
  const walk = (list) => {
    list.forEach((node) => {
      if (!node) return
      if (node.is_directory || node.type === 'directory') {
        if (Array.isArray(node.children)) walk(node.children)
        return
      }
      result.push(node)
      if (Array.isArray(node.children) && node.children.length) walk(node.children)
    })
  }
  walk(nodes)
  return result
}

/**
 * 解析文件唯一键（path 优先）
 * @param {object} file
 * @returns {string}
 */
export function resolveFileKey(file) {
  if (!file) return ''
  return file.path || file.id || file.file_id || ''
}

/**
 * 在扁平列表中定位当前文件索引
 * @param {Array} flatList
 * @param {object} currentFile
 * @returns {number}
 */
export function findFileIndex(flatList, currentFile) {
  const key = resolveFileKey(currentFile)
  if (!key) return -1
  return flatList.findIndex((f) => resolveFileKey(f) === key)
}

/**
 * 获取相邻文件
 * @param {Array} flatList
 * @param {object} currentFile
 * @returns {{ prev: object|null, next: object|null, index: number, total: number }}
 */
export function getAdjacentFiles(flatList, currentFile) {
  const list = flatList || []
  const index = findFileIndex(list, currentFile)
  return {
    index,
    total: list.length,
    prev: index > 0 ? list[index - 1] : null,
    next: index >= 0 && index < list.length - 1 ? list[index + 1] : null,
  }
}

/**
 * MD/HTML 是否支持查看模式切换
 * @param {string} previewType
 * @param {boolean} isEditMode
 */
export function supportsViewModeToggle(previewType, isEditMode = false) {
  if (isEditMode) return false
  return previewType === 'markdown' || previewType === 'html'
}

/**
 * 是否支持复制
 * @param {string} previewType
 * @param {ViewMode} viewMode
 */
export function supportsCopy(previewType, viewMode = 'desktop') {
  if (previewType === 'text' || previewType === 'markdown' || previewType === 'code') {
    return true
  }
  if (previewType === 'html' && viewMode === 'code') return true
  return COPY_TYPES.has(previewType)
}

/**
 * 是否可下载
 * @param {string} previewType
 */
export function isDownloadableType(previewType) {
  return DOWNLOAD_TYPES.has(previewType)
}

/**
 * 是否显示基础操作按钮组
 * @param {string} previewType
 */
export function showBasicActions(previewType) {
  return BASIC_ACTION_TYPES.has(previewType)
}

/**
 * 根据文件类型解析默认可见的操作键
 * @param {string} previewType
 * @param {{ isEditMode?: boolean, isNewestFileVersion?: boolean }} opts
 * @returns {string[]}
 */
export function resolveVisibleActions(previewType, opts = {}) {
  const { isEditMode = false, isNewestFileVersion = true } = opts
  if (isEditMode) return ['fullscreen', 'close']

  const actions = []
  if (supportsViewModeToggle(previewType, isEditMode)) {
    actions.push('viewMode')
  }
  if (showBasicActions(previewType) && isNewestFileVersion) {
    actions.push('refresh')
  }
  if (showBasicActions(previewType) && isDownloadableType(previewType)) {
    actions.push('download')
  }
  if (showBasicActions(previewType) && supportsCopy(previewType)) {
    actions.push('copy')
  }
  actions.push('fullscreen', 'close')
  return actions
}
