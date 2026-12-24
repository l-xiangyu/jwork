import {
  agentDisplayFallbackName,
  normalizeAgentCode,
  pickAgentCode,
} from '@/constants/agentCodes'

const PALETTE = ['#7c5cfc', '#10b981', '#8b5cf6', '#f59e0b', '#6366f1', '#ec4899', '#14b8a6', '#f97316']

/** 由 code 生成稳定展示色 */
export function employeeColor(code) {
  if (!code) return PALETTE[0]
  let hash = 0
  for (let i = 0; i < code.length; i++) {
    hash = ((hash << 5) - hash) + code.charCodeAt(i)
    hash |= 0
  }
  return PALETTE[Math.abs(hash) % PALETTE.length]
}

/** 由名称生成头像字 */
export function employeeAvatar(name, code) {
  const text = (name || code || '?').trim()
  return text.charAt(0) || '?'
}

/**
 * 将 API 员工条目转为前端展示结构（名称/描述来自 DB，头像色算法生成）。
 *
 * @param {Object} emp
 * @returns {{ code: string, name: string, avatar: string, color: string, desc: string, role: string, status?: string }}
 */
export function toAgentDisplayOption(emp) {
  const code = normalizeAgentCode(emp.code || emp.agentCode || '')
  const name = emp.name || emp.agentName || agentDisplayFallbackName(code)
  return {
    code,
    name,
    avatar: employeeAvatar(name, code),
    color: employeeColor(code),
    desc: emp.desc || emp.description || emp.itemDesc || '',
    role: emp.role || emp.roleTitle || name,
    status: emp.status || emp.publishStatus,
  }
}

/**
 * 按 code 在员工列表中查找展示项；不在列表则回落到列表第一项（配置驱动）。
 */
export function findAgentDisplayOption(code, agents = []) {
  const preferred = normalizeAgentCode(code)
  const list = agents || []
  const exact = list.find((a) => normalizeAgentCode(a.code) === preferred)
  if (exact) return exact
  const picked = pickAgentCode(preferred, list)
  const fromList = list.find((a) => normalizeAgentCode(a.code) === picked)
  if (fromList) return fromList
  return toAgentDisplayOption({
    code: preferred || picked,
    name: agentDisplayFallbackName(preferred || picked),
  })
}
