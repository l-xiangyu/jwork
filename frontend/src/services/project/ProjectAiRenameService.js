import { autoRenameProject } from '@/api/project'
import { getUserMessageBodyContent, isUserMessage } from '@/utils/userMessage'
import { applyProjectNameToStore } from '@/services/project/ProjectRenameService'

/** 从消息列表提取首条用户消息文本，供智能命名使用 */
export function deriveQuestionFromMessages(messages) {
  const list = Array.isArray(messages) ? messages : []
  for (const msg of list) {
    if (!isUserMessage(msg)) continue
    const text = String(getUserMessageBodyContent(msg) || '').trim()
    if (text) return text
  }
  return ''
}

/** 统计用户消息条数（用于判断是否首轮） */
export function countUserMessages(messages) {
  const list = Array.isArray(messages) ? messages : []
  let n = 0
  for (const msg of list) {
    if (isUserMessage(msg) && String(getUserMessageBodyContent(msg) || '').trim()) n += 1
  }
  return n
}

/** 汇总用户消息作为对话上下文（后端 LLM 命名输入） */
export function buildConversationContextFromMessages(messages, maxLength = 2000) {
  const list = Array.isArray(messages) ? messages : []
  const parts = []
  for (const msg of list) {
    if (!isUserMessage(msg)) continue
    const text = String(getUserMessageBodyContent(msg) || '').trim()
    if (text) parts.push(text)
  }
  const joined = parts.join('\n')
  if (!joined) return ''
  return joined.length > maxLength ? joined.slice(0, maxLength) : joined
}

/** @deprecated 使用 applyProjectNameToStore */
export const applyAiRenameToStore = applyProjectNameToStore

/**
 * 对话 AI 智能重命名 — 对齐 POST /api/projects/:id/auto-rename
 * 单话题模型下：项目名 = 对话名 = 话题名
 *
 * @param {{ silent?: boolean, firstQuestionOnly?: boolean }} options
 *   silent: 不弹成功 toast（首轮自动命名）
 *   firstQuestionOnly: 只用首条用户问题（首轮自动）；手动重命名用全文上下文
 */
export async function aiRenameProjectConversation(vm, {
  store,
  projectId,
  topicId,
  messages,
  silent = false,
  firstQuestionOnly = false,
}) {
  if (!projectId) {
    throw new Error('缺少对话 ID')
  }

  const question = firstQuestionOnly
    ? deriveQuestionFromMessages(messages)
    : (buildConversationContextFromMessages(messages) || deriveQuestionFromMessages(messages))

  if (!question) {
    const err = new Error('暂无可用对话内容，无法生成名称')
    if (vm && vm.$message) vm.$message.warning(err.message)
    throw err
  }

  let result
  try {
    result = await autoRenameProject(projectId, question)
  } catch (e) {
    if (vm && vm.$message) {
      vm.$message.error(e.message || '智能重命名失败')
    }
    throw e
  }

  const name = result && (result.name || result.title)
  if (!name || !String(name).trim()) {
    const err = new Error('未获取到生成的对话名称')
    if (vm && vm.$message) vm.$message.error(err.message)
    throw err
  }

  const applied = await applyProjectNameToStore(store, {
    projectId,
    topicId,
    name,
    aiNamed: true,
  })
  if (!silent && vm && vm.$message) vm.$message.success('已智能重命名')
  return { name: applied, result }
}

/**
 * 首轮问答成功结束后：仅自动起名一次（用户消息恰好 1 条且尚未 aiNamed）
 * 中途多轮不会改名；手动「AI 自动重命名」走 aiRenameProjectConversation
 */
export async function maybeAutoAiNameAfterFirstTurn(vm, {
  store,
  projectId,
  topicId,
  messages,
}) {
  if (!store || !projectId) return null
  if (countUserMessages(messages) !== 1) return null

  const conv = store.state.conversation.conversations[projectId]
  if (conv && conv.extra && conv.extra.aiNamed) return null

  try {
    return await aiRenameProjectConversation(vm, {
      store,
      projectId,
      topicId,
      messages,
      silent: true,
      firstQuestionOnly: true,
    })
  } catch (e) {
    console.warn('[ProjectAiRename] auto after first turn failed:', e)
    return null
  }
}
