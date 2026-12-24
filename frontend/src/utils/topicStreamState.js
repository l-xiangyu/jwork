/**
 * 话题流式消息状态 — 对齐原版 superMagicStore 流式相关逻辑
 * 原版：docs/magic-master/.../pages/superMagic/stores/index.ts (receiveChunk / getStreamState)
 */

export const STREAM_STAGE = Object.freeze({
  REASONING: 'reasoning_content',
  CONTENT: 'content',
  DONE: 'done',
})

function createEmptyStreamState() {
  return {
    reasoning_content: '',
    content: '',
    tool_calls: [],
    stage: null,
    isFinalMessageReceived: false,
    isStreaming: false,
  }
}

/** 优先取非空字符串，避免空串覆盖有效正文 */
function pickPreferNonEmpty(primary, fallback) {
  if (primary != null && String(primary).length > 0) return primary
  if (fallback != null && String(fallback).length > 0) return fallback
  return primary != null ? primary : fallback
}

function getRawMessageNode(message) {
  if (!message || !message.type) return {}
  return message[message.type] || {}
}

export function transformEnvelopeMessage(seq) {
  const imMessage = (seq && seq.message) || seq || {}
  const node = getRawMessageNode(imMessage)
  return {
    ...imMessage,
    topic_id: imMessage.topic_id,
    type: imMessage.type,
    app_message_id: imMessage.app_message_id,
    send_time: imMessage.send_time,
    status: imMessage.status,
    event: node.event,
    parent_correlation_id: node.parent_correlation_id || '',
    correlation_id: node.correlation_id || (node.tool && node.tool.id) || '',
    role: node.role || 'user',
    seq_id: seq && seq.seq_id,
  }
}

export class TopicStreamState {
  constructor() {
    this.messageNodes = new Map()
    this.toolResponses = new Map()
    this.streamStates = new Map()
    this.topicStreaming = new Map()
    this.activeTopicId = null
  }

  reset() {
    this.messageNodes.clear()
    this.toolResponses.clear()
    this.streamStates.clear()
    this.topicStreaming.clear()
    this.activeTopicId = null
  }

  setActiveTopic(topicId) {
    this.activeTopicId = topicId || null
  }

  getMessageNode(messageId) {
    if (!messageId) return null
    return this.messageNodes.get(messageId) || null
  }

  setMessageNode(messageId, node) {
    if (!messageId) return
    const prev = this.messageNodes.get(messageId) || {}
    this.messageNodes.set(messageId, { ...prev, ...node })
  }

  getToolResponse(topicId, toolCallId) {
    const topicMap = this.toolResponses.get(topicId)
    if (!topicMap) return null
    return topicMap.get(toolCallId) || null
  }

  setToolResponse(topicId, toolCallId, response) {
    if (!topicId || !toolCallId) return
    if (!this.toolResponses.has(topicId)) {
      this.toolResponses.set(topicId, new Map())
    }
    this.toolResponses.get(topicId).set(toolCallId, response)
  }

  getStreamState(topicId, correlationId) {
    if (!topicId || !correlationId) return null
    const topicMap = this.streamStates.get(topicId)
    if (!topicMap) return null
    return topicMap.get(correlationId) || null
  }

  ensureStreamState(topicId, correlationId) {
    if (!this.streamStates.has(topicId)) {
      this.streamStates.set(topicId, new Map())
    }
    const topicMap = this.streamStates.get(topicId)
    if (!topicMap.has(correlationId)) {
      topicMap.set(correlationId, createEmptyStreamState())
    }
    return topicMap.get(correlationId)
  }

  isTopicStreaming(topicId) {
    return !!this.topicStreaming.get(topicId)
  }

  setTopicStreaming(topicId, streaming) {
    if (!topicId) return
    this.topicStreaming.set(topicId, !!streaming)
  }

