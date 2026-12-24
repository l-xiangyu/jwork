/**
 * 存储工具函数
 * 对应原版 @/utils/storage 的 platformKey / wrapperVersion / unwrapperVersion
 */

/**
 * 添加环境前缀的 localStorage key
 * 用于区分不同环境（dev/staging/prod）的缓存数据
 * @param {string} key 原始 key
 * @returns {string} 带前缀的 key
 */
export function platformKey(key) {
  const env = process.env.VUE_APP_ENV || process.env.NODE_ENV || 'development'
  return `magic_${env}/${key}`
}

/**
 * 版本化包装数据
 * 如果未来数据结构变化，可通过 version 号做兼容处理
 * @param {*} data 要缓存的数据
 * @param {number} version 版本号
 * @returns {{ data: *, version: number }}
 */
export function wrapperVersion(data, version = 0) {
  return { data, version }
}

/**
 * 解包版本化数据
 * @param {{ data: *, version: number }} wrapped 包装后的数据
 * @returns {*} 原始数据
 */
export function unwrapperVersion(wrapped) {
  if (wrapped && typeof wrapped === 'object' && 'data' in wrapped) {
    return wrapped.data
  }
  return wrapped
}

/**
 * localStorage 写入（带 try-catch 保护）
 * @param {string} key
 * @param {*} value
 */
export function safeSetItem(key, value) {
  try {
    localStorage.setItem(key, typeof value === 'string' ? value : JSON.stringify(value))
  } catch (e) {
    console.warn('localStorage.setItem failed:', key, e)
  }
}

/**
 * localStorage 读取（带 try-catch 保护）
 * @param {string} key
 * @param {boolean} parse 是否 JSON.parse
 * @returns {*}
 */
export function safeGetItem(key, parse = true) {
  try {
    const val = localStorage.getItem(key)
    if (val == null) return null
    return parse ? JSON.parse(val) : val
  } catch (e) {
    console.warn('localStorage.getItem failed:', key, e)
    return null
  }
}
