/**
 * 话题消息历史分页 — 对齐原版 handlePullMoreMessage + ADD_HISTORY_MESSAGES
 */

export function getMessageStableId(msg) {
  if (!msg) return ''
  return String(msg.app_message_id || msg.id || msg.seq_id || '')
}

/**
 * desc 分页返回 newest→oldest，展示需 oldest→newest
 * @param {object[]} mapped
 */
export function chronologicalFromDescPage(mapped) {
  const list = Array.isArray(mapped) ? mapped : []
  return list.slice().reverse()
}

/**
 * 将更早一页 prepend 到现有列表，按 app_message_id 去重
 * @param {object[]} existing
 * @param {object[]} older chronological oldest→newest
 */
export function prependTopicHistoryMessages(existing, older) {
  const current = Array.isArray(existing) ? existing : []
  const incoming = Array.isArray(older) ? older : []
  if (!incoming.length) return current.slice()

  const existingIds = new Set(
    current.map(getMessageStableId).filter(Boolean),
  )
  const toPrepend = incoming.filter((msg) => {
    const id = getMessageStableId(msg)
    return !id || !existingIds.has(id)
  })
  if (!toPrepend.length) return current.slice()
  return [...toPrepend, ...current]
}

/**
 * 加载更多后保持视口锚点
 * @param {HTMLElement|null} scrollEl
 * @param {{ scrollHeight: number, scrollTop: number }} before
 */
export function restoreScrollAfterPrepend(scrollEl, before) {
  if (!scrollEl || !before) return
  const delta = scrollEl.scrollHeight - before.scrollHeight
  scrollEl.scrollTop = before.scrollTop + delta
}
