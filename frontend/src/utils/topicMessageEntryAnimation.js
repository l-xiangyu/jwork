/**
 * 消息入场动画 — 对齐原版 MessageList/components/Nodes/index.tsx
 * + tailwind.config.js super-magic-message-enter-*
 */

import { isToolRoleMessage } from '@/utils/topicToolMessage'

export const ENTRY_VARIANT = Object.freeze({
  DEFAULT: 'default',
  SUBTLE: 'subtle',
  EMPHASIS: 'emphasis',
})

const SUBTLE_TYPES = new Set(['tool_call', 'thinking', 'agent_thinking'])
const EMPHASIS_TYPES = new Set(['task_update', 'reminder'])

const VARIANT_CLASS = Object.freeze({
  default: 'topic-message-enter-default',
  subtle: 'topic-message-enter-subtle',
  emphasis: 'topic-message-enter-emphasis',
})

/** 单条消息错开延迟上限 96ms，步进 24ms */
export function getEntryDelay(order) {
  return Math.min((order || 0) * 24, 96)
}

/**
 * 根据消息类型决定动画变体
 * @param {object} message
 * @returns {'default'|'subtle'|'emphasis'}
 */
export function getMessageEntryVariant(message) {
  if (!message) return ENTRY_VARIANT.DEFAULT
  if (isToolRoleMessage(message)) return ENTRY_VARIANT.SUBTLE
  const type = message.type
  if (type && SUBTLE_TYPES.has(type)) return ENTRY_VARIANT.SUBTLE
  if (type && EMPHASIS_TYPES.has(type)) return ENTRY_VARIANT.EMPHASIS
  return ENTRY_VARIANT.DEFAULT
}

/**
 * 计算本帧新增消息的 key 集合与顺序
 * @param {string[]} messageKeys
 * @param {Set<string>} renderedKeys 上一帧已渲染的 key
 * @param {boolean} canAnimate
 */
export function buildEntryAnimationMeta(messageKeys, renderedKeys, canAnimate) {
  const insertedKeySet = new Set()
  const insertedOrderMap = new Map()
  if (!canAnimate || !Array.isArray(messageKeys)) {
    return { insertedKeySet, insertedOrderMap, insertedKeys: [] }
  }
  let order = 0
  messageKeys.forEach((key) => {
    if (!renderedKeys.has(key)) {
      insertedKeySet.add(key)
      insertedOrderMap.set(key, order)
      order += 1
    }
  })
  return { insertedKeySet, insertedOrderMap, insertedKeys: Array.from(insertedKeySet) }
}

/** @param {'default'|'subtle'|'emphasis'} variant */
export function getEntryAnimationClass(variant) {
  return VARIANT_CLASS[variant] || VARIANT_CLASS.default
}

/**
 * @param {object} params
 * @param {boolean} params.animate
 * @param {'default'|'subtle'|'emphasis'} params.variant
 * @param {number} params.order
 */
export function resolveEntryWrapperState({ animate, variant, order }) {
  if (!animate) {
    return { className: '', style: {} }
  }
  return {
    className: getEntryAnimationClass(variant),
    style: {
      animationDelay: `${getEntryDelay(order)}ms`,
    },
  }
}
