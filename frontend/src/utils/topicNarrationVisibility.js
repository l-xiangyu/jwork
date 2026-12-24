/**
 * 人话进度可见性：短进度要展示；整页 HTML / 超长复述在跟工具时隐藏。
 */

/** 超过该字数视为「复述/倒正文」，不是一两句进度 */
export const BULKY_NARRATION_CHARS = 800

/**
 * @param {string} text
 * @returns {boolean}
 */
export function isBulkyProgressText(text) {
  const s = text != null ? String(text).trim() : ''
  if (!s) return false
  if (s.length >= BULKY_NARRATION_CHARS) return true
  if (/<!DOCTYPE\s+html/i.test(s) || /<html[\s>]/i.test(s)) return true
  return false
}
