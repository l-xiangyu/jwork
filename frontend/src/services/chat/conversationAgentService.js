/**
 * 对话（项目）关联的 AI 员工 code 解析与 Vuex 同步
 * 数据源优先级：侧栏 / 项目 API / store；缺省不写死产品 code，交给雇佣列表或后端 detect。
 */
import { fetchProjects } from '@/api/project'
import { MessageReceiveType } from '@/constants/chat'
import { normalizeAgentCode, pickAgentCode } from '@/constants/agentCodes'

export { normalizeAgentCode, pickAgentCode } from '@/constants/agentCodes'
export { DEFAULT_AGENT_CODE } from '@/constants/agentCodes'

/**
 * @param {import('vuex').Store} store
 * @param {string} projectId
 */
export function readAgentCodeFromStore(store, projectId) {
  const conv =
    store &&
    store.state &&
    store.state.conversation &&
    store.state.conversation.conversations &&
    store.state.conversation.conversations[projectId]
  const code = conv && conv.extra && conv.extra.agentCode
  return normalizeAgentCode(code)
}

/**
 * @param {Array<{ id: string, agentCode?: string, agentSkill?: string }>} sidebarItems
 * @param {string} projectId
 */
export function readAgentCodeFromSidebar(sidebarItems, projectId) {
  const item = (sidebarItems || []).find((c) => c.id === projectId)
  if (!item) return ''
  return normalizeAgentCode(item.agentCode || item.agentSkill)
}

/**
 * @param {Array<{ id?: string, projectId?: string, agentSkill?: string }>} projects
 * @param {string} projectId
 */
export function findProjectAgentSkill(projects, projectId) {
  const project = (projects || []).find((p) => (p.projectId || p.id) === projectId)
  if (!project) return ''
  return normalizeAgentCode(project.agentSkill)
}

export function findProjectRecord(projects, projectId) {
  return (projects || []).find((p) => (p.projectId || p.id) === projectId) || null
}

/**
 * @param {object} project
 */
export function buildConversationFromProject(project) {
  const projectId = project.projectId || project.id
  const topicId = project.topicId || projectId
  const agentCode = normalizeAgentCode(project.agentSkill)
  return {
    id: projectId,
    user_id: 'local-user',
    receive_type: MessageReceiveType.Ai,
    receive_id: agentCode,
    receive_organization_code: 'default',
    is_not_disturb: 0,
    is_top: 0,
    is_mark: 0,
    extra: {
      agentCode,
      title: project.name || '未命名对话',
      projectName: project.projectFolder || '',
      workspace: project.workspace || 'default',
    },
    status: 1,
    topic_default_open: false,
    current_topic_id: topicId,
    last_receive_message_time: Math.floor(Date.now() / 1000),
  }
}

/**
 * @param {{
 *   projectId: string,
 *   store?: import('vuex').Store,
 *   sidebarItems?: object[],
 *   projects?: object[],
 *   hiredAgents?: { code?: string }[],
 * }} params
 */
export async function resolveProjectAgentCode({
  projectId,
  store,
  sidebarItems,
  projects,
  hiredAgents,
}) {
  if (!projectId) {
    return pickAgentCode('', hiredAgents)
  }

  const fromSidebar = readAgentCodeFromSidebar(sidebarItems, projectId)
  if (fromSidebar) {
    return pickAgentCode(fromSidebar, hiredAgents)
  }

  let projectList = projects
  if (!projectList) {
    try {
      projectList = await fetchProjects()
    } catch (e) {
      projectList = []
    }
  }
  const fromApi = findProjectAgentSkill(projectList, projectId)
  if (fromApi) {
    return pickAgentCode(fromApi, hiredAgents)
  }

  if (store) {
    return pickAgentCode(readAgentCodeFromStore(store, projectId), hiredAgents)
  }
  return pickAgentCode('', hiredAgents)
}

/**
 * 将项目元数据（agentSkill / projectFolder / title）写入 Vuex
 * @returns {Promise<string>} 解析后的 agent code
 */
export async function syncProjectAgentToStore({
  store,
  projectId,
  sidebarItems,
  projects,
  agentCode,
  hiredAgents,
}) {
  if (!store || !projectId) return pickAgentCode(agentCode, hiredAgents)

  let projectList = projects
  if (!projectList) {
    try {
      projectList = await fetchProjects()
    } catch (e) {
      projectList = []
    }
  }

  const project = findProjectRecord(projectList, projectId)
  const sidebar = (sidebarItems || []).find((c) => c.id === projectId)

  const preferred = agentCode
    ? normalizeAgentCode(agentCode)
    : (sidebar && (sidebar.agentCode || sidebar.agentSkill))
      ? normalizeAgentCode(sidebar.agentCode || sidebar.agentSkill)
      : project
        ? normalizeAgentCode(project.agentSkill)
        : readAgentCodeFromStore(store, projectId)

  const resolvedAgent = pickAgentCode(preferred, hiredAgents)

  const conv = store.state.conversation.conversations[projectId]
  if (!conv) {
    if (project) {
      store.dispatch('conversation/addNewConversation', buildConversationFromProject(project))
    } else if (sidebar) {
      store.dispatch('conversation/addNewConversation', {
        id: projectId,
        user_id: 'local-user',
        receive_type: MessageReceiveType.Ai,
        receive_id: resolvedAgent,
        receive_organization_code: 'default',
        extra: {
          agentCode: resolvedAgent,
          title: sidebar.title || '未命名对话',
          projectName: sidebar.projectFolder || '',
          workspace: 'default',
        },
        status: 1,
        current_topic_id: sidebar.current_topic_id || sidebar.topicId || '',
      })
    }
  } else {
    store.dispatch('conversation/updateConversationProjectMeta', {
      conversationId: projectId,
      agentCode: resolvedAgent,
      projectName: (project && project.projectFolder)
        || (sidebar && sidebar.projectFolder)
        || (conv.extra && conv.extra.projectName)
        || '',
      title: (project && project.name)
        || (sidebar && sidebar.title)
        || (conv.extra && conv.extra.title)
        || '',
      workspace: (project && project.workspace)
        || (conv.extra && conv.extra.workspace)
        || 'default',
    })
  }

  return resolvedAgent
}
