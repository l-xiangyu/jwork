/**
 * 用户消息时间戳格式化 — 对齐原版 RichText formatTimestamp / withNode MM/DD HH:mm
 * @param {number|string|Date|undefined} timestamp send_time（秒）或 createdAt（毫秒）
 * @returns {string}
 */
export function formatUserMessageTimestamp(timestamp) {
  if (!timestamp) return ''
  let date
  if (timestamp instanceof Date) {
    date = timestamp
  } else if (typeof timestamp === 'number') {
    date = timestamp > 1e12 ? new Date(timestamp) : new Date(timestamp * 1000)
  } else {
    const parsed = Number(timestamp)
    if (!Number.isFinite(parsed)) return ''
    date = parsed > 1e12 ? new Date(parsed) : new Date(parsed * 1000)
  }
  if (Number.isNaN(date.getTime())) return ''
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  const hours = String(date.getHours()).padStart(2, '0')
  const minutes = String(date.getMinutes()).padStart(2, '0')
  return `${month}/${day} ${hours}:${minutes}`
}
