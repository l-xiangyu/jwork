/**
 * 大整数比较工具
 * 1:1 对齐原版 utils/string.ts 的 bigNumCompare
 *
 * 用于比较消息 seq_id（可能超过 JS Number 安全范围的长数字字符串）
 */

/**
 * 从字符串中取中间一段数字
 * 每段最多 15 位（JS Number 安全范围）
 * @param {string} str - 大数字字符串
 * @param {number} start - 起始位置
 * @param {number} len - 长度
 * @returns {number}
 */
function getMidNum(str, start, len) {
  if (start + len > 0) {
    // 原版使用 substr(start, length)，与现代 API 的 slice(start, start+len) 等价
    return Number(str.slice(start < 0 ? 0 : start, start < 0 ? start + len : start + len))
  }
  return 0
}

/**
 * 比较两个大整数的大小
 * 返回 -1, 0, 1  (a < b 返回 -1)
 * @param {string} a
 * @param {string} b
 * @returns {number} -1 | 0 | 1
 */
export function bigNumCompare(a, b) {
  if (!a && !b) return 0
  if (!a) return -1
  if (!b) return 1

  let back = 0
  const max = Math.ceil(Math.max(a.length, b.length) / 15)
  for (let i = max; i > 0; i -= 1) {
    const num1 = getMidNum(a, a.length - i * 15, 15)
    const num2 = getMidNum(b, b.length - i * 15, 15)
    const cur = num1 - num2
    if (cur < 0) {
      back = -1
      break
    } else if (cur > 0) {
      back = 1
      break
    }
  }
  return back
}
