/**
 * HomeSendService — 工作台首页消息发送编排
 * D20：会话维度仅 project_id；无独立话题。
 */
import Conversation from '@/models/chat/conversation'
import { MessageReceiveType } from '@/constants/chat'
import { createProject } from '@/api/project'

/** 项目对话页路由（D20） */
export function buildProjectRoute(projectId) {
  return '/project/' + encodeURIComponent(projectId)
}

/**
 * @deprecated D20 后与 {@link buildProjectRoute} 相同；保留签名以免旧调用方立刻炸。
 * topicId 参数忽略。
 */
export function buildTopicRoute(conversationId, topicId) {
  void topicId
  return buildProjectRoute(conversationId)
}

/** 是否处于首页空态（无活跃项目） */
export function isHomeEmptyState(conversationId, topicId) {
  void topicId
  return !conversationId
}

/** 从首条消息生成项目标题 */
export function deriveProjectTitle(message) {
  const text = String(message || '').trim()
  if (!text) return '新对话'
  return text.length > 20 ? text.slice(0, 20) + '...' : text
}

/** 消息发送超时（毫秒） */
export const SEND_TIMEOUT_MS = 120000

export function createSendTimeoutError() {
  return new Error('请求超时，请稍后重试')
}

/** Promise 超时包装 */
export function withTimeout(promise, ms) {
  var timeoutMs = ms || SEND_TIMEOUT_MS
  return Promise.race([
    promise,
    new Promise(function (_resolve, reject) {
      setTimeout(function () {
        reject(createSendTimeoutError())
      }, timeoutMs)
    }),
  ])
}

/**
 * 确保存在项目（conversation）；D20 无独立话题，返回的 topicId 仅兼容旧调用方（= projectId）
 * @returns {{ conversationId: string, topicId: string, createdProject: boolean, createdTopic: boolean, name?: string, projectFolder?: string, workspace?: string }}
 */
export async function ensureProjectAndTopic({
  store,
  agentCode,
  messagePreview,
  workspaceName,
  existingConversationId,
  existingTopicId,
}) {
  let conversationId = existingConversationId || ''
  let topicId = existingTopicId || conversationId || ''
  let createdProject = false
  let createdTopic = false

  if (!conversationId) {
    const title = deriveProjectTitle(messagePreview)
    const res = await createProject({
      name: title,
    })

    conversationId = (res && (res.projectId || res.id)) || ''
    topicId = conversationId
    const projectName = (res && (res.projectFolder || res.name)) || title
    const workspace = (res && res.workspace) || workspaceName || 'default'
    const displayTitle = (res && res.name) || title

    if (!conversationId) {
      throw new Error('创建对话失败：缺少 projectId')
    }

    const convData = {
      id: conversationId,
      user_id: 'local-user',
      receive_type: MessageReceiveType.Ai,
      receive_id: agentCode || '',
      receive_organization_code: 'default',
      extra: {
        title: displayTitle,
        projectName,
        workspace,
        agentCode: agentCode || '',
      },
      topic_default_open: true,
      status: 1,
      current_topic_id: topicId,
      last_receive_message_time: Math.floor(Date.now() / 1000),
    }

    store.dispatch('conversation/addNewConversation', convData)
    const conv = new Conversation(convData)
    store.dispatch('conversation/setCurrentConversation', conv)
    store.dispatch('conversation/updateConversationCurrentTopicId', {
      conversationId,
      topicId,
    })
    store.dispatch('topic/setCurrentTopic', {
      id: topicId,
      name: displayTitle,
      conversation_id: conversationId,
      task_status: 'waiting',
      status: 'waiting',
    })

    createdProject = true
    createdTopic = true

    store.dispatch('editor/setConversationId', conversationId)
    store.dispatch('editor/setTopicId', topicId)

    return {
      conversationId,
      topicId,
      createdProject,
      createdTopic,
      name: displayTitle,
      projectFolder: projectName,
      workspace,
    }
  }

  if (!topicId) {
    topicId = conversationId
  }

  store.dispatch('editor/setConversationId', conversationId)
  store.dispatch('editor/setTopicId', topicId)

  return { conversationId, topicId, createdProject, createdTopic }
}
