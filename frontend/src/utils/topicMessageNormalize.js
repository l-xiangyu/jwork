/**
 * 从服务端加载话题消息后做状态归一化
 */

import { isOrphanToolMessage } from '@/utils/topicToolMessage'

function isAssistantFinished(msg) {
  if (!msg || msg.role !== 'assistant') return false
  const status = String(msg.status || '').toLowerCase()
  return status === 'finished' || status === 'error' || status === 'complete'
}

/**
 * 若 assistant 已结束，将仍标记 running 的 tool 消息改为 finished（修复刷新后「思考中」假死）
 * @param {object[]} messages
 * @returns {object[]}
 */
export function normalizeTopicMessagesAfterFetch(messages) {
  const list = Array.isArray(messages) ? messages.slice() : []
  const hasFinishedAssistant = list.some(isAssistantFinished)
  if (!hasFinishedAssistant) return list

  return list
    .filter((msg) => !isOrphanToolMessage(msg))
    .map((msg) => {
      if (!msg || msg.role !== 'tool') return msg

      const toolStatus = msg.tool && msg.tool.status
      const msgStatus = msg.status
      const stillRunning =
        toolStatus === 'running' ||
        msgStatus === 'running' ||
        (!toolStatus && !msgStatus)

      if (!stillRunning) return msg

      const next = { ...msg, status: 'finished' }
      if (next.tool) {
        next.tool = { ...next.tool, status: 'finished' }
      }
      return next
    })
}
