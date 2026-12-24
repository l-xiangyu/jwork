/**
 * 解包 AjaxResult 响应体（用于 axios 拦截器或已解析的 JSON）。
 * TableDataInfo（含 rows）返回 { rows, total }；否则返回 data。
 *
 * @param {*} body
 * @returns {*}
 */
export function unwrapAjaxBody(body) {
  if (!body || typeof body !== 'object') return body
  if (!Object.prototype.hasOwnProperty.call(body, 'code')) return body
  if (!isAjaxSuccess(body)) {
    throw new Error(getAjaxError(body))
  }
  if (Array.isArray(body.rows)) {
    return { rows: body.rows, total: Number(body.total) || 0 }
  }
  return getAjaxData(body)
}

/**
 * 解析 fetch Response；AjaxResult 校验并返回 data（或 TableDataInfo 的 rows/total）。
 *
 * @param {Response} res
 * @param {string} [fallbackMessage]
 * @returns {Promise<*>}
 */
export async function readFetchJson(res, fallbackMessage = '请求失败') {
  const contentType = (res.headers.get('content-type') || '').toLowerCase()
  const text = await res.text()
  if (!contentType.includes('application/json')) {
    const hint = text.trim().startsWith('<!DOCTYPE') || text.trim().startsWith('<html')
      ? '（后端可能未重启）'
      : ''
    throw new Error((fallbackMessage || '请求失败') + hint)
  }
  let body = {}
  try {
    body = text ? JSON.parse(text) : {}
  } catch (e) {
    throw new Error((fallbackMessage || '响应解析失败') + ': ' + e.message)
  }
  if (!res.ok) {
    throw new Error(getAjaxError(body, fallbackMessage) + (res.status ? ': ' + res.status : ''))
  }
  return unwrapAjaxBody(body)
}

/**
 * 判断后端 AjaxResult 是否成功。
 * 兼容新版 { code: 200 } 与旧版 { status: 'success' }。
 */
export function isAjaxSuccess(data) {
  if (!data || typeof data !== 'object') return false
  if (data.code === 200) return true
  return data.status === 'success'
}

/**
 * 从 AjaxResult 取错误文案。
 */
export function getAjaxError(data, fallback = '操作失败') {
  if (!data || typeof data !== 'object') return fallback
  return data.msg || data.error || data.message || fallback
}

/**
 * 从 AjaxResult 取 data 字段；若已是裸对象则原样返回。
 */
export function getAjaxData(data) {
  if (!data || typeof data !== 'object') return null
  return data.data !== undefined ? data.data : data
}

/**
 * 从 AjaxResult 中取出列表（data 为数组，或 data 直接是数组）。
 *
 * @param {*} res 接口响应
 * @param {string} [nestedKey] data 对象内的数组字段名
 * @returns {Array}
 */
export function unwrapAjaxList(res, nestedKey) {
  if (Array.isArray(res)) return res
  if (!res || typeof res !== 'object') return []
  if (nestedKey && res.data && Array.isArray(res.data[nestedKey])) {
    return res.data[nestedKey]
  }
  if (Array.isArray(res.data)) return res.data
  if (nestedKey && res[nestedKey] && Array.isArray(res[nestedKey])) {
    return res[nestedKey]
  }
  return []
}

/**
 * 从 AjaxResult 中取出嵌套对象（如 { skills: [...] }）。
 *
 * @param {*} res 接口响应
 * @param {string} key 字段名
 * @returns {*|null}
 */
export function unwrapAjaxObject(res, key) {
  if (!res || typeof res !== 'object') return null
  const payload = getAjaxData(res)
  if (payload && typeof payload === 'object' && payload[key] !== undefined) {
    return payload[key]
  }
  if (res[key] !== undefined) return res[key]
  return null
}

let redirecting401 = false

/**
 * 会话失效统一跳登录（axios 与 apiFetch 共用，避免 401 死循环）。
 */
export function redirectToLoginOn401() {
  if (typeof sessionStorage !== 'undefined' && sessionStorage.getItem('jai_logging_out') === '1') {
    return
  }
  if (typeof window === 'undefined') return
  const hash = (window.location.hash || '').toLowerCase()
  if (hash.indexOf('/login') >= 0) return
  if (redirecting401) return
  redirecting401 = true
  window.location.href = '/#/login'
}

function isAuthCredentialUrl(url) {
  const path = String(url || '').toLowerCase()
  return (
    path.indexOf('/auth/login') >= 0 ||
    path.indexOf('/auth/register') >= 0 ||
    path.indexOf('/auth/change-password') >= 0 ||
    path.indexOf('/auth/change-email') >= 0
  )
}

/**
 * 带 Cookie 凭证的 fetch 封装（所有 /api 请求须 credentials:'include'）。
 * 401（非登录/注册业务失败）→ 跳登录页。
 * @param {string} url
 * @param {RequestInit} [options]
 * @returns {Promise<Response>}
 */
export function apiFetch(url, options = {}) {
  return fetch(url, { credentials: 'include', ...options }).then((res) => {
    if (res.status === 401 && !isAuthCredentialUrl(url)) {
      redirectToLoginOn401()
    }
    return res
  })
}
