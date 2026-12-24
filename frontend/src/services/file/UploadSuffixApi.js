/**
 * 上传允许后缀：从后端接口获取（后端读 Config.java），前端不硬编码。
 */

import { apiFetch } from '@/utils/ajaxResult'

/**
 * 拉取允许后缀列表。
 * @returns {Promise<string[]>} 小写后缀数组
 */
export async function fetchUploadAllowedSuffixes() {
  const resp = await apiFetch('/api/ws/upload-allowed-suffixes')
  const json = await resp.json().catch(() => ({}))
  if (!resp.ok) {
    throw new Error((json && json.msg) || '获取允许上传类型失败')
  }
  const data = json && json.data
  const list = (data && data.suffixes) || []
  return Array.isArray(list)
    ? list.map((s) => String(s || '').trim().toLowerCase()).filter(Boolean)
    : []
}

/**
 * 从文件名提取后缀（小写，不含点）。
 * @param {string} fileName
 * @returns {string}
 */
export function extractFileSuffix(fileName) {
  const name = String(fileName || '')
  const idx = name.lastIndexOf('.')
  if (idx <= 0 || idx === name.length - 1) return ''
  return name.slice(idx + 1).trim().toLowerCase()
}

/**
 * 解析待校验的展示文件名（文件夹上传取相对路径末段）。
 * @param {File|{name?: string, webkitRelativePath?: string}} file
 * @returns {string}
 */
export function resolveUploadDisplayName(file) {
  if (!file) return ''
  const rel = file.webkitRelativePath
  if (rel) {
    const parts = String(rel).split('/').filter(Boolean)
    if (parts.length) return parts[parts.length - 1]
  }
  return file.name || ''
}

/**
 * 校验一批文件是否都在允许列表内。
 * @param {Array<File|{name?: string}>} files
 * @param {string[]} [allowedSuffixes] 不传则现场拉接口
 * @returns {Promise<{ ok: boolean, allowed: string[], rejected: Array<{ name: string, suffix: string }> }>}
 */
export async function validateUploadFiles(files, allowedSuffixes) {
  const allowed = Array.isArray(allowedSuffixes)
    ? allowedSuffixes.map((s) => String(s).toLowerCase())
    : await fetchUploadAllowedSuffixes()
  const allowedSet = new Set(allowed)
  const rejected = []
  for (const f of files || []) {
    const name = resolveUploadDisplayName(f)
    const suffix = extractFileSuffix(name)
    if (!suffix || !allowedSet.has(suffix)) {
      rejected.push({ name, suffix: suffix || '(无后缀)' })
    }
  }
  return {
    ok: rejected.length === 0,
    allowed,
    rejected,
  }
}

/**
 * 生成 input accept 属性。
 * @param {string[]} suffixes
 * @returns {string}
 */
export function buildAcceptFromSuffixes(suffixes) {
  return (suffixes || [])
    .map((s) => String(s || '').trim().toLowerCase())
    .filter(Boolean)
    .map((s) => (s.startsWith('.') ? s : '.' + s))
    .join(',')
}

/**
 * 把校验失败转成可读错误信息。
 * @param {{ rejected: Array<{ name: string, suffix: string }> }} check
 * @returns {string}
 */
export function formatUploadRejectMessage(check) {
  const rejected = (check && check.rejected) || []
  if (!rejected.length) return '不支持的文件类型'
  const first = rejected[0]
  if (first.suffix === '(无后缀)') return '不支持上传无后缀文件'
  if (rejected.length === 1) return `不支持的文件类型：${first.suffix}`
  return `有 ${rejected.length} 个文件类型不允许上传（如：${first.suffix}）`
}
