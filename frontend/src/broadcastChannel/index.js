/**
 * BroadcastChannel 跨标签页通信
 * 1:1 对齐原版 broadcastChannel/index.ts 的核心逻辑
 *
 * 简化实现：去掉 EventFactory 中间层，直接用 onmessage 回调分发
 * 用于组织红点、用户切换等跨 tab 同步场景
 */

const CHANNEL_NAME = 'magic-chat-broadcast-channel'

let channel = null
const listeners = {}

function getChannel() {
  if (!channel) {
    try {
      channel = new BroadcastChannel(CHANNEL_NAME)
      channel.onmessage = (event) => {
        const { type, payload } = event.data || {}
        if (type && listeners[type]) {
          listeners[type].forEach((fn) => {
            try { fn(payload) } catch (e) { console.warn('[BroadcastChannel] listener error:', e) }
          })
        }
      }
    } catch (e) {
      console.warn('[BroadcastChannel] not supported:', e)
      channel = null
    }
  }
  return channel
}

/**
 * 发送消息
 * @param {string} type - 事件类型
 * @param {*} payload - 数据负载
 */
function send(type, payload) {
  const ch = getChannel()
  if (!ch) return
  try {
    ch.postMessage({ type, payload, timestamp: Date.now() })
  } catch (e) {
    console.warn('[BroadcastChannel] send error:', e)
  }
}

/**
 * 监听事件
 * @param {string} type - 事件类型
 * @param {Function} fn - 回调
 * @returns {Function} 取消监听函数
 */
function on(type, fn) {
  if (!listeners[type]) {
    listeners[type] = []
  }
  listeners[type].push(fn)
  return () => {
    listeners[type] = listeners[type].filter((f) => f !== fn)
  }
}

/**
 * 关闭频道
 */
function close() {
  if (channel) {
    channel.close()
    channel = null
  }
}

/**
 * BroadcastChannelSender — 原版 BroadcastChannelSender 的简化实现
 * 目前只保留红点所需的 updateOrganizationDot
 */
export const BroadcastChannelSender = {
  /**
   * 更新组织红点（跨 tab 同步）
   * 对齐原版 BroadcastChannelSender.updateOrganizationDot
   * @param {{ magicId: string, organizationCode: string, count: number, seqId?: string }} data
   */
  updateOrganizationDot(data) {
    send('UPDATE_ORGANIZATION_DOT', data)
  },
}

/**
 * BroadcastChannelReceiver — 接收跨 tab 事件
 */
export const BroadcastChannelReceiver = {
  /**
   * 监听 UPDATE_ORGANIZATION_DOT 事件
   * @param {Function} fn
   * @returns {Function} 取消监听
   */
  onUpdateOrganizationDot(fn) {
    return on('UPDATE_ORGANIZATION_DOT', fn)
  },
}

export default { BroadcastChannelSender, BroadcastChannelReceiver, close }
