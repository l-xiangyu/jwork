/**
 * Chat Store — 聊天发送消息管理
 * 轻量模块，处理 sendMessage / sendLongMessage 动作
 * 1:1 对齐原版 services/chat/message/MessageService 的发送功能
 */

import { ChatApi } from '@/api/modules/chat'
import { EventType } from '@/api/modules/chat/chat'
import { genAppMessageId } from '@/utils/random'
import store from '@/store'

function getTopicId() {
  var conv = store.state.conversation.currentConversation
  return conv ? conv.current_topic_id : undefined
}

export default {
  namespaced: true,

  state: function () {
    return {
      sending: false,
    }
  },

  mutations: {
    SET_SENDING: function (state, v) {
      state.sending = v
    },
  },

  actions: {
    sendMessage: function (context, payload) {
      var commit = context.commit
      var conversationId = payload.conversationId
      var message = payload.message
      var replyMessageId = payload.replyMessageId
      try {
        commit('SET_SENDING', true)
        return ChatApi.chat(EventType.Chat, {
          message: {
            type: 'text',
            text: { content: message.normalValue },
            app_message_id: genAppMessageId(),
          },
          conversation_id: conversationId,
          topic_id: getTopicId(),
          refer_message_id: replyMessageId,
          attachments: message.files || [],
        })
      } catch (error) {
        console.error('sendMessage error:', error)
        throw error
      } finally {
        commit('SET_SENDING', false)
      }
    },

    sendLongMessage: function (context, payload) {
      var commit = context.commit
      var conversationId = payload.conversationId
      var message = payload.message
      var replyMessageId = payload.replyMessageId
      try {
        commit('SET_SENDING', true)
        return ChatApi.chat(EventType.Chat, {
          message: {
            type: 'long_text',
            text: { content: message.normalValue },
            app_message_id: genAppMessageId(),
          },
          conversation_id: conversationId,
          topic_id: getTopicId(),
          refer_message_id: replyMessageId,
          attachments: message.files || [],
        })
      } catch (error) {
        console.error('sendLongMessage error:', error)
        throw error
      } finally {
        commit('SET_SENDING', false)
      }
    },
  },
}
