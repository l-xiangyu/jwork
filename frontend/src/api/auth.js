import request from './request'
import { apiFetch, readFetchJson } from '@/utils/ajaxResult'

/** 登录。Body: { userName, password } */
export function login(userName, password) {
  return request.post('/auth/login', { userName, password })
}

/** 登出（短超时，避免卡死按钮） */
export function logout() {
  return request.post('/auth/logout', null, { timeout: 3000 })
}

/** 当前登录用户（路由守卫用） */
export function getMe() {
  return request.get('/auth/me')
}

/** 修改密码。成功后会话失效，需重新登录 */
export function changePassword(oldPassword, newPassword) {
  return request.post('/auth/change-password', { oldPassword, newPassword })
}

/** 修改邮箱。Body: password + email */
export function changeEmail(password, email) {
  return request.post('/auth/change-email', { password, email })
}

/** 注册开关 */
export function getRegisterEnabled() {
  return request.get('/auth/register-enabled')
}

/** 页面算术验证码 */
export function getCaptcha() {
  return request.get('/auth/captcha')
}

/** 发送注册邮箱验证码 */
export async function sendRegisterCode(email, captchaId, captchaCode) {
  const res = await apiFetch('/api/auth/register/send-code', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ email, captchaId, captchaCode }),
  })
  return readFetchJson(res, '发送验证码失败')
}

/** 自助注册 */
export async function register(userName, email, password, emailCode) {
  const res = await apiFetch('/api/auth/register', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ userName, email, password, emailCode }),
  })
  return readFetchJson(res, '注册失败')
}

/** 忘记密码：发送邮箱验证码 */
export async function sendForgotPasswordCode(email, captchaId, captchaCode) {
  const res = await apiFetch('/api/auth/forgot-password/send-code', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ email, captchaId, captchaCode }),
  })
  return readFetchJson(res, '发送验证码失败')
}

/** 忘记密码：重置。Body: email, emailCode, newPassword */
export async function resetForgotPassword(email, emailCode, newPassword) {
  const res = await apiFetch('/api/auth/forgot-password/reset', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ email, emailCode, newPassword }),
  })
  return readFetchJson(res, '重置密码失败')
}
