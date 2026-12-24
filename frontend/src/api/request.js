import axios from 'axios'
import { getAjaxError, unwrapAjaxBody, redirectToLoginOn401 } from '@/utils/ajaxResult'

const service = axios.create({
  baseURL: '/api',
  timeout: 60000,
  withCredentials: true,
})

function isAuthCredentialRequest(config) {
  const url = ((config && config.url) || '').toLowerCase()
  // 登录/注册相关 401 是业务失败（如密码错误），不是会话失效
  return (
    url.indexOf('/auth/login') >= 0 ||
    url.indexOf('/auth/register') >= 0 ||
    url.indexOf('/auth/change-password') >= 0 ||
    url.indexOf('/auth/change-email') >= 0
  )
}

// 响应拦截器：统一解包 AjaxResult.data（D11）
service.interceptors.response.use(
  (response) => unwrapAjaxBody(response.data),
  (error) => {
    const body = error.response && error.response.data
    if (error.response && error.response.status === 401) {
      const msg = getAjaxError(body, '未登录，请重新登录')
      if (!isAuthCredentialRequest(error.config)) {
        redirectToLoginOn401()
      }
      return Promise.reject(new Error(msg))
    }
    const msg = getAjaxError(body, error.message || 'API 请求失败')
    console.error('API 请求失败:', msg)
    return Promise.reject(new Error(msg))
  },
)

export default service
