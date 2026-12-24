import { buildFileMenuItems } from '@/utils/fileMenuItems'

/**
 * 文件/文件夹右键菜单项 — 对齐原版 useContextMenu.tsx getMenuItems
 */

function supportsFolderUpload() {
  try {
    const input = document.createElement('input')
    return 'webkitdirectory' in input
  } catch {
    return false
  }
}

function appendDownloadItems(items, node) {
  // 目录暂不提供下载（后端尚无 zip 打包）
  if (!node || node.dir) return

  items.push({
    key: 'download',
    label: '下载',
    actionKey: 'downloadOriginal',
  })
}

/**
 * @param {object} node - { name, path, dir }
 * @param {object} options
 * @returns {Array<{key: string, label: string, divider?: boolean, danger?: boolean, disabled?: boolean, children?: Array, actionKey?: string}>}
 */
export function buildFileContextMenuItems(node, options = {}) {
  if (!node) return []

  const {
    allowEdit = true,
    hideShare = false,
    isSelectMode = false,
  } = options

  if (!allowEdit) return []

  const items = []

  if (node.dir) {
    items.push({
      key: 'createFile',
      label: '添加文件',
      children: buildFileMenuItems({
        onAddFile: Boolean(options.onAddFile),
      }).filter((item) => !item.divider).map((item) => ({
        key: `createFile:${item.type}`,
        label: item.label,
        fileType: item.type,
      })),
    })
    items.push({ key: 'createFolder', label: '添加文件夹' })
    items.push({ key: 'uploadFile', label: '上传文件' })
    if (supportsFolderUpload()) {
      items.push({ key: 'uploadFolder', label: '上传文件夹' })
    }
    items.push({ key: 'divider-1', divider: true })
    items.push({ key: 'rename', label: '重命名' })
    items.push({ key: 'moveTo', label: '移动到' })
    items.push({ key: 'copyTo', label: '复制到' })
    items.push({ key: 'divider-2', divider: true })
    items.push({ key: 'addToChat', label: '添加到对话' })
    if (!hideShare || !isSelectMode) {
      items.push({ key: 'divider-3', divider: true })
      if (!hideShare) items.push({ key: 'share', label: '分享' })
      if (!isSelectMode) items.push({ key: 'selectMultiple', label: '多选' })
    }
    items.push({ key: 'divider-4', divider: true })
    items.push({ key: 'delete', label: '删除', danger: true })
    return items
  }

  items.push({ key: 'open', label: '打开' })
  items.push({ key: 'divider-1', divider: true })
  items.push({ key: 'rename', label: '重命名' })
  items.push({ key: 'moveTo', label: '移动到' })
  items.push({ key: 'copyTo', label: '复制到' })
  items.push({ key: 'divider-2', divider: true })
  items.push({ key: 'addToChat', label: '添加到对话' })
  items.push({ key: 'divider-3', divider: true })
  appendDownloadItems(items, node)
  items.push({ key: 'divider-4', divider: true })
  if (!hideShare) items.push({ key: 'share', label: '分享' })
  if (!isSelectMode) items.push({ key: 'selectMultiple', label: '多选' })
  items.push({ key: 'divider-5', divider: true })
  items.push({ key: 'delete', label: '删除', danger: true })

  return items
}

/**
 * 扁平化菜单项（用于测试可见 key 列表）
 */
export function flattenContextMenuItems(items) {
  const result = []
  function walk(list) {
    list.forEach((item) => {
      if (!item || item.divider) return
      if (item.children && item.children.length) {
        walk(item.children)
      } else {
        result.push(item)
      }
    })
  }
  walk(items)
  return result
}

/**
 * 解析菜单点击的实际 action key（含下载子项）
 */
export function resolveContextMenuActionKey(item) {
  if (!item) return ''
  if (item.actionKey) return item.actionKey
  if (item.fileType) return `createFile:${item.fileType}`
  return item.key
}
