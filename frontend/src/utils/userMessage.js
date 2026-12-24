import { formatUserMessageTimestamp } from '@/utils/messageTimeFormat'

export const MENTION_ITEM_TYPES = {
  PROJECT_FILE: 'project_file',
  UPLOAD_FILE: 'upload_file',
}

const SOURCE_CHANNEL_LABELS = {
  dingtalk: '钉钉',
  lark: '飞书',
  wechat: '微信',
  wecom: '企业微信',
}

/** @param {object} message */
export function isUserMessage(message) {
  if (!message) return false
  return message.role === 'user' || message.is_self === true
}

/** @param {object} message */
export function getMessageSendTime(message) {
  if (!message) return undefined
  if (message.send_time != null) return message.send_time
  if (message.sendTime != null) return message.sendTime
  if (message.createdAt != null) return message.createdAt
  return message.created_at
}

/** @param {object} message */
export function getMessageTimestampLabel(message) {
  return formatUserMessageTimestamp(getMessageSendTime(message))
}

/** @param {object} message */
export function getMessageMentions(message) {
  if (!message) return []
  const extra = message.extra && message.extra.super_agent
  const list = (extra && extra.mentions) || message.mentions || []
  return Array.isArray(list) ? list : []
}

/** @param {object} message */
export function getMessageAttachments(message) {
  if (!message || !Array.isArray(message.attachments)) return []
  return message.attachments
}

/** 从 mentions 中提取项目文件/上传文件类型 — 对齐原版 UserCard attachments */
export function getMessageFileMentions(message) {
  return getMessageMentions(message).filter((mention) => {
    const type = getMentionType(mention)
    return type === MENTION_ITEM_TYPES.PROJECT_FILE || type === MENTION_ITEM_TYPES.UPLOAD_FILE
  })
}

/** 是否有文件提及或附件（用于附件指示按钮） */
export function hasMessageFileReferences(message) {
  return getMessageFileMentions(message).length > 0 || getMessageAttachments(message).length > 0
}

/** @param {object} message */
export function getMessageSourceChannel(message) {
  const extra = message && message.extra && message.extra.super_agent
  const source = (extra && extra.source) || (message && message.source)
  const channel = source && source.channel
  if (!channel || !SOURCE_CHANNEL_LABELS[channel]) return null
  return {
    channel,
    label: SOURCE_CHANNEL_LABELS[channel],
  }
}

/**
 * 从 TipTap JSON 或纯文本提取展示用文本
 * @param {string|object|undefined} content
 */
export function extractPlainTextFromContent(content) {
  if (!content) return ''
  if (typeof content === 'string') {
    const trimmed = content.trim()
    if (!trimmed.startsWith('{') && !trimmed.startsWith('[')) return content
    try {
      return extractPlainTextFromContent(JSON.parse(trimmed))
    } catch (e) {
      return content
    }
  }
  if (typeof content === 'object' && content.type === 'doc' && Array.isArray(content.content)) {
    return content.content.map(extractPlainTextFromNode).join('\n').trim()
  }
  return ''
}

function extractPlainTextFromNode(node) {
  if (!node) return ''
  if (node.type === 'text' && typeof node.text === 'string') return node.text
  if (Array.isArray(node.content)) {
    return node.content.map(extractPlainTextFromNode).join('')
  }
  return ''
}

/**
 * 去掉服务端注入的附件正文块（历史脏数据兼容）。
 * 注入格式见 ChatAttachmentTurnSupport：{@code <attached_files>…</attached_files>}
 * @param {string} text
 * @returns {string}
 */
export function stripAttachedFilesInject(text) {
  if (!text || typeof text !== 'string') return ''
  return text
    .replace(/\n*\s*<attached_files>[\s\S]*?<\/attached_files>\s*/gi, '')
    .replace(/\n{3,}/g, '\n\n')
    .trimEnd()
}

/** @param {object} message */
export function getUserMessageBodyContent(message) {
  if (!message) return ''
  if (typeof message.content === 'string' && message.content.trim()) {
    return stripAttachedFilesInject(message.content)
  }
  const rich = message.rich_text && message.rich_text.content
  if (rich) {
    const extracted = typeof rich === 'string' ? rich : extractPlainTextFromContent(rich)
    return stripAttachedFilesInject(extracted)
  }
  const raw = message.raw_content && message.raw_content.rich_text && message.raw_content.rich_text.content
  if (raw) {
    const extracted = typeof raw === 'string' ? raw : extractPlainTextFromContent(raw)
    return stripAttachedFilesInject(extracted)
  }
  return ''
}

/** @param {object} mention */
export function getMentionDisplayName(mention) {
  const attrs = mention && mention.attrs
  const data = (attrs && attrs.data) || mention.data || {}
  const type = (attrs && attrs.type) || mention.type || ''
  const raw =
    data.nameCn ||
    data.display_filename ||
    data.file_name ||
    data.filename ||
    data.name ||
    data.path ||
    data.title ||
    '文件'
  // 技能 / MCP：对话里展示 @中文名
  if (type === 'skill' || type === 'mcp') {
    return raw && raw.charAt(0) === '@' ? raw : `@${raw}`
  }
  return raw
}

/** @param {object} mention */
export function getMentionType(mention) {
  const attrs = mention && mention.attrs
  return (attrs && attrs.type) || mention.type || ''
}

/** @param {number|undefined} bytes */
export function formatAttachmentSize(bytes) {
  if (!bytes || !Number.isFinite(bytes)) return ''
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`
}

/** @param {object} attachment */
export function getAttachmentDisplayName(attachment) {
  if (!attachment) return '文件'
  const config = attachment.display_config
  if (config && config.name) return config.name
  return attachment.display_filename || attachment.file_name || attachment.filename || '文件'
}

/** @param {object} attachment */
export function getAttachmentExtension(attachment) {
  if (!attachment) return ''
  if (attachment.file_extension) return attachment.file_extension
  const name = getAttachmentDisplayName(attachment)
  const parts = name.split('.')
  return parts.length > 1 ? parts.pop().toLowerCase() : ''
}
