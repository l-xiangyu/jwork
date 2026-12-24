/**
 * ask_user 选项式回答 → 提交给 /api/answer 的文本；
 * 并兼容模型把 JSON 数组塞进 question / options 字符串的情况。
 */

/**
 * @param {{ selected?: string[], customText?: string }} parts
 * @returns {string}
 */
export function formatAskUserAnswer(parts) {
  const selected = Array.isArray(parts && parts.selected)
    ? parts.selected.map((s) => String(s || '').trim()).filter(Boolean)
    : []
  const custom = parts && parts.customText != null ? String(parts.customText).trim() : ''
  const chunks = []
  if (selected.length) chunks.push(selected.join('、'))
  if (custom) chunks.push(custom)
  return chunks.join('\n').trim()
}

/**
 * 尝试把 JSON 数组字符串解析成 string[]
 * @param {string} raw
 * @returns {string[]}
 */
function parseJsonStringArray(raw) {
  if (raw == null) return []
  const s = String(raw).trim()
  if (!s.startsWith('[') || !s.endsWith(']')) return []
  try {
    const parsed = JSON.parse(s)
    if (!Array.isArray(parsed)) return []
    return parsed.map((x) => String(x == null ? '' : x).trim()).filter(Boolean)
  } catch (e) {
    return []
  }
}

/**
 * 规范化 SSE options 字段（支持数组 / 单值 / JSON 数组字符串）。
 * @param {*} raw
 * @returns {string[]}
 */
export function normalizeAskUserOptions(raw) {
  if (Array.isArray(raw)) {
    if (raw.length === 1) {
      const parsed = parseJsonStringArray(raw[0])
      if (parsed.length) return parsed
    }
    return raw.map((s) => String(s == null ? '' : s).trim()).filter(Boolean)
  }
  if (raw == null || raw === '') return []
  const asStr = String(raw).trim()
  const parsed = parseJsonStringArray(asStr)
  if (parsed.length) return parsed
  return asStr ? [asStr] : []
}

/**
 * @param {*} raw
 * @returns {boolean}
 */
export function normalizeAskUserMulti(raw) {
  if (raw === true || raw === 1) return true
  if (typeof raw === 'string') {
    const s = raw.trim().toLowerCase()
    return s === 'true' || s === '1' || s === 'yes'
  }
  return false
}

/**
 * 模型把选项 JSON 写进 question 时：剥离数组 → options，并清洗 question。
 * @param {string} question
 * @returns {{ question: string, options: string[] }}
 */
export function recoverAskUserOptionsFromQuestion(question) {
  const q0 = question == null ? '' : String(question).trim()
  if (!q0) return { question: '', options: [] }
  const start = q0.lastIndexOf('[')
  const end = q0.lastIndexOf(']')
  if (start < 0 || end <= start) return { question: q0, options: [] }
  const candidate = q0.slice(start, end + 1).trim()
  const opts = parseJsonStringArray(candidate)
  if (!opts.length) return { question: q0, options: [] }
  let cleaned = (q0.slice(0, start) + q0.slice(end + 1)).trim()
  while (/[:：\n]$/.test(cleaned)) {
    cleaned = cleaned.slice(0, -1).trim()
  }
  if (!cleaned) cleaned = '请选择'
  return { question: cleaned, options: opts }
}

/**
 * 统一整理 ask_user 展示数据（先规范化 options，必要时从 question 恢复）。
 * @param {{ question?: string, options?: *, multi?: * }} raw
 * @returns {{ question: string, options: string[], multi: boolean }}
 */
export function coerceAskUserPrompt(raw) {
  let question = (raw && raw.question) || '请回答'
  let options = normalizeAskUserOptions(raw && raw.options)
  if (!options.length) {
    const recovered = recoverAskUserOptionsFromQuestion(question)
    question = recovered.question
    options = recovered.options
  }
  return {
    question,
    options,
    multi: normalizeAskUserMulti(raw && raw.multi),
  }
}
