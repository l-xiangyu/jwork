/**
 * ChatAPI 工厂函数
 * 1:1 对齐原版 apis/modules/chat/chat.ts generateChatApi
 *
 * 两个核心通信通道:
 * - socket (ChatWebSocket): 实时消息类操作 (发送消息、创建对话、话题CRUD等)
 * - fetch (axios): HTTP REST API (查询列表、获取详情等)
 */
import { encodeSocketIoMessage } from '@/utils/socketio'
import { genAppMessageId, genRequestId } from '@/utils/random'

// =============================================
// 事件类型常量 (1:1 对齐原版 types/chat)
// =============================================
export const EventType = Object.freeze({
  Login: 'login',
  Control: 'control',
  Stream: 'stream',
  Intermediate: 'intermediate',
  Chat: 'chat',
  AiChat: 'ai_chat',
  UserChat: 'user_chat',
  GroupChat: 'group_chat'
})

export const ControlEventMessageType = Object.freeze({
  OpenConversation: 'open_conversation',
  CloseConversation: 'close_conversation',
  SeenMessages: 'seen_messages',
  CreateTopic: 'create_topic',
  UpdateTopic: 'update_topic',
  DeleteTopic: 'delete_topic',
  TopConversation: 'top_conversation',
  HideConversation: 'hide_conversation',
  MuteConversation: 'mute_conversation',
  RevokeMessage: 'revoke_message'
})

export const IntermediateMessageType = Object.freeze({
  StartConversationInput: 'start_conversation_input',
  EndConversationInput: 'end_conversation_input'
})

// =============================================
// 简单 URL 模板解析（对齐原版 genRequestUrl）
// =============================================
function genRequestUrl(template, params = {}, queries) {
  let url = template
  // 替换 ${paramName} 占位符
  if (params) {
    Object.keys(params).forEach((key) => {
      const value = params[key] != null ? params[key] : ''
      url = url.replace(new RegExp(`\\$\\{${key}\\}`, 'g'), encodeURIComponent(value))
    })
  }
  // 查询参数
  if (queries) {
    const queryParts = []
    Object.keys(queries).forEach((key) => {
      const value = queries[key]
      if (value !== undefined && value !== null) {
        if (Array.isArray(value)) {
          value.forEach((item) => queryParts.push(`${encodeURIComponent(key)}[]=${encodeURIComponent(item)}`))
        } else {
          queryParts.push(`${encodeURIComponent(key)}=${encodeURIComponent(value)}`)
        }
      }
    })
    if (queryParts.length > 0) {
      url += '?' + queryParts.join('&')
    }
  }
  return url
}

