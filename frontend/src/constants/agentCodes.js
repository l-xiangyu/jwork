/**
 * 员工 code 解析：不写死任何产品员工 code / 展示名；
 * 缺省时由调用方传入的「可用员工列表」决定（一般为雇佣列表/库内启用列表）。
 */

/**
 * 仅做 trim；空串保持为空（不注入假默认 code）。
 * @param {string} [code]
 * @returns {string}
 */
export function normalizeAgentCode(code) {
  return String(code || '').trim()
}

/**
 * 在可用列表中挑选实际使用的 code：
 * - preferred 在列表中 → 用 preferred
 * - 否则 → 列表第一项
 * - 列表为空 → 退回 preferred（交给后端 detect / 查库）
 *
 * @param {string} [preferred]
 * @param {{ code?: string }[]} [agents]
 * @returns {string}
 */
export function pickAgentCode(preferred, agents) {
  const list = Array.isArray(agents) ? agents : []
  const codes = list.map((a) => normalizeAgentCode(a && a.code)).filter(Boolean)
  const pref = normalizeAgentCode(preferred)
  if (pref && codes.indexOf(pref) >= 0) return pref
  if (codes.length) return codes[0]
  return pref
}

/**
 * 列表未命中时的展示名：绝不把内部 code 直接甩给用户。
 * @param {string} [code]
 * @returns {string}
 */
export function agentDisplayFallbackName(code) {
  const c = normalizeAgentCode(code)
  return c ? '助手' : '选择员工'
}

/** @deprecated 兼容旧 import；恒为空，请用 pickAgentCode + 列表 */
export const DEFAULT_AGENT_CODE = ''
