import { extractCitations, getAssistantDisplayContent } from '@/utils/citations'

const FINISHED_STATUSES = new Set(['finished', 'completed', 'done'])

/** @param {object} message */
export function isAssistantMessage(message) {
  if (!message) return false
  return message.role === 'assistant' || message.role === 'tool'
}

/** @param {object} message */
export function getAssistantRawContent(message) {
  if (!message) return ''
  if (typeof message.content === 'string') return message.content
  if (message.text && typeof message.text.content === 'string') return message.text.content
  if (message.markdown && typeof message.markdown.content === 'string') return message.markdown.content
  return ''
}

/** @param {object} message */
export function getAssistantReasoningContent(message) {
  if (!message) return ''
  if (typeof message.reasoning_content === 'string') return message.reasoning_content
  if (message.text && typeof message.text.reasoning_content === 'string') return message.text.reasoning_content
  return ''
}

/** @param {object} message */
export function isReasoningSegmentMessage(message) {
  if (!message || message.role !== 'assistant') return false
  if (message.kind === 'reasoning') return true
  if (message.payload && message.payload.kind === 'reasoning') return true
  return false
}

/** 思考后的人话进度（不是最终「已完成」答复） */
export function isNarrationMessage(message) {
  if (!message || message.role !== 'assistant') return false
  if (message.kind === 'narration') return true
  if (message.payload && message.payload.kind === 'narration') return true
  return false
}

/** 同一步跟了工具后被丢弃的人话（不展示） */
export function isSuppressedNarrationMessage(message) {
  if (!message || message.role !== 'assistant') return false
  if (message.kind === 'narration_suppressed') return true
  if (message.payload && message.payload.kind === 'narration_suppressed') return true
  return false
}

/** @param {object} message */
export function getNarrationDisplayText(message) {
  if (!message) return ''
  if (typeof message.content === 'string') return message.content
  return getAssistantRawContent(message)
}

/** @param {object} message */
export function isReasoningStreaming(message) {
  if (!message) return false
  if (!getAssistantReasoningContent(message).trim()) return false
  // 已收束的思考段不再转圈
  if (isAssistantFinished(message) || isAssistantSuspended(message)) return false
  if (!isAssistantStreaming(message)) return false
  return true
}

/** @param {object} message */
export function getAssistantToolCalls(message) {
  if (!message || !Array.isArray(message.tool_calls)) return []
  return message.tool_calls.filter(Boolean)
}

/** @param {object} message */
export function isAssistantStreaming(message) {
  if (!message) return false
  if (message.is_streaming || message.streaming) return true
  const status = message.status || message.task_status
  return status === 'running' || status === 'processing' || status === 'streaming'
}

/** @param {object} message */
export function isAssistantFinished(message) {
  if (!message) return false
  const status = message.status || message.task_status
  return FINISHED_STATUSES.has(status)
}

/** @param {object} message */
export function isAssistantSuspended(message) {
  if (!message) return false
  const status = message.status || message.task_status
  return status === 'suspended'
}

/** @param {object} message */
export function getAssistantCitations(message) {
  return extractCitations(getAssistantRawContent(message))
}

/** @param {object} message */
export function getAssistantRenderableContent(message) {
  const raw = getAssistantRawContent(message)
  return getAssistantDisplayContent(raw, isAssistantStreaming(message))
}

/** @param {object} message */
export function getRoundConsumptionPoints(message) {
  if (!message || !isAssistantFinished(message)) return 0
  const usage = message.usage || {}
  if (usage.type === 'task_points' || usage.type === 'TaskPoints') {
    const detail = usage.detail || {}
    return detail.consume || detail.points || 0
  }
  return message.consume_points || message.points || 0
}

/**
 * 从本轮对应的用户消息提取模型信息
 * @param {object} userMessage
 */
export function getRoundModels(userMessage) {
  if (!userMessage) return []
  const extra = userMessage.extra && userMessage.extra.super_agent
  if (!extra) return []
  const models = []
  const pushModel = (data) => {
    if (!data || !data.model_id) return
    models.push({
      modelId: data.model_id,
      modelName: data.model_name || data.model_id,
      modelIcon: data.model_icon || '',
    })
  }
  pushModel(extra.model)
  pushModel(extra.image_model)
  pushModel(extra.video_model)
  return models
}

/**
 * 解析 AI 回复使用的模型展示名（用户消息 extra 优先，assistant 字段兜底）
 * @param {object} assistantMessage
 * @param {object|null} previousUserMessage
 */
export function getAssistantModelLabel(assistantMessage, previousUserMessage) {
  const models = getRoundModels(previousUserMessage)
  if (models.length) {
    return models.map((model) => model.modelName).join('、')
  }
  if (!assistantMessage) return ''
  return assistantMessage.model_name || assistantMessage.model_id || ''
}

/** @param {object} message */
export function getFollowUpSuggestions(message) {
  if (!message) return []
  const list = message.suggestions || message.follow_up_suggestions || []
  return Array.isArray(list) ? list.filter(Boolean) : []
}

/** @param {Array} messages @param {number} assistantIndex */
export function findPreviousUserMessage(messages, assistantIndex) {
  if (!Array.isArray(messages) || assistantIndex < 0) return null
  for (let i = assistantIndex - 1; i >= 0; i--) {
    const msg = messages[i]
    if (msg && msg.role === 'user') return msg
  }
  return null
}
