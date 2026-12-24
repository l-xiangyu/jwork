/**
 * 随机 ID 生成器
 * 1:1 对齐原版 utils/random.ts
 * 原版使用 nanoid，这里实现一个简化版避免额外依赖
 */

const ALPHABET = '0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz'

/**
 * 生成指定长度的随机 ID
 * 对齐 nanoid 的行为
 * @param {number} [len=8] ID 长度
 * @returns {string}
 */
export function genRequestId(len = 8) {
  let id = ''
  const bytes = new Uint8Array(len)
  if (typeof crypto !== 'undefined' && crypto.getRandomValues) {
    crypto.getRandomValues(bytes)
  } else {
    // Fallback for environments without crypto
    for (let i = 0; i < len; i++) {
      bytes[i] = Math.floor(Math.random() * 256)
    }
  }
  for (let i = 0; i < len; i++) {
    id += ALPHABET[bytes[i] % ALPHABET.length]
  }
  return id
}

const APP_MESSAGE_ID_PREFIX = 'WEB-'

/**
 * 生成应用消息 ID
 * 1:1 对齐原版 genAppMessageId
 * @returns {string} 例如 "WEB-abc123def"
 */
export function genAppMessageId() {
  return APP_MESSAGE_ID_PREFIX + genRequestId(21)
}

/**
 * 检查是否为应用消息 ID
 * 对齐原版 isAppMessageId
 * @param {string} id
 * @returns {boolean}
 */
export function isAppMessageId(id) {
  return typeof id === 'string' && id.startsWith(APP_MESSAGE_ID_PREFIX)
}
