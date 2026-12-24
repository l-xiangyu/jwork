/** @param {object} message */
export function getMessageCopyId(message) {
  if (!message) return ''
  return (
    message.message_id ||
    message.id ||
    message.app_message_id ||
    message.seq_id ||
    ''
  )
}

/**
 * 截取到目标消息（含）的消息列表
 * @param {object[]} messages
 * @param {string} messageId
 */
export function sliceMessagesUpTo(messages, messageId) {
  if (!Array.isArray(messages) || !messageId) return []
  const index = messages.findIndex((msg) => getMessageCopyId(msg) === messageId)
  if (index < 0) return messages.slice()
  return messages.slice(0, index + 1)
}

/**
 * @param {string} sourceName
 */
export function buildCopiedTopicName(sourceName) {
  const base = String(sourceName || '新话题').trim() || '新话题'
  return `${base}_复制`
}
