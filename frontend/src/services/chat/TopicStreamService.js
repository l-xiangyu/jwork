/**
 * 话题 WebSocket 流式消息服务
 * 对齐原版 IntermediateMessageApplyService + superMagicStore.receiveChunk
 */
import chatWebSocket from '@/api/clients/chatWebSocket'
import { EventType, IntermediateMessageType } from '@/api/modules/chat/chat'
import { topicStreamState, transformEnvelopeMessage } from '@/utils/topicStreamState'

class TopicStreamService {
  constructor() {
    this._boundHandler = null
    this._onChange = null
    this._topicId = null
    this._messages = []
    this._showLoading = false
  }

  /**
   * @param {object} options
   * @param {string} options.topicId
   * @param {Array} options.messages 当前消息列表引用
   * @param {Function} options.onChange 状态变更回调
   */
  bind({ topicId, messages, onChange }) {
    this.unbind()
    this._topicId = topicId
    this._messages = messages
    this._onChange = onChange
    topicStreamState.setActiveTopic(topicId)

    this._boundHandler = (event) => this._handleBusinessMessage(event)
    chatWebSocket.on('businessMessage', this._boundHandler)
  }

  unbind() {
    if (this._boundHandler) {
      chatWebSocket.off('businessMessage', this._boundHandler)
      this._boundHandler = null
    }
    this._topicId = null
    this._onChange = null
  }

  setShowLoading(show) {
    this._showLoading = !!show
    this._emitChange()
  }

  setMessages(messages) {
    this._messages = messages
  }

  _emitChange() {
    if (!this._onChange) return
    this._onChange({
      snapshot: topicStreamState.snapshot(),
      showLoading: this._showLoading,
      isStreaming: topicStreamState.isTopicStreaming(this._topicId),
    })
  }

  _handleBusinessMessage({ type, payload }) {
    if (!payload || !this._topicId) return

    if (type === EventType.Intermediate) {
      this._handleIntermediate(payload)
      return
    }

    if (type === EventType.Chat || type === EventType.Stream) {
      this._handleChatPayload(payload)
    }
  }

  _handleIntermediate(payload) {
    const seq = payload && payload.seq
    const message = seq && seq.message
    if (!message || !message.type) return

    const msgTopicId = message.topic_id || message.chat_topic_id
    if (msgTopicId && msgTopicId !== this._topicId) return

    switch (message.type) {
      case IntermediateMessageType.StartConversationInput:
        this.setShowLoading(true)
        topicStreamState.setTopicStreaming(this._topicId, true)
        break
      case IntermediateMessageType.EndConversationInput:
        this.setShowLoading(false)
        topicStreamState.setTopicStreaming(this._topicId, false)
        break
      case 'super_magic_chunk':
        topicStreamState.receiveChunk(this._topicId, message)
        this._upsertStreamingAssistant(message)
        this.setShowLoading(true)
        this._emitChange()
        break
      case 'raw':
        this._applyRawStream(message)
        break
      default:
        if (message.type === 'super_magic_message') {
          this._applySuperMagicMessage(seq)
        }
        break
    }
  }

  _handleChatPayload(payload) {
    const seq = payload && payload.seq
    if (!seq || !seq.message) return
    const message = seq.message
    const msgTopicId = message.topic_id || message.chat_topic_id
    if (msgTopicId && msgTopicId !== this._topicId) return

    if (message.type === 'super_magic_message') {
      this._applySuperMagicMessage(seq)
    }
  }

  _applyRawStream(message) {
    const raw = message.raw && message.raw.raw_data
    if (!raw || !raw.correlation_id) return
    const streamState = topicStreamState.ensureStreamState(this._topicId, raw.correlation_id)
    if (raw.content) {
      streamState.content = raw.content
      streamState.stage = 'content'
      streamState.isStreaming = raw.stream_status !== 3
      topicStreamState.mergeStreamToNode(raw.correlation_id, streamState)
      topicStreamState.setTopicStreaming(this._topicId, streamState.isStreaming)
      this._emitChange()
    }
  }

  _applySuperMagicMessage(seq) {
    const imMessage = seq.message
    const appMessageId = imMessage.app_message_id
    const rawNode = imMessage[imMessage.type] || {}
    topicStreamState.applyMessageNode(this._topicId, appMessageId, rawNode)

    const item = transformEnvelopeMessage(seq)
    const idx = this._messages.findIndex((m) => m.app_message_id === appMessageId || m.id === appMessageId)
    if (idx >= 0) {
      this._messages.splice(idx, 1, { ...this._messages[idx], ...item })
    } else if (rawNode.role === 'tool' || rawNode.role === 'assistant') {
      this._messages.push(item)
    }

    if (rawNode.role === 'assistant' && rawNode.status === 'finished') {
      topicStreamState.setTopicStreaming(this._topicId, false)
      this.setShowLoading(false)
    }

    this._emitChange()
  }

  _upsertStreamingAssistant(chunkMessage) {
    const correlationId = chunkMessage.super_magic_chunk && chunkMessage.super_magic_chunk.correlation_id
    if (!correlationId) return

    const exists = this._messages.some(
      (m) => m.app_message_id === correlationId || m.correlation_id === correlationId,
    )
    if (!exists) {
      this._messages.push({
        id: correlationId,
        app_message_id: correlationId,
        correlation_id: correlationId,
        role: 'assistant',
        status: 'running',
        topic_id: this._topicId,
        send_time: Math.floor(Date.now() / 1000),
        is_streaming: true,
      })
    }
  }

  /**
   * 模拟流式输出（开发/测试用）
   */
  simulateStream(topicId, correlationId, chunks, onDone) {
    topicStreamState.setActiveTopic(topicId)
    topicStreamState.setTopicStreaming(topicId, true)
    this.setShowLoading(true)

    let index = 0
    const tick = () => {
      if (index >= chunks.length) {
        const streamState = topicStreamState.ensureStreamState(topicId, correlationId)
        streamState.isFinalMessageReceived = true
        streamState.isStreaming = false
        streamState.stage = 'done'
        topicStreamState.mergeStreamToNode(correlationId, streamState)
        topicStreamState.setTopicStreaming(topicId, false)
        this.setShowLoading(false)
        this._emitChange()
        if (onDone) onDone()
        return
      }

      const chunk = chunks[index]
      topicStreamState.receiveChunk(topicId, {
        super_magic_chunk: {
          correlation_id: correlationId,
          choices: [{ delta: chunk, finish_reason: index === chunks.length - 1 ? 'stop' : null }],
          usage: index === chunks.length - 1 ? { total_tokens: 1 } : null,
        },
      })
      this._upsertStreamingAssistant({
        super_magic_chunk: { correlation_id: correlationId },
      })
      this._emitChange()
      index += 1
      setTimeout(tick, 80)
    }

    tick()
  }
}

export const topicStreamService = new TopicStreamService()
export default topicStreamService
