import request from './request'

/**
 * 用户分页列表。
 * @param {{ pageNum?: number, pageSize?: number, page?: number }} [params]
 * @returns {Promise<{ rows: Array, total: number }>}
 */
export function listUsers(params = {}) {
  return request.get('/users', { params }).then((res) => {
    if (res && Array.isArray(res.rows)) {
      return { rows: res.rows, total: Number(res.total) || 0 }
    }
    if (Array.isArray(res)) {
      return { rows: res, total: res.length }
    }
    return { rows: [], total: 0 }
  })
}

/**
 * 开户。email 必填。
 * @param {{ userName: string, password: string, email: string, nickName?: string }} body
 */
export function createUser(body) {
  return request.post('/users', body)
}

export function enableUser(id) {
  return request.post('/users/' + encodeURIComponent(id) + '/enable')
}

export function disableUser(id) {
  return request.post('/users/' + encodeURIComponent(id) + '/disable')
}

export function resetUserPassword(id, password) {
  return request.post('/users/' + encodeURIComponent(id) + '/reset-password', { password })
}

/** 解除登录失败锁定 */
export function unlockUserLogin(id) {
  return request.post('/users/' + encodeURIComponent(id) + '/unlock-login')
}

export function deleteUser(id) {
  return request.delete('/users/' + encodeURIComponent(id))
}
