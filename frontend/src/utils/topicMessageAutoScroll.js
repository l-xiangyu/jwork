/**
 * 话题消息列表自动滚动 — 对齐原版 useAutoScroll.ts
 * docs/magic-master/.../MessageList/hooks/useAutoScroll.ts
 */

export const BACK_TO_LATEST_OFFSET = 100
export const MIN_BOTTOM_DISTANCE = 50
export const GUARD_DURATION_SMOOTH = 1000
export const GUARD_DURATION_AUTO = 300

/**
 * @param {number} scrollTop
 * @param {number} clientHeight
 * @param {number} scrollHeight
 */
export function computeShowBackToLatest(scrollTop, clientHeight, scrollHeight) {
  return scrollTop + clientHeight + BACK_TO_LATEST_OFFSET < scrollHeight
}

/**
 * @param {HTMLElement | null} el
 */
export function shouldShowBackToLatest(el) {
  if (!el) return false
  return computeShowBackToLatest(el.scrollTop, el.clientHeight, el.scrollHeight)
}

/**
 * @param {number} scrollTop
 * @param {number} clientHeight
 * @param {number} scrollHeight
 */
export function computeDistanceToBottom(scrollTop, clientHeight, scrollHeight) {
  return scrollHeight - scrollTop - clientHeight
}

/**
 * @param {HTMLElement | null} el
 */
export function isNearBottom(el, threshold = MIN_BOTTOM_DISTANCE) {
  if (!el) return true
  return computeDistanceToBottom(el.scrollTop, el.clientHeight, el.scrollHeight) < threshold
}

/**
 * @param {HTMLElement | null} el
 * @param {'auto' | 'smooth'} [behavior='auto']
 */
export function scrollContainerToBottom(el, behavior = 'auto') {
  if (!el) return
  if (behavior === 'smooth' && typeof el.scrollTo === 'function') {
    el.scrollTo({ top: el.scrollHeight, behavior: 'smooth' })
    return
  }
  el.scrollTop = el.scrollHeight
}
