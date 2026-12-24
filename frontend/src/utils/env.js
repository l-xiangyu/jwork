/**
 * 前端环境配置读取工具
 * 1:1 对齐原版 utils/env.ts 的核心模式
 *
 * 配置来源优先级（由高到低）：
 *   1. window.CONFIG (服务端注入，对齐原版)
 *   2. process.env (Vue CLI 构建时环境变量，对齐原版 import.meta.env)
 *   3. defaultValue (硬编码兜底)
 *
 * 命名约定：
 *   - 服务端注入前缀：window.CONFIG.MAGIC_*
 *   - 环境变量无前缀（原版使用 VITE_ 前缀，Vue CLI 使用 VUE_APP_ 前缀）
 *   - 本文件统一暴露不含前缀的 key，内部处理前缀差异
 */

/** 是否开发环境 */
export const isDev = process.env.NODE_ENV === 'development'

/**
 * 读取配置值
 * 对齐原版 env(key) — 从 window.CONFIG、构建时环境变量、默认值依次读取
 *
 * @param {string} key 配置键名（如 "MAGIC_SOCKET_BASE_URL"）
 * @param {string} [defaultValue=''] 兜底默认值
 * @returns {string}
 */
export function env(key, defaultValue = '') {
  // 1. 服务端注入的 window.CONFIG（运行时，优先级最高）
  try {
    if (typeof window !== 'undefined' && window.CONFIG && window.CONFIG[key] !== undefined) {
      return window.CONFIG[key]
    }
  } catch (_) { /* SSR 环境忽略 */ }

  // 2. Vue CLI 构建时环境变量（VUE_APP_ 前缀自动可用）
  try {
    const vueAppKey = 'VUE_APP_' + key
    if (process.env[vueAppKey] !== undefined && process.env[vueAppKey] !== '') {
      return process.env[vueAppKey]
    }
    // 也检查原始 key（CI 等场景可能直接注入）
    if (process.env[key] !== undefined && process.env[key] !== '') {
      return process.env[key]
    }
  } catch (_) { /* 非 Node 环境忽略 */ }

  return defaultValue
}

/**
 * 读取整数配置
 * @param {string} key
 * @param {number} [defaultValue=0]
 * @returns {number}
 */
export function intEnv(key, defaultValue = 0) {
  const value = env(key, String(defaultValue))
  const parsed = parseInt(value, 10)
  return isNaN(parsed) ? defaultValue : parsed
}

/**
 * 读取布尔配置
 * @param {string} key
 * @param {boolean} [defaultValue=false]
 * @returns {boolean}
 */
export function boolEnv(key, defaultValue = false) {
  const value = env(key, String(defaultValue))
  return value === 'true' || value === '1' || value === true
}

/**
 * MCP OAuth 前端回跳提示用（真正的回调在后端 /api/mcp/oauth/callback）。
 * 后端基址由 JAI_MCP_OAUTH_PUBLIC_BASE_URL 配置。
 */
export const MCP_OAUTH_HINT = env('MCP_OAUTH_ENABLED', '')

/**
 * 对话「联网搜索」按钮默认是否勾选。
 * 构建时：{@code VUE_APP_INTERNET_SEARCH_DEFAULT}；运行时：{@code window.CONFIG.INTERNET_SEARCH_DEFAULT}。
 * 与后端 {@code JAI_INTERNET_SEARCH_DEFAULT} 对齐，默认 true。
 */
export const INTERNET_SEARCH_DEFAULT = boolEnv('INTERNET_SEARCH_DEFAULT', true)

