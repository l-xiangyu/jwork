/**
 * 消息队列 — 简化版对齐原版 useMessageQueue.ts
 * 管理排队待发送的消息（胶囊展示、取消、编辑、立即发送）
 */

let nextId = 1

/**
 * @typedef {Object} QueuedMessage
 * @property {string} id
 * @property {string} text
 * @property {object|null} jsonContent
 * @property {number} timestamp
 * @property {'pending'|'processing'|'failed'} status
 * @property {boolean} [isDeletingLoading]
 * @property {boolean} [isSendingLoading]
 * @property {boolean} [isEditingLoading]
 */

/**
 * @returns {QueuedMessage}
 */
export function createQueuedMessage(text, jsonContent, files) {
  return {
    id: `q_${nextId++}_${Date.now()}`,
    text: text || '',
    jsonContent: jsonContent || null,
    files: Array.isArray(files) ? files : [],
    timestamp: Date.now(),
    status: 'pending',
    isDeletingLoading: false,
    isSendingLoading: false,
    isEditingLoading: false,
  }
}

/**
 * @param {QueuedMessage[]} queue
 */
export function getQueueStats(queue) {
  const total = queue.length
  const pending = queue.filter((m) => m.status === 'pending').length
  const processing = queue.filter((m) => m.status === 'processing').length
  const failed = queue.filter((m) => m.status === 'failed').length
  return { total, pending, processing, failed }
}

/**
 * @param {QueuedMessage[]} queue
 * @param {string} messageId
 */
export function removeQueueMessage(queue, messageId) {
  return queue.filter((m) => m.id !== messageId)
}

/**
 * @param {QueuedMessage[]} queue
 * @param {string} messageId
 * @param {Partial<QueuedMessage>} patch
 */
export function patchQueueMessage(queue, messageId, patch) {
  return queue.map((m) => (m.id === messageId ? { ...m, ...patch } : m))
}

/**
 * 从 TipTap JSON 提取纯文本预览
 * @param {object|string|null} content
 */
export function queueMessagePreview(content) {
  if (!content) return ''
  if (typeof content === 'string') return content
  if (content.type === 'text' && content.text) return content.text
  if (Array.isArray(content.content)) {
    return content.content.map((n) => queueMessagePreview(n)).join('').trim()
  }
  return ''
}
