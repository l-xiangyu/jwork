import request from './request'
import { getAjaxError, readFetchJson, apiFetch, unwrapAjaxList, unwrapAjaxObject } from '@/utils/ajaxResult'

/**
 * 技能市场列表（GET /api/skillmarket）。
 */
export function fetchSkillMarket() {
  return request.get('/skillmarket').then((res) => unwrapAjaxList(res))
}

/**
 * 管理端技能列表（GET /api/admin/skills）。
 *
 * @param {string} [status] active / inactive
 */
export function fetchAdminSkills(status) {
  const params = status ? { status } : {}
  return request.get('/admin/skills', { params }).then((res) => {
    const list = unwrapAjaxObject(res, 'skills')
    return Array.isArray(list) ? list : []
  })
}

/**
 * 当前用户已添加的技能名列表。
 */
export async function fetchUserSkillNames() {
  const payload = (await request.get('/user/skills')) || {}
  const skills = Array.isArray(payload.skills) ? payload.skills : []
  return skills.map((s) => s.skillName).filter(Boolean)
}

/**
 * 添加或移除用户技能关联。
 */
export function updateUserSkill(skillName, action) {
  return request.post('/user/skills', { skillName, action })
}

/**
 * 读取 SKILL.md 全文。
 */
export async function fetchSkillContent(name) {
  const payload = (await request.get('/skills/get', { params: { name } })) || {}
  return payload.content || ''
}

/**
 * 保存技能内容。
 */
export function saveSkill(name, content) {
  return request.post('/skills/save', { name, content })
}

/**
 * 用户端导入技能（二进制 + X-Filename）。
 *
 * @param {File} file
 * @returns {Promise<string>} 导入后的技能名
 */
export async function importSkillFile(file) {
  const buf = await file.arrayBuffer()
  const resp = await apiFetch('/api/skills/import', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/octet-stream',
      'X-Filename': encodeURIComponent(file.name),
    },
    body: buf,
  })
  const payload = (await readFetchJson(resp, '导入失败')) || {}
  return payload.name || ''
}

/**
 * 管理端导入技能（multipart）。
 */
export async function importAdminSkillFile(file) {
  const form = new FormData()
  form.append('file', file)
  const resp = await apiFetch('/api/admin/skills/import', { method: 'POST', body: form })
  const payload = (await readFetchJson(resp, '导入失败')) || {}
  return payload.name || ''
}

/**
 * 下载当前用户创建的技能 zip。
 */
export async function exportMySkills() {
  const resp = await apiFetch('/api/skills/export-my')
  if (!resp.ok) {
    let msg = '导出失败'
    try {
      const data = await resp.json()
      msg = getAjaxError(data, msg)
    } catch (e) { /* 非 JSON 响应 */ }
    throw new Error(msg)
  }
  const blob = await resp.blob()
  if (!blob.size) {
    throw new Error('导出文件为空')
  }
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = 'my-skills.zip'
  document.body.appendChild(a)
  a.click()
  document.body.removeChild(a)
  URL.revokeObjectURL(url)
}

/**
 * 启停当前用户自己创建的技能。
 */
export function toggleUserSkillStatus(name, action) {
  return request.post('/skills/toggle', { name, action })
}

/**
 * 重载技能目录到 DB。
 */
export async function reloadSkills() {
  const resp = await apiFetch('/api/skills/reload', { method: 'POST' })
  await readFetchJson(resp, '重载失败')
}

/**
 * 删除技能。
 */
export async function deleteSkill(name) {
  const resp = await apiFetch('/api/admin/skills/delete', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ name }),
  })
  await readFetchJson(resp, '删除失败')
}

/**
 * 启停技能。
 */
export async function toggleSkillStatus(name, action) {
  const resp = await apiFetch('/api/admin/skills/toggle', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ name, action }),
  })
  await readFetchJson(resp, '操作失败')
}
