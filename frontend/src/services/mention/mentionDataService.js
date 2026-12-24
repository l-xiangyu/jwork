import { fetchAdminSkills, fetchUserSkillNames } from '@/api/skill'
import { fetchWorkspaceFileTree } from '@/services/file/WorkspaceFileApi'
import { apiFetch, readFetchJson, unwrapAjaxList } from '@/utils/ajaxResult'
import {
  MENTION_CATALOG,
  filterMentionItems,
  flattenFileTreeToMentionItems,
  getDefaultMentionCategories,
} from '@/utils/mentionEditor'
import { AGENT_SCENES } from '@/constants/agentScenes'

const cache = {
  projectFiles: new Map(),
  mcpServers: null,
  skills: null,
}

async function fetchProjectFileItems(projectId) {
  if (!projectId) return []
  if (cache.projectFiles.has(projectId)) {
    return cache.projectFiles.get(projectId)
  }
  const roots = await fetchWorkspaceFileTree(projectId)
  const items = flattenFileTreeToMentionItems(roots)
  cache.projectFiles.set(projectId, items)
  return items
}

async function fetchMcpItems() {
  if (cache.mcpServers) return cache.mcpServers
  try {
    const resp = await apiFetch('/api/mcp/servers')
    const servers = unwrapAjaxList(await readFetchJson(resp, '获取 MCP 失败'))
      .filter((srv) => srv && srv.enabled !== false && srv.enabled !== 0)
    cache.mcpServers = servers.map((srv) => ({
      id: `mcp:${srv.id || srv.name}`,
      type: 'mcp',
      name: srv.name || srv.id || 'MCP',
      icon: '🔌',
      data: {
        id: srv.id,
        name: srv.name || srv.id,
        description: srv.description || '',
      },
    }))
  } catch (e) {
    cache.mcpServers = []
  }
  return cache.mcpServers
}

/**
 * 是否应出现在聊天 @ 技能列表（与「我的技能」对齐）
 */
export function isSkillMentionable(skill, addedNames) {
  if (!skill || !skill.name) return false
  if (skill.status === 'inactive') return false
  const isSystem = skill.source === 'system'
  if (isSystem) {
    return addedNames instanceof Set ? addedNames.has(skill.name) : false
  }
  return true
}

async function fetchSkillItems() {
  if (cache.skills) return cache.skills
  try {
    const [skills, addedList] = await Promise.all([
      fetchAdminSkills(),
      fetchUserSkillNames().catch(() => []),
    ])
    const addedNames = new Set(Array.isArray(addedList) ? addedList : [])
    cache.skills = (Array.isArray(skills) ? skills : [])
      .filter((skill) => isSkillMentionable(skill, addedNames))
      .map((skill) => ({
        id: `skill:${skill.name}`,
        type: 'skill',
        name: skill.nameCn || skill.name || '技能',
        icon: '✨',
        badge: skill.source === 'system' ? '系统技能' : '技能',
        data: {
          name: skill.name,
          nameCn: skill.nameCn || '',
          description: skill.description || '',
          source: skill.source || '',
        },
      }))
  } catch (e) {
    cache.skills = buildLocalFallbackSkills()
  }
  return cache.skills
}

function buildLocalFallbackSkills() {
  const seen = new Set()
  const items = []
  for (const scenes of Object.values(AGENT_SCENES)) {
    for (const scene of scenes || []) {
      if (seen.has(scene.id)) continue
      seen.add(scene.id)
      items.push({
        id: `skill:${scene.id}`,
        type: 'skill',
        name: scene.name,
        icon: scene.icon || '✨',
        data: {
          name: scene.id,
          nameCn: scene.name,
          description: scene.desc || '',
          source: 'system',
        },
        badge: '系统技能',
      })
    }
  }
  return items
}

/**
 * @param {{
 *   workspaceId?: string,
 *   projectFolder?: string,
 *   projectId?: string,
 *   query?: string,
 *   catalog?: string,
 * }} options
 */
export async function loadMentionPanelItems(options) {
  const catalog = options.catalog || MENTION_CATALOG.DEFAULT
  const query = options.query || ''

  if (catalog === MENTION_CATALOG.DEFAULT) {
    const categories = getDefaultMentionCategories({
      includeProjectFiles: !!options.projectId,
    })
    return filterMentionItems(categories, query)
  }

  if (catalog === MENTION_CATALOG.PROJECT_FILES) {
    if (!options.projectId) return []
    const files = await fetchProjectFileItems(options.projectId)
    return filterMentionItems(files, query)
  }

  if (catalog === MENTION_CATALOG.MCP) {
    const items = await fetchMcpItems()
    return filterMentionItems(items, query)
  }

  if (catalog === MENTION_CATALOG.SKILLS) {
    const items = await fetchSkillItems()
    return filterMentionItems(items, query)
  }

  return []
}

export function invalidateMentionProjectFiles(projectId) {
  if (projectId) cache.projectFiles.delete(projectId)
  else cache.projectFiles.clear()
}

export function invalidateMentionCaches() {
  cache.projectFiles.clear()
  cache.mcpServers = null
  cache.skills = null
}

export function invalidateMentionSkillCache() {
  cache.skills = null
}

export default {
  loadMentionPanelItems,
  invalidateMentionProjectFiles,
  invalidateMentionCaches,
  invalidateMentionSkillCache,
  isSkillMentionable,
}
