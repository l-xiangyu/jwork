/**
 * Socket.IO 消息编解码工具
 * 1:1 对齐原版 utils/socketio.ts
 *
 * 协议说明：
 * Socket.IO v2 消息格式 (包装在 Engine.IO MESSAGE 包中):
 *   <packet type>[<# of binary attachments>-][<namespace>,][<acknowledgment id>][JSON payload]
 *
 * 参考：https://github.com/socketio/socket.io-protocol
 */
import { SocketIoPacketType, EngineIoPacketType } from '@/constants/socketio'
import store from '@/store'

/**
 * 当前语言获取
 * 对齐原版 getCurrentLang / normalizeLocale
 * @returns {string}
 */
function getCurrentLang() {
  try {
    // 尝试从 localStorage 或其他来源获取当前语言
    return localStorage.getItem('magic_language') || 'zh-CN'
  } catch {
    return 'zh-CN'
  }
}

/**
 * 构建 payload 数据（包含 context 和 data）
 * 1:1 对齐原版 genPayload
 * @param {*} data 业务数据
 * @param {Object} [context={}] 额外上下文
 * @returns {{ context: Object, data: * }}
 */
function genPayload(data, context = {}) {
  const state = (store && store.state) || {}
  const user = state.user || {}
  // 会话走 HttpOnly Cookie（JAISESSIONID），不再使用 localStorage Token
  return {
    context: {
      timestamp: Date.now(),
      organization_code: user.organizationCode || '',
      language: getCurrentLang(),
      signature: '',
      ...context
    },
    data
  }
}

/**
 * 编码 Socket.IO 消息为发送格式
 * 1:1 对齐原版 encodeSocketIoMessage
 *
 * Socket.IO 数据包结构：
 * <packet type>[<# of binary attachments>-][<namespace>,][<acknowledgment id>][JSON-stringified payload without binary]
 *
 * @param {string} type 事件类型
 * @param {*} data JSON 数据
 * @param {number} [ackId=1] ACK ID
 * @param {Object} [context={}] 上下文
 * @param {number} [socketioPacketType=SocketIoPacketType.EVENT] Socket.IO 包类型
 * @param {string} [nsp='/im'] 命名空间
 * @param {string} [engineioPackType=EngineIoPacketType.MESSAGE] Engine.IO 包类型
 * @returns {string} 完整的 Socket.IO 消息字符串
 */
export function encodeSocketIoMessage(
  type,
  data,
  ackId = 1,
  context = {},
  socketioPacketType = SocketIoPacketType.EVENT,
  nsp = '/im',
  engineioPackType = EngineIoPacketType.MESSAGE
) {
  const namespace = nsp ? `${nsp},` : ''
  const payload = genPayload(data, context)

  // 最终格式: "<engineio_type><socketio_type><namespace>,<ackId>[JSON_ARRAY]"
  // 例: "42/im,1[\"eventType\",{\"context\":{...},\"data\":{...}}]"
  return `${engineioPackType}${socketioPacketType}${namespace}${ackId}${JSON.stringify([type, payload])}`
}

/**
 * 简化的 Socket.IO 消息解码器
 * 对齐原版 decodeSocketIoMessage（原版使用 socket.io-parser 的 Decoder）
 *
 * 我们实现简化版解码器，处理纯文本 Socket.IO 数据包：
 * 格式: <packet_type>[<namespace>,][<ack_id>]<json_array>
 *
 * @param {string} data Engine.IO MESSAGE 切片后的 Socket.IO 数据
 * @returns {Promise<{type: string, nsp: string, id: number|undefined, data: Array}>}
 */
export function decodeSocketIoMessage(data) {
  return new Promise((resolve) => {
    try {
      // 解析 Socket.IO 包类型 (第一个字符)
      const packetType = data.charAt(0)
      let remaining = data.slice(1)

      // 跳过可能的二进制附件数量 (格式: <type><count>-)
      // 例如 "51-" 表示 BINARY_EVENT + 1 个附件
      const binaryMatch = remaining.match(/^(\d+)-/)
      if (binaryMatch) {
        remaining = remaining.slice(binaryMatch[0].length)
      }

      // 解析命名空间（以逗号结尾）
      let nsp = '/'
      const commaIndex = remaining.indexOf(',')
      if (commaIndex !== -1) {
        nsp = remaining.slice(0, commaIndex)
        remaining = remaining.slice(commaIndex + 1)
      }

      // 解析 ack ID（数字前缀，在 JSON 数组的 '[' 之前）
      let ackId = undefined
      const bracketIndex = remaining.indexOf('[')
      if (bracketIndex > 0) {
        const ackStr = remaining.slice(0, bracketIndex)
        const parsed = parseInt(ackStr, 10)
        if (!isNaN(parsed)) {
          ackId = parsed
        }
        remaining = remaining.slice(bracketIndex)
      }

      // 解析 JSON payload
      const packetData = JSON.parse(remaining)

      resolve({
        type: packetType,
        nsp,
        id: ackId,
        data: Array.isArray(packetData) ? packetData : [packetData]
      })
    } catch (error) {
      console.error('[socketio] decode error:', error)
      resolve({
        type: '',
        nsp: '/',
        id: undefined,
        data: []
      })
    }
  })
}
