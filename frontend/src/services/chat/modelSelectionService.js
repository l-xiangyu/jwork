/**
 * 语言模型选择 — 列表拉取 + localStorage 持久化
 */

import { apiFetch, readFetchJson } from '@/utils/ajaxResult'

const STORAGE_KEY = 'magic_selected_language_model'

function normalizeModelItem(item) {
  if (!item) return null
  if (typeof item === 'string') {
    return { name: item, provider: '', status: 'active' }
  }
  const name = item.name || item.modelName || item.model_id || ''
  if (!name) return null
  return {
    name,
    provider: item.provider || item.providerName || '',
    status: item.status || 'active',
  }
}

export function isModelSelectable(model) {
  if (!model || !model.name) return false
  const status = String(model.status || 'active').toLowerCase()
  return status !== 'disabled' && status !== 'offline' && status !== 'inactive'
}

/** @returns {Promise<Array<{ name: string, provider: string, status: string }>>} */
export async function fetchAvailableModels() {
  const resp = await apiFetch('/api/admin/models')
  const payload = await readFetchJson(resp, '获取模型列表失败')
  const raw = Array.isArray(payload)
    ? payload
    : (payload && payload.models) || []
  return raw.map(normalizeModelItem).filter((m) => m && isModelSelectable(m))
}

export function getSelectedModelName() {
  try {
    return localStorage.getItem(STORAGE_KEY) || ''
  } catch {
    return ''
  }
}

export function setSelectedModelName(name) {
  if (!name) return
  try {
    localStorage.setItem(STORAGE_KEY, name)
  } catch {
    // ignore quota
  }
}

/**
 * 校验已保存模型是否仍在列表中；否则取第一个可用项
 * @param {Array<{ name: string }>} models
 */
export function resolveSelectedModelName(models) {
  const list = Array.isArray(models) ? models : []
  const saved = getSelectedModelName()
  if (saved && list.some((m) => m.name === saved)) {
    return saved
  }
  const first = list.find(isModelSelectable) || list[0]
  if (first && first.name) {
    setSelectedModelName(first.name)
    return first.name
  }
  return ''
}

export function formatModelLabel(name) {
  if (!name) return '选择模型'
  return name
}