  /**
   * 接收 super_magic_chunk 流式块
   * @param {string} topicId
   * @param {object} chunkEnvelope super_magic_chunk 消息体
   */
  receiveChunk(topicId, chunkEnvelope) {
    const chunk = chunkEnvelope && chunkEnvelope.super_magic_chunk
    if (!topicId || !chunk) return null

    const correlationId = String(chunk.correlation_id || '')
    if (!correlationId) return null

    const streamState = this.ensureStreamState(topicId, correlationId)
    if (streamState.isFinalMessageReceived) return streamState

    const choice = chunk.choices && chunk.choices[0]
    const delta = choice && choice.delta
    if (!delta) return streamState

    if (choice.finish_reason || chunk.usage) {
      streamState.isFinalMessageReceived = true
      streamState.isStreaming = false
      streamState.stage = STREAM_STAGE.DONE
      this.setTopicStreaming(topicId, false)
    } else {
      streamState.isStreaming = true
      this.setTopicStreaming(topicId, true)
    }

    if (delta.reasoning_content) {
      streamState.reasoning_content += delta.reasoning_content
      streamState.stage = STREAM_STAGE.REASONING
    }

    if (delta.content) {
      streamState.content += delta.content
      streamState.stage = STREAM_STAGE.CONTENT
    }

    const toolCalls = delta.tool_calls || []
    if (toolCalls.length > 0) {
      const tc = toolCalls[0]
      const fn = tc && tc.function
      const toolIndex = (tc && tc.index) || 0
      if (fn && fn.name) {
        streamState.tool_calls[toolIndex] = tc
      } else if (fn && fn.arguments) {
        const existing = streamState.tool_calls[toolIndex] || { function: { arguments: '' } }
        const prevArgs = (existing.function && existing.function.arguments) || ''
        streamState.tool_calls[toolIndex] = {
          ...existing,
          function: {
            ...(existing.function || {}),
            arguments: prevArgs + (fn.arguments || ''),
          },
        }
      }
    }

    this.mergeStreamToNode(correlationId, streamState)
    return streamState
  }

  mergeStreamToNode(messageId, streamState) {
    const node = this.getMessageNode(messageId) || { role: 'assistant' }
    this.setMessageNode(messageId, {
      ...node,
      reasoning_content: streamState.reasoning_content,
      content: streamState.content,
      tool_calls: streamState.tool_calls.filter(Boolean),
      status: streamState.isFinalMessageReceived ? 'finished' : 'running',
    })
  }

  /**
   * 应用完整 super_magic_message 节点（非流式或流式结束后的卡片）
   */
  applyMessageNode(topicId, messageId, rawNode) {
    if (!messageId || !rawNode) return
    this.setMessageNode(messageId, rawNode)
    if (rawNode.role === 'tool' && rawNode.tool && rawNode.tool.id) {
      this.setToolResponse(topicId, rawNode.tool.id, rawNode.tool)
    }
  }

  /**
   * 将 messageNode 合并到列表项用于渲染
   */
  enrichMessage(message) {
    if (!message) return message
    const nodeId = message.app_message_id || message.id
    const node = this.getMessageNode(nodeId)
    if (!node) return message

    const topicId = message.topic_id
    const correlationId = message.correlation_id || nodeId
    const streamState = this.getStreamState(topicId, correlationId)

    const merged = {
      ...message,
      // 空字符串不能覆盖列表里已有正文（SSE 路径写在 message 上，旧 WS node 可能 content:''）
      content: pickPreferNonEmpty(node.content, message.content),
      reasoning_content: pickPreferNonEmpty(node.reasoning_content, message.reasoning_content),
      tool_calls: node.tool_calls || message.tool_calls,
      tool: node.tool || message.tool,
      status: node.status || message.status,
    }

    // 撤回/中断状态以列表消息为准，避免流式缓存把 revoked 盖回 finished
    const listStatus = String(message.status || '').toLowerCase()
    if (listStatus === 'revoked' || listStatus === 'aborted') {
      merged.status = message.status
      merged.is_streaming = false
    }
    // SSE 已结束的助手消息以列表为准，避免空 node 把正文盖掉
    if (listStatus === 'finished' || listStatus === 'error' || listStatus === 'suspended') {
      if (message.content != null && String(message.content).length > 0) {
        merged.content = message.content
      }
      if (message.reasoning_content != null && String(message.reasoning_content).length > 0) {
        merged.reasoning_content = message.reasoning_content
      }
      merged.status = message.status
      merged.is_streaming = false
    }

    if (streamState && listStatus !== 'revoked' && listStatus !== 'aborted') {
      if (streamState.reasoning_content) {
        merged.reasoning_content = streamState.reasoning_content
      }
      if (streamState.content) {
        merged.content = streamState.content
      }
      if (streamState.tool_calls && streamState.tool_calls.length) {
        merged.tool_calls = streamState.tool_calls.filter(Boolean)
      }
      if (streamState.isStreaming) {
        merged.status = 'running'
        merged.is_streaming = true
      }
    }

    return merged
  }

  snapshot() {
    const messageNodes = {}
    this.messageNodes.forEach((v, k) => { messageNodes[k] = v })

    const toolResponses = {}
    this.toolResponses.forEach((topicMap, topicId) => {
      toolResponses[topicId] = {}
      topicMap.forEach((v, k) => { toolResponses[topicId][k] = v })
    })

    return {
      messageNodes,
      toolResponses,
      isStreaming: this.activeTopicId ? this.isTopicStreaming(this.activeTopicId) : false,
    }
  }
}

export const topicStreamState = new TopicStreamState()