// =============================================
// generateChatApi — ChatAPI 工厂
// =============================================
export function generateChatApi(http, socket) {
  return {
    // ========== WebSocket 通信方法 ==========

    /**
     * 登录认证
     * 1:1 对齐原版 login
     */
    login(authorization) {
      return socket.apiSend(
        encodeSocketIoMessage(
          EventType.Login,
          {
            message: {
              type: 'text',
              text: { content: '登录' },
              app_message_id: genAppMessageId()
            },
            conversation_id: ''
          },
          0,
          { authorization }
        )
      )
    },

    /**
     * 发送聊天消息
     * 1:1 对齐原版 chat
     */
    chat(chatType, chatMessage) {
      return socket.apiSend(
        encodeSocketIoMessage(chatType, chatMessage)
      )
    },

    /**
     * 创建对话
     * 1:1 对齐原版 createConversation
     */
    createConversation(receiveType, receiveId) {
      return socket.apiSend(
        encodeSocketIoMessage(
          EventType.Control,
          {
            message: {
              type: ControlEventMessageType.OpenConversation,
              [ControlEventMessageType.OpenConversation]: {
                receive_type: receiveType,
                receive_id: receiveId
              },
              app_message_id: genAppMessageId()
            },
            request_id: genRequestId()
          },
          0
        )
      )
    },

    /**
     * 标记消息已读
     * 1:1 对齐原版 seenMessages
     */
    seenMessages(messageIds) {
      return socket.apiSend(
        encodeSocketIoMessage(EventType.Control, {
          message: {
            type: ControlEventMessageType.SeenMessages,
            [ControlEventMessageType.SeenMessages]: {
              refer_message_ids: messageIds
            },
            app_message_id: genAppMessageId()
          },
          request_id: genRequestId()
        })
      )
    },

    /**
     * 创建话题
     * 1:1 对齐原版 createTopic
     */
    createTopic(topicName, conversationId) {
      return socket.apiSend(
        encodeSocketIoMessage(EventType.Control, {
          message: {
            type: ControlEventMessageType.CreateTopic,
            [ControlEventMessageType.CreateTopic]: {
              name: topicName,
              conversation_id: conversationId
            }
          }
        })
      )
    },

    /**
     * 更新话题
     * 1:1 对齐原版 updateTopic
     */
    updateTopic(conversationId, topicId, topicName) {
      return socket.apiSend(
        encodeSocketIoMessage(EventType.Control, {
          message: {
            type: ControlEventMessageType.UpdateTopic,
            [ControlEventMessageType.UpdateTopic]: {
              id: topicId,
              name: topicName,
              conversation_id: conversationId
            }
          }
        })
      )
    },

    /**
     * 删除话题
     * 1:1 对齐原版 deleteTopic
     */
    deleteTopic(conversationId, topicId) {
      return socket.apiSend(
        encodeSocketIoMessage(EventType.Control, {
          message: {
            type: ControlEventMessageType.DeleteTopic,
            [ControlEventMessageType.DeleteTopic]: {
              id: topicId,
              conversation_id: conversationId
            }
          }
        })
      )
    },

    /**
     * 置顶/取消置顶对话
     * 1:1 对齐原版 topConversation
     */
    topConversation(conversationId, isTop) {
      return socket.apiSend(
        encodeSocketIoMessage(EventType.Control, {
          message: {
            type: ControlEventMessageType.TopConversation,
            [ControlEventMessageType.TopConversation]: {
              conversation_id: conversationId,
              is_top: isTop
            },
            app_message_id: genAppMessageId()
          },
          request_id: genRequestId()
        })
      )
    },

    /**
     * 隐藏对话
     * 1:1 对齐原版 hideConversation
     */
    hideConversation(conversationId) {
      return socket.apiSend(
        encodeSocketIoMessage(EventType.Control, {
          message: {
            type: ControlEventMessageType.HideConversation,
            [ControlEventMessageType.HideConversation]: {
              conversation_id: conversationId
            },
            app_message_id: genAppMessageId()
          },
          request_id: genRequestId()
        })
      )
    },

    /**
     * 免打扰对话
     * 1:1 对齐原版 muteConversation
     */
    muteConversation(conversationId, isNotDisturb) {
      return socket.apiSend(
        encodeSocketIoMessage(EventType.Control, {
          message: {
            type: ControlEventMessageType.MuteConversation,
            [ControlEventMessageType.MuteConversation]: {
              conversation_id: conversationId,
              is_not_disturb: isNotDisturb
            },
            app_message_id: genAppMessageId()
          },
          request_id: genRequestId()
        })
      )
    },

    /**
     * 撤回消息
     * 1:1 对齐原版 revokeMessage
     */
    revokeMessage(messageId) {
      return socket.apiSend(
        encodeSocketIoMessage(EventType.Control, {
          message: {
            type: ControlEventMessageType.RevokeMessage,
            [ControlEventMessageType.RevokeMessage]: {
              refer_message_id: messageId
            },
            app_message_id: genAppMessageId()
          },
          request_id: genRequestId()
        })
      )
    },

    /**
     * 开始对话输入（输入中状态）
     * 1:1 对齐原版 startConversationInput
     */
    startConversationInput(conversationId) {
      return socket.apiSend(
        encodeSocketIoMessage(EventType.Control, {
          message: {
            type: IntermediateMessageType.StartConversationInput,
            [IntermediateMessageType.StartConversationInput]: {
              conversation_id: conversationId
            }
          }
        })
      )
    },

    /**
     * 结束对话输入
     * 1:1 对齐原版 endConversationInput
     */
    endConversationInput(conversationId) {
      return socket.apiSend(
        encodeSocketIoMessage(EventType.Control, {
          message: {
            type: IntermediateMessageType.EndConversationInput,
            [IntermediateMessageType.EndConversationInput]: {
              conversation_id: conversationId
            }
          }
        })
      )
    },

    // ========== HTTP 通信方法 ==========

    /**
     * 获取对话列表
     * 1:1 对齐原版 getConversationList
     */
    getConversationList(ids, options = {}) {
      return http.post(
        genRequestUrl('/api/v1/im/conversations/queries'),
        { ids, ...options }
      )
    },

    /**
     * 获取对话消息
     * 1:1 对齐原版 getConversationMessages
     */
    getConversationMessages(conversationId, data) {
      return http.post(
        genRequestUrl('/api/v1/im/conversations/${conversationId}/messages/queries', { conversationId }),
        data
      )
    },

    /**
     * 批量获取对话消息
     * 1:1 对齐原版 batchGetConversationMessages
     */
    batchGetConversationMessages(data) {
      return http.post(
        genRequestUrl('/api/v1/im/conversations/messages/queries'),
        data
      )
    },

    /**
     * 拉取离线消息（分页）
     * 1:1 对齐原版 messagePull
     */
    messagePull(data) {
      return http.get(
        genRequestUrl('/api/v1/im/messages/page', {}, data)
      )
    },

    /**
     * 拉取当前离线消息
     * 1:1 对齐原版 messagePullCurrent
     */
    messagePullCurrent(data) {
      return http.get(
        genRequestUrl('/api/v1/im/messages', {}, data)
      )
    },

    /**
     * 重连后拉取离线消息
     * 1:1 对齐原版 pullOfflineMessages
     */
    pullOfflineMessages() {
      const lastSeqId = (typeof localStorage !== 'undefined' && localStorage.getItem('lastSeqId')) || '0'
      return this.messagePull({ page_token: lastSeqId })
    },

    /**
     * 获取话题列表
     * 1:1 对齐原版 getTopicList
     */
    getTopicList(conversationId) {
      return http.post(
        genRequestUrl('/api/v1/im/conversations/${conversationId}/topics/queries', { conversationId })
      )
    },

    /**
     * 获取话题消息
     * 1:1 对齐原版 getTopicMessages
     */
    getTopicMessages(topicIds) {
      const topic_ids = typeof topicIds === 'string' ? [topicIds] : topicIds
      return http.post(genRequestUrl('/api/v2/magic/topic/messages'), { topic_ids })
    },

    /**
     * AI 生成话题名
     * 1:1 对齐原版 getMagicTopicName
     */
    getMagicTopicName(conversationId, topicId) {
      return http.put(
        genRequestUrl('/api/v1/im/conversations/${conversationId}/topics/${topicId}/name', {
          conversationId,
          topicId
        })
      )
    },

    /**
     * 创建群聊
     * 1:1 对齐原版 createGroupConversation
     */
    createGroupConversation(data) {
      return http.post(genRequestUrl('/api/v1/contact/groups'), data)
    },

    /**
     * 批量获取群聊详情
     * 1:1 对齐原版 getGroupConversationDetails
     */
    getGroupConversationDetails(data) {
      return http.post(genRequestUrl('/api/v1/contact/groups/queries'), data)
    },

    /**
     * 获取群成员
     * 1:1 对齐原版 getGroupConversationMembers
     */
    getGroupConversationMembers(data) {
      return http.get(
        genRequestUrl(
          '/api/v1/contact/groups/${id}/members',
          { id: data.group_id },
          { page_token: data.page_token }
        )
      )
    },

    /**
     * 添加群成员
     * 1:1 对齐原版 addGroupUsers
     */
    addGroupUsers(data) {
      return http.post(
        genRequestUrl('/api/v1/contact/groups/${id}/members', { id: data.group_id }),
        data
      )
    },

    /**
     * 退出群聊
     * 1:1 对齐原版 leaveGroup
     */
    leaveGroup(data) {
      return http.delete(
        genRequestUrl('/api/v1/contact/groups/${id}/members/self', { id: data.group_id })
      )
    },

    /**
     * 踢出群成员
     * 1:1 对齐原版 kickGroupUsers
     */
    kickGroupUsers(data) {
      return http.delete(
        genRequestUrl('/api/v1/contact/groups/${id}/members', { id: data.group_id }),
        data
      )
    },

    /**
     * 解散群聊
     * 1:1 对齐原版 removeGroup
     */
    removeGroup(data) {
      return http.delete(
        genRequestUrl('/api/v1/contact/groups/${id}', { id: data.group_id })
      )
    },

    /**
     * 更新群信息
     * 1:1 对齐原版 updateGroupInfo
     */
    updateGroupInfo(data) {
      return http.put(
        genRequestUrl('/api/v1/contact/groups/${id}', { id: data.group_id }),
        data
      )
    },

    /**
     * 获取消息已读/接收者列表
     * 1:1 对齐原版 getMessageReceiveList
     */
    getMessageReceiveList(messageId) {
      return http.get(
        genRequestUrl('/api/v1/im/messages/${messageId}/recipients', { messageId })
      )
    },

    /**
     * 获取聊天文件 URL
     * 1:1 对齐原版 getChatFileUrls
     */
    getChatFileUrls(data) {
      return http.post(
        genRequestUrl('/api/v1/im/files/download-urls/queries'),
        data
      )
    },

    /**
     * 获取 AI 助理机器人信息
     * 1:1 对齐原版 getAiAssistantBotInfo
     */
    getAiAssistantBotInfo(data) {
      return http.get(
        genRequestUrl('/api/v1/agents/versions/${userId}/user', { userId: data.user_id })
      )
    },

    /**
     * 更新 AI 对话快捷指令配置
     * 1:1 对齐原版 updateAiConversationQuickInstructionConfig
     */
    updateAiConversationQuickInstructionConfig(data) {
      return http.post(
        genRequestUrl('/api/v1/im/conversations/${conversationId}/instructs', {
          conversationId: data.conversation_id
        }),
        data
      )
    },

    /**
     * 根据 appMessageId 获取消息
     * 1:1 对齐原版 getMessagesByAppMessageId
     */
    getMessagesByAppMessageId(appMessageId) {
      return http.post(
        genRequestUrl('/api/v1/im/messages/app-message-ids/${appMessageId}/queries', { appMessageId }),
        {}
      )
    },

    /**
     * 获取任务列表
     * 1:1 对齐原版 getTaskList
     */
    getTaskList(data) {
      return http.get(genRequestUrl('/api/v1/user/task', {}, data))
    },

    /**
     * 获取任务详情
     * 1:1 对齐原版 getTask
     */
    getTask(id) {
      return http.get(genRequestUrl('/api/v1/user/task/${id}', { id }))
    },

    /**
     * 创建任务
     * 1:1 对齐原版 createTask
     */
    createTask(data) {
      return http.post(genRequestUrl('/api/v1/user/task'), data)
    },

    /**
     * 更新任务
     * 1:1 对齐原版 updateTask
     */
    updateTask(data) {
      return http.put(
        genRequestUrl('/api/v1/user/task/${id}', { id: data.id }),
        data
      )
    },

    /**
     * 删除任务
     * 1:1 对齐原版 deleteTask
     */
    deleteTask(id) {
      return http.delete(genRequestUrl('/api/v1/user/task/${id}', { id }))
    },

    /**
     * 获取可用 AI 助理列表
     * 1:1 对齐原版 getAssistantAvailableList
     */
    getAssistantAvailableList({ page, pageSize, keyword } = {}) {
      return http.get(
        genRequestUrl(
          '/api/v1/agents/chat-mode/available',
          {},
          {
            page,
            page_size: pageSize,
            agent_name: keyword
          }
        )
      )
    }
  }
}
