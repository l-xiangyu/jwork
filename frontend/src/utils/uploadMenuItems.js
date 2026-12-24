/**
 * 上传操作下拉菜单项
 */
export function buildUploadMenuItems({
  onUploadFile,
  onUploadFolder,
} = {}) {
  const items = []

  if (onUploadFile) {
    items.push({ key: 'uploadFile', label: '上传文件' })
  }
  if (onUploadFolder) {
    items.push({ key: 'uploadFolder', label: '上传文件夹' })
  }

  return items
}

export function resolveUploadMenuAction(key, handlers = {}) {
  const map = {
    uploadFile: handlers.onUploadFile,
    uploadFolder: handlers.onUploadFolder,
  }
  const fn = map[key]
  if (typeof fn === 'function') fn()
}
