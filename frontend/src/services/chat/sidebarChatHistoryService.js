/**
 * 侧栏「对话历史」数据加载与跳转 — Home / 对话页共用
 * 数据源：GET /api/projects（按 updatedAt 倒序；可选 name / pageNum / pageSize）
 */
import { fetchProjects } from '@/api/project'
import { syncProjectAgentToStore } from '@/services/chat/conversationAgentService'
import { formatRelativeTimeFromValue, toUnixSeconds } from '@/utils/chat'

/** 对话历史浮层默认每页条数 */
export const SIDEBAR_HISTORY_PAGE_SIZE = 20

/** 搜索防抖 ms */
export const SIDEBAR_HISTORY_SEARCH_DEBOUNCE_MS = 300

/**
 * @typedef {Object} SidebarConversationItem
 * @property {string} id
 * @property {string} title
 * @property {string} current_topic_id
 * @property {string} topicId
 * @property {string} updatedAt
 * @property {string} timeLabel
 * @property {string} [agentSkill]
 */

/**
 * API 项目记录 → 侧栏列表项
 * @param {Object} project
 * @returns {SidebarConversationItem}
 */
export function mapProjectToSidebarItem(project) {
  // 会话维度 = 业务 projectId（D20）；勿用表主键 id
  const id = project.projectId || project.id || ''
  const topicId = project.topicId || id
  const updatedAt = project.updatedAt || project.updateTime || ''
  return {
    id,
    title: project.name || '未命名对话',
    current_topic_id: topicId,
    topicId,
    updatedAt,
    timeLabel: formatRelativeTimeFromValue(updatedAt),
    agentSkill: project.agentSkill || '',
    agentCode: project.agentSkill || '',
    projectFolder: project.projectFolder || '',
  }
}

/** 按更新时间倒序（与后端 listProjects 一致，客户端兜底） */
export function sortProjectsByUpdatedAt(items) {
  return [...(items || [])].sort((a, b) => {
    return toUnixSeconds(b.updatedAt) - toUnixSeconds(a.updatedAt)
  })
}

/**
 * 本地同步侧栏「对话历史」标题（改名成功后不必重拉列表）
 * @param {SidebarConversationItem[]} conversations
 * @param {string} projectId
 * @param {string} title
 * @returns {SidebarConversationItem[]}
 */
export function patchSidebarConversationTitle(conversations, projectId, title) {
  const id = String(projectId || '')
  const name = String(title || '').trim()
  if (!id || !name || !Array.isArray(conversations) || !conversations.length) {
    return conversations || []
  }
  let changed = false
  const next = conversations.map((item) => {
    if (!item || item.id !== id) return item
    if (item.title === name) return item
    changed = true
    return { ...item, title: name }
  })
  return changed ? next : conversations
}

/**
 * 全量加载（无分页）— Bootstrap / 旧调用兼容。
 * @returns {Promise<SidebarConversationItem[]>}
 */
export async function loadSidebarConversations() {
  try {
    const projects = await fetchProjects()
    const list = Array.isArray(projects) ? projects : []
    return sortProjectsByUpdatedAt(list.map(mapProjectToSidebarItem))
  } catch (e) {
    console.warn('[sidebarChatHistory] fetchProjects failed:', e)
    return []
  }
}

/**
 * 分页加载对话历史。
 * @param {{ name?: string, pageNum?: number, pageSize?: number }} [query]
 * @returns {Promise<{ list: SidebarConversationItem[], total: number }>}
 */
export async function loadSidebarConversationsPage(query = {}) {
  const pageNum = Number(query.pageNum) > 0 ? Number(query.pageNum) : 1
  const pageSize = Number(query.pageSize) > 0 ? Number(query.pageSize) : SIDEBAR_HISTORY_PAGE_SIZE
  const name = (query.name || '').trim()
  try {
    const result = await fetchProjects({
      name: name || undefined,
      pageNum,
      pageSize,
    })
    const rows = result && Array.isArray(result.rows) ? result.rows : []
    const total = result && typeof result.total === 'number' ? result.total : rows.length
    return {
      list: rows.map(mapProjectToSidebarItem),
      total,
    }
  } catch (e) {
    console.warn('[sidebarChatHistory] fetchProjects page failed:', e)
    return { list: [], total: 0 }
  }
}

/**
 * 从侧栏历史列表跳转到对应对话页
 * @param {{ router: import('vue-router').default, conversations: Array, store: import('vuex').Store, convId: string }} params
 */
export async function navigateToConversationFromHistory({ router, conversations, store, convId }) {
  if (!convId || !router) return

  if (store) {
    const convItem = (conversations || []).find((c) => c.id === convId)
    await syncProjectAgentToStore({
      store,
      projectId: convId,
      sidebarItems: conversations,
      agentCode: convItem && (convItem.agentCode || convItem.agentSkill),
    })
  }

  const projectRoute = '/project/' + encodeURIComponent(convId)
  if (router.currentRoute.path !== projectRoute) {
    router.push(projectRoute).catch(() => {})
  }
}
