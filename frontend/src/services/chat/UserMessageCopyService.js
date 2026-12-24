/**
 * 用户消息复制 — 对齐原版 UserCard.tsx MenuKey.CopyMessage
 */
import { copyWithMetadata } from '@/utils/clipboardHelpers'
import {
  getMessageMentions,
  getUserMessageBodyContent,
  extractPlainTextFromContent,
} from '@/utils/userMessage'

const DESIGN_MARKER_TYPE = 'design_marker'

/**
 * @param {object} message
 * @returns {string|undefined}
 */
function getRichTextContent(message) {
  if (!message) return undefined
  const rich = message.rich_text && message.rich_text.content
  if (rich) return typeof rich === 'string' ? rich : JSON.stringify(rich)
  const raw = message.raw_content && message.raw_content.rich_text && message.raw_content.rich_text.content
  if (raw) return typeof raw === 'string' ? raw : JSON.stringify(raw)
  const content = message.content
  if (typeof content === 'string' && content.trim().startsWith('{')) return content
  return undefined
}

/**
 * @param {string|undefined} richTextContent
 * @returns {unknown[]}
 */
function extractMarkerMentionsFromContent(richTextContent) {
  if (!richTextContent) return []
  try {
    const doc = JSON.parse(richTextContent)
    const markers = []
    const walk = (node) => {
      if (!node) return
      if (node.type === 'mention' && node.attrs && node.attrs.type === DESIGN_MARKER_TYPE) {
        markers.push({
          type: 'mention',
          attrs: { type: DESIGN_MARKER_TYPE, data: node.attrs.data },
        })
      }
      if (Array.isArray(node.content)) node.content.forEach(walk)
    }
    walk(doc)
    return markers
  } catch (e) {
    return []
  }
}

/**
 * @param {object} message
 * @param {{ sourceProjectId?: string }} [options]
 */
export async function copyUserMessage(message, options = {}) {
  const richTextContent = getRichTextContent(message)
  let plainText = getUserMessageBodyContent(message)
  if (richTextContent) {
    try {
      plainText = extractPlainTextFromContent(JSON.parse(richTextContent)) || plainText
    } catch (e) {
      // keep plainText from body helper
    }
  }

  const markerMentions = extractMarkerMentionsFromContent(richTextContent)
  const originalMentions = getMessageMentions(message)
  const otherMentions = originalMentions.filter(
    (mention) => (mention.attrs && mention.attrs.type) !== DESIGN_MARKER_TYPE,
  )
  const allMentions = [...markerMentions, ...otherMentions]

  await copyWithMetadata(plainText, {
    richText: richTextContent,
    mentions: allMentions,
    type: message.type,
    messageId: message.id || message.app_message_id,
    sourceProjectId: options.sourceProjectId,
  })
}
