/**
 * 消息内文件打开 — 对齐原版 openMessageFile.ts / attachmentByFilePath.ts / handleProjectFileMention
 */

export const OPEN_FILE_DELAY_MS = 100

/** @param {unknown} fileData */
export function resolveMessageFileId(fileData) {
  if (!fileData || typeof fileData !== 'object') return null
  const record = /** @type {Record<string, unknown>} */ (fileData)
  const nested = record.data && typeof record.data === 'object'
    ? /** @type {Record<string, unknown>} */ (record.data)
    : null
  return (
    record.file_id
    || record.fileId
    || record.currentFileId
    || record.id
    || (nested && (nested.file_id || nested.fileId))
    || null
  )
}

/** @param {object} mention */
export function getMentionPayloadData(mention) {
  if (!mention) return null
  const attrs = mention.attrs || mention
  const data = (attrs && attrs.data) || mention.data || mention
  return data && typeof data === 'object' ? data : null
}

/** @param {object} mention */
export function mentionToDetailFile(mention) {
  const data = getMentionPayloadData(mention)
  if (!data) return null

  const fileName = data.display_filename
    || data.file_name
    || data.filename
    || data.name
    || '文件'
  const fileId = data.file_id || data.fileId || data.id
  const relativePath = data.relative_file_path || data.path || data.file_path || ''
  const path = relativePath || (fileId ? String(fileId) : '')

  if (!path && !fileId) return null

  return {
    file_id: fileId,
    path,
    name: fileName,
    file_name: fileName,
    display_filename: data.display_filename || fileName,
    file_extension: data.file_extension || inferExtension(fileName),
    relative_file_path: relativePath || undefined,
    display_config: data.display_config,
    size: data.file_size || data.size || 0,
  }
}

/** @param {object} attachment */
export function attachmentToDetailFile(attachment) {
  if (!attachment) return null

  const fileName = attachment.display_filename
    || attachment.file_name
    || attachment.filename
    || attachment.name
    || '文件'
  const fileId = attachment.file_id || attachment.fileId || attachment.id
  const relativePath = attachment.relative_file_path || attachment.path || ''
  const path = relativePath || (fileId ? String(fileId) : '')

  if (!path && !fileId) return null

  return {
    file_id: fileId,
    path,
    name: fileName,
    file_name: fileName,
    display_filename: attachment.display_filename || fileName,
    file_extension: attachment.file_extension || inferExtension(fileName),
    relative_file_path: relativePath || undefined,
    display_config: attachment.display_config,
    size: attachment.contentLength || attachment.size || attachment.file_size || 0,
  }
}

/** @param {object} citation */
export function citationToDetailFile(citation) {
  if (!citation || citation.type === 'url') return null

  const title = citation.title || citation.name || '引用文件'
  const kbId = citation.knowledge_base_id || ''
  const docCode = citation.document_code || ''
  const fileKey = citation.file_key || ''
  const pathKey = docCode || fileKey || kbId || 'unknown'

  return {
    path: `citation/knowledge/${kbId}/${pathKey}`,
    name: title,
    file_name: title,
    file_extension: citation.file_extension || inferExtension(title),
    display_config: {
      type: 'knowledge_search',
      data: {
        type: 'knowledge_search',
        query: title,
        status: 'success',
        summary: {
          message: citation.knowledge_base_name
            ? `知识库：${citation.knowledge_base_name}`
            : '知识库引用',
          document_count: 1,
          shown_document_count: 1,
        },
        documents: [{
          title,
          knowledge_base_id: kbId,
          knowledge_base_name: citation.knowledge_base_name,
          document_code: docCode,
          file_key: fileKey,
          snippets: [],
        }],
      },
    },
  }
}

/** @param {object} pathAttachment */
export function filePathAttachmentToDetailFile(pathAttachment) {
  if (!pathAttachment) return null
  const filePath = pathAttachment.filePath || pathAttachment.file_path || ''
  if (!filePath) return null
  const fileName = pathAttachment.fileName || filePath.split('/').pop() || filePath
  return {
    path: filePath.replace(/^\//, ''),
    name: fileName,
    file_name: fileName,
    file_extension: pathAttachment.fileExt || inferExtension(fileName),
    relative_file_path: filePath.replace(/^\//, ''),
  }
}

function normalizePathForComparison(path) {
  if (!path) return ''
  let normalized = String(path).trim()
  try {
    normalized = decodeURI(normalized)
  } catch (e) {
    // keep original
  }
  normalized = normalized.replace(/^\.\//, '/')
  if (!normalized.startsWith('/')) normalized = `/${normalized}`
  if (normalized.length > 1 && normalized.endsWith('/')) {
    normalized = normalized.slice(0, -1)
  }
  return normalized
}

/**
 * 在附件树中按 relative_file_path 查找文件 — 对齐原版 findAttachmentByPath
 * @param {object[]} attachments
 * @param {string} relativePath
 */
export function findAttachmentByPath(attachments, relativePath) {
  if (!Array.isArray(attachments) || !attachments.length || !relativePath) return null
  const target = normalizePathForComparison(relativePath)

  function walk(items) {
    for (let i = 0; i < items.length; i += 1) {
      const item = items[i]
      if (!item) continue
      if (Array.isArray(item.children) && item.children.length) {
        const nested = walk(item.children)
        if (nested) return nested
      }
      const candidates = [item.relative_file_path, item.path]
      for (let j = 0; j < candidates.length; j += 1) {
        const candidate = candidates[j]
        if (candidate && normalizePathForComparison(candidate) === target) {
          return item
        }
      }
    }
    return null
  }

  return walk(attachments)
}

/** @param {string} fileName */
function inferExtension(fileName) {
  if (!fileName || !fileName.includes('.')) return ''
  return fileName.split('.').pop().toLowerCase()
}

/** @param {object} fileRecord */
export function attachmentRecordToDetailFile(fileRecord) {
  if (!fileRecord) return null
  if (fileRecord.is_directory) return null
  return attachmentToDetailFile(fileRecord)
}
