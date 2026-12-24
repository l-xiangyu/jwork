/**
 * 消息内打开文件 — 对齐原版 openMessageFile.ts + useTopicDetailPanelController
 */

import {
  OPEN_FILE_DELAY_MS,
  attachmentRecordToDetailFile,
  attachmentToDetailFile,
  citationToDetailFile,
  filePathAttachmentToDetailFile,
  findAttachmentByPath,
  mentionToDetailFile,
  resolveMessageFileId,
} from '@/utils/messageFileOpen'

/**
 * @typedef {object} OpenMessageFileOptions
 * @property {(file: object) => void} openFile
 * @property {object[]} [attachmentList]
 * @property {boolean} [locateInTree]
 */

/**
 * @param {object|null} file
 * @param {OpenMessageFileOptions} options
 * @returns {string|null}
 */
export function scheduleOpenDetailFile(file, options) {
  const { openFile } = options
  if (!file || typeof openFile !== 'function') return null

  const fileId = resolveMessageFileId(file)
  if (!fileId && !file.path) return null

  window.setTimeout(() => {
    openFile(file)
  }, OPEN_FILE_DELAY_MS)

  return fileId ? String(fileId) : String(file.path)
}

/**
 * @param {unknown} fileData
 * @param {OpenMessageFileOptions} options
 */
export function openMessageFile(fileData, options) {
  const file = attachmentRecordToDetailFile(fileData)
    || (fileData && typeof fileData === 'object' && !fileData.is_directory
      ? attachmentToDetailFile(fileData)
      : null)
  return scheduleOpenDetailFile(file, options)
}

/**
 * @param {object} mention
 * @param {OpenMessageFileOptions} options
 */
export function openFromMention(mention, options) {
  const file = mentionToDetailFile(mention)
  if (file) return scheduleOpenDetailFile(file, options)

  const data = mention && mention.attrs && mention.attrs.data
  const filePath = data && (data.relative_file_path || data.path || data.file_path)
  if (filePath) {
    return openFileByPath({ filePath, fileName: data.file_name || filePath.split('/').pop() }, options)
  }
  return null
}

/**
 * @param {object} attachment
 * @param {OpenMessageFileOptions} options
 */
export function openFromAttachment(_attachment, _options) {
  // 对话里挂的附件不走预览（避免临时 file_id 导致 /api/files 404）；工作区查看即可
  return null
}

/**
 * @param {object} citation
 * @param {OpenMessageFileOptions} options
 */
export function openFromCitation(citation, options) {
  if (!citation || citation.type === 'url') return null
  const file = citationToDetailFile(citation)
  return scheduleOpenDetailFile(file, options)
}

/**
 * @param {{ filePath: string, fileName?: string }} payload
 * @param {OpenMessageFileOptions} options
 */
export function openFileByPath(payload, options) {
  const filePath = payload && payload.filePath
  if (!filePath) return null

  const attachmentList = options.attachmentList || []
  const matched = findAttachmentByPath(attachmentList, filePath)
  if (matched) {
    return openMessageFile(matched, options)
  }

  const fallback = filePathAttachmentToDetailFile({
    filePath,
    fileName: payload.fileName,
    fileExt: payload.fileExt,
  })
  return scheduleOpenDetailFile(fallback, options)
}

export default {
  scheduleOpenDetailFile,
  openMessageFile,
  openFromMention,
  openFromAttachment,
  openFromCitation,
  openFileByPath,
}
