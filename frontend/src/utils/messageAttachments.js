/**
 * 将 MessageEditor 的 files 列表转为消息 attachments 字段
 * @param {object[]} files
 * @returns {object[]}
 */
export function mapEditorFilesToAttachments(files) {
  return (files || [])
    .filter((f) => f && (f.status === 'done' || f.result))
    .map((f) => {
      // upload 返回的 key = 暂存 file_key（含后缀）；后端绑定必须用它
      var key = (f.result && f.result.key) || ''
      return {
        file_id: f.id || key || '',
        file_key: key,
        file_name: (f.result && f.result.name) || f.name || '',
        file_size: (f.result && f.result.size) || f.size || 0,
      }
    })
    .filter((a) => a.file_key || a.file_id || a.file_name)
}

/**
 * @param {object} payload
 * @returns {object[]}
 */
export function resolveSendAttachments(payload) {
  if (!payload) return []
  if (Array.isArray(payload.attachments) && payload.attachments.length) {
    return payload.attachments
  }
  const fromFiles = mapEditorFilesToAttachments(payload.files)
  return fromFiles.length ? fromFiles : []
}
