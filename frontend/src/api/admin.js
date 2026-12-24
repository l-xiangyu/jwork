import request from './request'
import { unwrapAjaxList } from '@/utils/ajaxResult'

/**
 * 模型列表（GET /api/admin/models）。
 * @param {string} [status] active / inactive
 */
export function listAdminModels(status) {
  const params = {}
  if (status) params.status = status
  return request.get('/admin/models', { params }).then((res) => unwrapAjaxList(res))
}

/**
 * 新增模型。
 * @param {{ name: string, providerType: string, baseUrl?: string, status?: string }} body
 */
export function createAdminModel(body) {
  return request.post('/admin/models', body)
}

/**
 * 更新模型。
 * @param {{ id: string, name?: string, providerType?: string, baseUrl?: string, status?: string }} body
 */
export function updateAdminModel(body) {
  return request.post('/admin/models/update', body)
}

/**
 * 软删模型。
 * @param {string} id
 */
export function deleteAdminModel(id) {
  return request.post('/admin/models/delete', { id })
}

/**
 * 系统信息（GET /api/admin/system-info）。
 */
export function getSystemInfo() {
  return request.get('/admin/system-info')
}

/**
 * 审计日志分页（GET /api/admin/audit-log，TableDataInfo）。
 * @param {{ page?: number, pageSize?: number, action?: string, targetType?: string, status?: string }} query
 */
export function listAuditLog(query = {}) {
  const params = {
    page: query.page || 1,
    pageSize: query.pageSize || 20,
  }
  if (query.action) params.action = query.action
  if (query.targetType) params.targetType = query.targetType
  if (query.status) params.status = query.status
  return request.get('/admin/audit-log', { params }).then((res) => {
    if (res && Array.isArray(res.rows)) {
      return { rows: res.rows, total: Number(res.total) || 0 }
    }
    return { rows: [], total: 0 }
  })
}
