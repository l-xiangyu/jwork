/**
 * 话题页场景控制 — 对齐原版 useSceneSelection.ts
 */

import { shouldShowSceneBadge, reconcileSceneSelection } from '@/utils/sceneSelection'

/**
 * @param {import('@/constants/agentScenes').SceneItem[]|undefined} scenes
 * @param {import('@/constants/agentScenes').SceneItem|null} currentScene
 */
export function resolveTopicSceneControls(scenes, currentScene) {
  const hasScenes = Boolean(scenes && scenes.length)
  const hasOnlyScene = scenes && scenes.length === 1
  const reconciled = reconcileSceneSelection(scenes || [], currentScene)
  return {
    currentScene: reconciled,
    shouldShowSceneControls: Boolean(hasScenes && !hasOnlyScene),
    shouldShowCurrentSceneBadge: shouldShowSceneBadge(scenes, reconciled),
  }
}

/**
 * 已有消息时默认禁用模式切换 — 对齐原版 allowChangeMode={(messagesLength ?? 0) > 0 ? false : true}
 * @param {number} messagesLength
 */
export function canChangeTopicMode(messagesLength) {
  return !messagesLength || messagesLength <= 0
}
