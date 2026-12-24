/**
 * 文件树内联编辑工具 — 对齐原版 filename-validator + checkDuplicateFileName
 */

const MAX_FILENAME_LENGTH = 255
const INVALID_CHARS = /[\\/:*?"<>|]/
// eslint-disable-next-line no-control-regex
const CONTROL_CHARS = /[\x00-\x1f]/

const RESERVED_NAMES = new Set([
  'CON', 'PRN', 'AUX', 'NUL',
  'COM1', 'COM2', 'COM3', 'COM4', 'COM5', 'COM6', 'COM7', 'COM8', 'COM9',
  'LPT1', 'LPT2', 'LPT3', 'LPT4', 'LPT5', 'LPT6', 'LPT7', 'LPT8', 'LPT9',
])

/**
 * @param {string} filename
 * @param {boolean} isFolder
 * @returns {{ isValid: boolean, errorMessage?: string }}
 */
export function validateFilename(filename, isFolder = false) {
  const typeLabel = isFolder ? '文件夹' : '文件'
  const trimmed = String(filename || '').trim()

  if (!trimmed) {
    return { isValid: false, errorMessage: `${typeLabel}名称不能为空` }
  }
  if (trimmed.length > MAX_FILENAME_LENGTH) {
    return { isValid: false, errorMessage: `名称不能超过 ${MAX_FILENAME_LENGTH} 个字符` }
  }
  if (INVALID_CHARS.test(trimmed) || CONTROL_CHARS.test(trimmed)) {
    return { isValid: false, errorMessage: '名称包含非法字符' }
  }
  if (trimmed.endsWith('.') || trimmed.endsWith(' ')) {
    return { isValid: false, errorMessage: '名称不能以空格或点结尾' }
  }
  const baseName = isFolder ? trimmed : trimmed.replace(/\.[^./\\]+$/, '')
  if (RESERVED_NAMES.has(baseName.toUpperCase())) {
    return { isValid: false, errorMessage: '名称不能使用系统保留字' }
  }
  return { isValid: true }
}

/**
 * @param {Array<{name:string, path?:string}>} siblings
 * @param {string} fileName
 * @param {string} [excludePath]
 */
export function checkDuplicateFileName(fileName, siblings, excludePath) {
  return (siblings || []).some((item) => {
    if (excludePath && item.path === excludePath) return false
    return item.name === fileName
  })
}

export function getPathParent(path) {
  if (!path || typeof path !== 'string') return ''
  const idx = path.lastIndexOf('/')
  return idx >= 0 ? path.slice(0, idx) : ''
}

export function getNodeParentPath(node) {
  if (!node || !node.path) return ''
  return getPathParent(node.path)
}

/**
 * @param {Array} roots
 * @param {string} parentPath — 父文件夹 path；空字符串表示根目录
 */
export function getSiblingNodes(roots, parentPath) {
  if (!parentPath) return roots || []

  function findChildren(nodes) {
    for (const node of nodes || []) {
      if (node.path === parentPath && node.dir) {
        return node.children || []
      }
      if (node.children) {
        const found = findChildren(node.children)
        if (found) return found
      }
    }
    return null
  }

  const children = findChildren(roots)
  return children !== null ? children : []
}

export function buildChildPath(parentPath, name) {
  return parentPath ? `${parentPath}/${name}` : name
}

export function selectBaseName(name) {
  const lastDot = name.lastIndexOf('.')
  if (lastDot > 0 && lastDot < name.length - 1) {
    return { start: 0, end: lastDot }
  }
  return { start: 0, end: name.length }
}
