/**
 * 场景选择逻辑 — 1:1 对齐原版 useSceneSelection.ts
 */

/**
 * @param {import('@/constants/agentScenes').SceneItem[]|undefined} scenes
 * @param {import('@/constants/agentScenes').SceneItem|null} currentScene
 * @returns {boolean}
 */
export function shouldShowSceneSwitcher(scenes, currentScene) {
  if (!scenes || scenes.length === 0) return false
  if (scenes.length === 1) return false
  if (currentScene) return false
  return true
}

/**
 * 仅一个场景时自动选中；当前场景不在列表中时清空
 * @param {import('@/constants/agentScenes').SceneItem[]} scenes
 * @param {import('@/constants/agentScenes').SceneItem|null} currentScene
 * @returns {import('@/constants/agentScenes').SceneItem|null}
 */
export function reconcileSceneSelection(scenes, currentScene) {
  if (!scenes || scenes.length === 0) return null
  if (scenes.length === 1) return scenes[0]
  if (!currentScene) return null
  const valid = scenes.some(s => s.id === currentScene.id)
  return valid ? currentScene : null
}

/**
 * 已选场景徽章 — 对齐原版 shouldShowCurrentSceneBadge
 * @param {import('@/constants/agentScenes').SceneItem[]|undefined} scenes
 * @param {import('@/constants/agentScenes').SceneItem|null} currentScene
 * @returns {boolean}
 */
export function shouldShowSceneBadge(scenes, currentScene) {
  if (!currentScene) return false
  if (!scenes || scenes.length <= 1) return false
  return true
}
