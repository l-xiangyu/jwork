/**
 * 话题 AI 生成中断 — 对齐原版 super_magic_instruction interrupt + suspended 状态
 */

export const TOPIC_INTERRUPT_NOTICE = '任务已终止'

const RUNNING_STATUSES = new Set(['running', 'processing'])

function isRunningStatus(status) {
  return RUNNING_STATUSES.has(status)
}

function suspendToolMessage(message) {
  if (!message || message.role !== 'tool') return message
  const status = message.status
  const toolStatus = message.tool && message.tool.status
  if (!isRunningStatus(status) && !isRunningStatus(toolStatus)) return message
  const next = { ...message, status: 'suspended' }
  if (message.tool) {
    next.tool = { ...message.tool, status: 'suspended' }
  }
  return next
}

function suspendAssistantMessage(message) {
  if (!message || message.role !== 'assistant') return message
  if (!isRunningStatus(message.status) && !message.is_streaming) return message
  return {
    ...message,
    status: 'suspended',
    is_streaming: false,
    interrupt_notice: TOPIC_INTERRUPT_NOTICE,
  }
}

/**
 * 将当前消息列表中的运行中 assistant / tool 标记为 suspended
 * @param {object[]} messages
 * @returns {object[]}
 */
export function applyInterruptToMessages(messages) {
  const list = Array.isArray(messages) ? messages : []
  if (!list.length) return []

  let lastAssistantIdx = -1
  for (let i = list.length - 1; i >= 0; i--) {
    if (list[i] && list[i].role === 'assistant') {
      lastAssistantIdx = i
      break
    }
  }

  return list.map((message, index) => {
    if (message && message.role === 'tool') {
      return suspendToolMessage(message)
    }
    if (index === lastAssistantIdx) {
      return suspendAssistantMessage(message)
    }
    return message
  })
}

export function isMessageSuspended(message) {
  if (!message) return false
  return message.status === 'suspended'
}
