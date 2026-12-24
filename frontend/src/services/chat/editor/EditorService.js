/**
 * EditorService — 编辑器服务
 * 1:1 对齐原版 services/chat/editor/EditorService.ts
 *
 * 核心功能：
 *   - send: 发送消息(区分长/短消息)
 */

/** Stores */
import store from '@/store'

/**
 * @typedef {Object} SendData
 * @property {JSONContent|undefined} jsonValue
 * @property {string} normalValue
 * @property {Array} files
 * @property {boolean} onlyTextContent
 * @property {boolean} [isLongMessage]
 */

class EditorService {
  /**
   * 发送消息
   * 1:1 对齐原版 send
   * @param {SendData} data
   */
  send({ jsonValue, normalValue, onlyTextContent = true, files, isLongMessage = false }) {
    const currentConversation = store.state.conversation.currentConversation
    if (!(currentConversation && currentConversation.id)) {
      console.error('请先选择一个会话')
      return
    }

    const replyMessageId = store.state.reply.replyMessageId
    var conv = currentConversation
    var conversationId = (conv && conv.id) || ''

    // Note: MessageService.sendMessage and sendLongMessage will be implemented
    // as part of 子功能 7 (ChatMessageList). For now, use WebSocket directly.
    if (isLongMessage) {
      // Long message — send as file
      store.dispatch('chat/sendLongMessage', {
        conversationId,
        message: { jsonValue, normalValue, onlyTextContent, files },
        replyMessageId,
      })
    } else {
      // Short message — send via WebSocket
      store.dispatch('chat/sendMessage', {
        conversationId,
        message: { jsonValue, normalValue, onlyTextContent, files },
        replyMessageId,
      })
    }

    // 关闭文生图启动页
    // Note: startPage functionality not yet implemented
  }
}

export default new EditorService()
