/**
 * 话题页进入时补齐 Vuex 上下文（刷新直链、store 为空时）
 */
import Conversation from '@/models/chat/conversation'
import { MessageReceiveType } from '@/constants/chat'
import { fetchProjects } from '@/api/project'
import {
  findProjectRecord,
  syncProjectAgentToStore,
  buildConversationFromProject,
} from '@/services/chat/conversationAgentService'

function readLocalConversations() {
  try {
    const raw = localStorage.getItem('magic_conversations')
    if (!raw) return []
    const parsed = JSON.parse(raw)
    return Array.isArray(parsed) ? parsed : []
  } catch {
    return []
  }
}

function buildConversationFromLocal(item, topicId) {
  if (!item || !item.id) return null
  const itemExtra = item.extra && typeof item.extra === 'object' ? item.extra : {}
  return {
    id: item.id,
    user_id: 'local-user',
    receive_type: item.receive_type || MessageReceiveType.Ai,
    receive_id: item.receive_id || item.agentCode || item.id,
    receive_organization_code: 'default',
    is_not_disturb: item.is_not_disturb || 0,
    is_top: item.is_top || 0,
    is_mark: item.is_mark || 0,
    extra: {
      agentCode: item.agentCode || itemExtra.agentCode || '',
      title: item.title || itemExtra.title || '未命名项目',
      projectName: item.projectName || itemExtra.projectName || '',
      workspace: item.workspace || itemExtra.workspace || 'default',
      ...(itemExtra.aiNamed ? { aiNamed: true } : {}),
    },
    status: 1,
    topic_default_open: false,
    current_topic_id: topicId || item.current_topic_id || '',
    last_receive_message_time: Math.floor(Date.now() / 1000),
  }
}

/** 从项目 API / 会话缓存解析对话显示名（单话题：项目名 = 话题名） */
export function resolveProjectDisplayName(project, conv) {
  const fromProject = project && project.name && String(project.name).trim()
  if (fromProject) return fromProject
  const fromConv = conv && conv.extra && conv.extra.title && String(conv.extra.title).trim()
  if (fromConv) return fromConv
  return '未命名话题'
}

function buildTopicState(topicId, projectId, displayName, existing) {
  return {
    id: topicId,
    name: displayName,
    conversation_id: projectId,
    task_status: (existing && existing.task_status) || 'waiting',
    status: (existing && existing.status) || 'waiting',
    description: existing && existing.description,
    created_at: existing && existing.created_at,
    updated_at: existing && existing.updated_at,
  }
}

/**
 * @param {{ store: import('vuex').Store, projectId: string, topicId: string, workspaceKey?: string }}
 */
export async function bootstrapTopicPageContext({ store, projectId, topicId, workspaceKey }) {
  if (!store || !projectId) return

  let projects = []
  try {
    projects = await fetchProjects()
  } catch (e) {
    console.warn('[TopicPageBootstrap] fetchProjects failed:', e)
  }
  const project = findProjectRecord(projects, projectId)

  let conv = store.state.conversation.conversations[projectId]
  if (!conv) {
    const local = readLocalConversations().find((c) => c.id === projectId)
    let convData = buildConversationFromLocal(local, topicId)
    if (!convData && project) {
      convData = buildConversationFromProject(project)
      if (topicId) convData.current_topic_id = topicId
    }
    if (convData) {
      if (project && project.name) {
        convData.extra = { ...convData.extra, title: project.name }
      }
      store.dispatch('conversation/addNewConversation', convData)
      store.dispatch('conversation/setCurrentConversation', new Conversation(convData))
      conv = store.state.conversation.conversations[projectId]
    }
  }

  await syncProjectAgentToStore({ store, projectId, projects })

  conv = store.state.conversation.conversations[projectId]
  const displayName = resolveProjectDisplayName(project, conv)

  if (conv && topicId && conv.current_topic_id !== topicId) {
    store.dispatch('conversation/updateConversationCurrentTopicId', {
      conversationId: projectId,
      topicId,
    })
  }

  if (topicId) {
    const existing = store.getters['topic/getTopic'](topicId)
    store.dispatch('topic/setCurrentTopic', buildTopicState(topicId, projectId, displayName, existing))
  } else {
    store.dispatch('topic/clearTopicList')
  }

}

export function refreshTopicFileTree(vm) {
  const tree = vm && vm.$refs && vm.$refs.fileTree
  const loadPromise =
    tree && typeof tree.loadFiles === 'function' ? tree.loadFiles() : Promise.resolve()
  return Promise.resolve(loadPromise).then(() => {
    // 树刷新后重载中间已打开预览（Agent 改文件后避免仍显示旧内容）
    refreshOpenFilePreview(vm)
  })
}

/**
 * 重载中间详情区已打开标签内容（不关标签）。
 * @param {object} vm TopicPage 实例
 */
export function refreshOpenFilePreview(vm) {
  const viewer = vm && vm.$refs && vm.$refs.detailViewer
  if (viewer && typeof viewer.refreshOpenTabs === 'function') {
    viewer.refreshOpenTabs()
  }
}

/**
 * 发送带附件后，文件已在服务端绑进工作区，但树默认等到整轮结束才刷。
 * 这里立刻 + 短延迟补刷，避免左侧要手动点刷新才看见。
 * @param {object} vm TopicPage 实例
 * @param {{ delaysMs?: number[] }} [opts]
 * @returns {() => void} 取消后续定时刷新
 */
export function scheduleWorkspaceTreeRefreshAfterAttach(vm, opts = {}) {
  const delaysMs = Array.isArray(opts.delaysMs) && opts.delaysMs.length
    ? opts.delaysMs
    : [0, 500, 1500]
  const timers = []

  const run = () => {
    if (!vm || vm._isDestroyed || vm._isBeingDestroyed) return
    refreshTopicFileTree(vm)
      .then(() => {
        if (typeof vm.syncProjectAttachmentsFromTree === 'function') {
          vm.syncProjectAttachmentsFromTree()
        }
      })
      .catch(() => {})
  }

  delaysMs.forEach((ms) => {
    const delay = Number(ms) || 0
    if (delay <= 0) {
      run()
      return
    }
    timers.push(window.setTimeout(run, delay))
  })

  return function cancel() {
    while (timers.length) {
      window.clearTimeout(timers.pop())
    }
  }
}
