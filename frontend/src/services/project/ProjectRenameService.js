import { renameProject as renameProjectApi } from '@/api/project'
import ConversationDbService from '@/services/chat/conversation/ConversationDbService'
import { ConversationStatus, MessageReceiveType } from '@/constants/chat'

const MAX_PROJECT_NAME_LENGTH = 100

export function validateProjectRenameName(name, originalName) {
  const trimmed = String(name || '').trim()
  if (!trimmed) {
    return { valid: false, error: '项目名称不能为空' }
  }
  if (trimmed.length > MAX_PROJECT_NAME_LENGTH) {
    return { valid: false, error: '项目名称不能超过100字' }
  }
  if (trimmed === String(originalName || '').trim()) {
    return { valid: false, error: null, unchanged: true }
  }
  return { valid: true, name: trimmed }
}

/**
 * 保证 conversation store 有该项目条目（刷新后常缺失，导致改名 API 成功但左侧/顶栏不刷新）
 */
export function ensureConversationShell(store, { projectId, topicId, title }) {
  if (!store || !projectId) return null
  let conv = store.state.conversation.conversations[projectId]
  if (conv) return conv

  const now = Math.floor(Date.now() / 1000)
  const data = {
    id: projectId,
    user_id: '1',
    receive_type: MessageReceiveType.Ai,
    receive_id: '1',
    receive_inputing: false,
    status: ConversationStatus.Normal,
    unread_digits: 0,
    last_receive_message: null,
    is_not_disturb: 0,
    is_top: 0,
    topic_default_open: 1,
    current_topic_id: topicId || null,
    extra: {
      title: String(title || '').trim() || '未命名项目',
    },
    created_at: now,
    updated_at: now,
  }
  store.dispatch('conversation/addNewConversation', data)
  return store.state.conversation.conversations[projectId] || null
}

/**
 * 将项目/对话名称同步到前端 store 与本地会话缓存（单话题：项目名 = 话题名）
 * @param {{ aiNamed?: boolean }} options aiNamed=true 时写入 extra.aiNamed，禁止后续首轮自动改名覆盖
 */
export async function applyProjectNameToStore(store, { projectId, topicId, name, aiNamed }) {
  const trimmed = String(name || '').trim()
  if (!trimmed || !projectId) return null

  ensureConversationShell(store, { projectId, topicId, title: trimmed })

  await store.dispatch('conversation/updateConversationTitle', {
    conversationId: projectId,
    title: trimmed,
    aiNamed: !!aiNamed,
  })

  if (topicId) {
    await store.dispatch('topic/updateTopic', {
      topicId,
      updates: { name: trimmed },
    })
  }

  try {
    const conv = store.state.conversation.conversations[projectId]
    const prevExtra = (conv && conv.extra) || {}
    const extra = { ...prevExtra, title: trimmed }
    if (aiNamed) extra.aiNamed = true

    const existing = await ConversationDbService.getConversation(projectId)
    if (existing) {
      await ConversationDbService.updateConversation(projectId, { extra })
    } else {
      const shell = conv
        ? (typeof conv.toObject === 'function' ? conv.toObject() : { ...conv, extra })
        : { id: projectId, extra, status: 1 }
      shell.extra = extra
      shell.id = projectId
      await ConversationDbService.addConversationsToDB([shell])
    }

    // 兼容首页 localStorage 列表（bootstrap 会读）
    try {
      const raw = localStorage.getItem('magic_conversations')
      const list = raw ? JSON.parse(raw) : []
      if (Array.isArray(list)) {
        const idx = list.findIndex((c) => c && c.id === projectId)
        const patch = {
          id: projectId,
          title: trimmed,
          extra: {
            ...((idx >= 0 && list[idx].extra) || {}),
            title: trimmed,
            ...(aiNamed ? { aiNamed: true } : {}),
          },
        }
        if (idx >= 0) list[idx] = { ...list[idx], ...patch, extra: patch.extra }
        else list.push(patch)
        localStorage.setItem('magic_conversations', JSON.stringify(list))
      }
    } catch (_) { /* ignore */ }
  } catch (e) {
    console.warn('[ProjectRename] persist failed:', e)
  }

  return trimmed
}

/**
 * 手动重命名对话 — 对齐 PUT /api/projects/:id
 * 单话题模型下：项目名 = 对话名 = 话题名
 */
export async function renameProject(vm, {
  store,
  projectId,
  projectName,
  topicId,
}) {
  if (!projectId) {
    throw new Error('缺少对话 ID')
  }

  ensureConversationShell(store, { projectId, topicId, title: projectName })

  const conv = store.state.conversation.conversations[projectId]
  const originalName =
    (conv && conv.extra && conv.extra.title) || projectName || '未命名项目'

  const validation = validateProjectRenameName(projectName, originalName)
  if (!validation.valid) {
    if (validation.unchanged) return { cancelled: true }
    throw new Error(validation.error || '项目名称无效')
  }

  const nextName = validation.name
  const resolvedTopicId = topicId
    || (store.state.topic.currentTopic && store.state.topic.currentTopic.id)
    || ''

  try {
    await renameProjectApi(projectId, nextName)
  } catch (e) {
    if (vm && vm.$message) {
      vm.$message.error(e.message || '重命名失败')
    }
    throw e
  }

  await applyProjectNameToStore(store, {
    projectId,
    topicId: resolvedTopicId,
    name: nextName,
    aiNamed: true,
  })

  if (vm && vm.$message) vm.$message.success('重命名成功')
  return { name: nextName }
}
