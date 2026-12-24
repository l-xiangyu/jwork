import { SCENE_SKILL_CONFIGS, DEFAULT_SCENE_CONFIG } from '@/constants/sceneConfigs'

const cache = new Map()
const pending = new Map()

const LOAD_DELAY_MS = 300

/**
 * 获取场景技能配置 — 对齐原版 SceneConfigStore.fetchSkillConfigs
 * @param {string} sceneId
 * @param {{ forceRefresh?: boolean }} [options]
 * @returns {Promise<{ placeholder?: string, panels: import('@/constants/skillPanelTypes').SkillPanelConfig[] }>}
 */
export async function fetchSceneSkillConfig(sceneId, options = {}) {
  if (!sceneId) {
    return { panels: [] }
  }

  const { forceRefresh = false } = options

  const existing = pending.get(sceneId)
  if (existing && !forceRefresh) {
    return existing
  }

  if (cache.has(sceneId) && !forceRefresh) {
    return cache.get(sceneId)
  }

  const request = new Promise(resolve => {
    setTimeout(() => {
      const config = SCENE_SKILL_CONFIGS[sceneId] || DEFAULT_SCENE_CONFIG
      const cloned = JSON.parse(JSON.stringify(config))
      cache.set(sceneId, cloned)
      resolve(cloned)
    }, LOAD_DELAY_MS)
  })

  pending.set(sceneId, request)
  try {
    return await request
  } finally {
    pending.delete(sceneId)
  }
}

export function clearSceneConfigCache() {
  cache.clear()
  pending.clear()
}

export function isSceneConfigLoading(sceneId) {
  return pending.has(sceneId)
}
