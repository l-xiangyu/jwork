/**
 * 单文件下载菜单项：仅「下载源文件」，无导出子类型。
 */

/**
 * @param {object} node - 文件树节点
 * @returns {Array<{key: string, label: string}>}
 */
export function buildFileDownloadMenuItems(node) {
  if (!node) return []

  if (node.dir) {
    return [{ key: 'downloadFolder', label: '下载文件夹' }]
  }

  return [{ key: 'downloadOriginal', label: '下载' }]
}
