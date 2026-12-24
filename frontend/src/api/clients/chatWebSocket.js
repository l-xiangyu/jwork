/**
 * 聊天 WebSocket 连接类
 * 1:1 对齐原版 apis/clients/chatWebSocket.tsx (912行)
 *
 * 负责管理 WebSocket 连接、心跳检测和自动重连
 * 基于 Socket.IO 协议 (Engine.IO v3 + Socket.IO v2)
 */
import { EngineIoPacketType } from '@/constants/socketio'
import { decodeSocketIoMessage } from '@/utils/socketio'
import { env } from '@/utils/env'
import EventBus from '@/utils/EventBus'
import { VisibilityListener } from './chatWebSocket/VisibilityListener'
import { NetworkListener } from './chatWebSocket/NetworkListener'
import { AppActiveListener } from './chatWebSocket/AppActiveListener'
import store from '@/store'

/**
 * WebSocket 连接就绪状态
 * 1:1 对齐原版 types/websocket.ts WebSocketReadyState
 */
export const WebSocketReadyState = Object.freeze({
  CONNECTING: 0,
  OPEN: 1,
  CLOSING: 2,
  CLOSED: 3
})

/**
 * 获取 WebSocket 服务端地址
 * 对齐原版 env("MAGIC_SOCKET_BASE_URL")
 * 优先级: window.CONFIG > process.env > window.location 推导
 */
function getSocketBaseUrl() {
  const configured = env('MAGIC_SOCKET_BASE_URL')
  if (configured) return configured

  // 兜底：基于当前页面 location 构造
  try {
    const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
    return `${protocol}//${window.location.host}`
  } catch (_) {
    return 'ws://localhost:8002'
  }
}

/**
 * 将 HTTP/WS URL 转换为 Socket.IO WebSocket 地址
 * 1:1 对齐原版 UrlUtils.transformToSocketIoUrl
 */
function transformToSocketIoUrl(url) {
  return `${url}/socket.io/?EIO=3&transport=websocket&timestamp=${Date.now()}`
}

const logger = {
  log: (...args) => console.log('[ChatWebSocket]', ...args),
  warn: (...args) => console.warn('[ChatWebSocket]', ...args),
  error: (...args) => console.error('[ChatWebSocket]', ...args)
}

/**
 * ChatWebSocket — WebSocket 连接管理核心类
 * 继承 EventBus，对外暴露事件驱动接口
 */
export class ChatWebSocket extends EventBus {
  constructor(url) {
    super()

    // WebSocket 实例
    this._socket = null

    // 服务端地址
    this._url = url || getSocketBaseUrl()

    // 重连参数
    this._reconnectAttempts = 0
    this._maxReconnectAttempts = Infinity
    this._baseReconnectInterval = 3000
    this._maxReconnectInterval = 30000
    this._pendingReconnect = false

    // 心跳参数
    this._heartbeatInterval = 10000
    this._heartbeatTimeout = 2000
    this._lastHeartbeatTime = 0
    this._heartbeatTimer = null

    // 重连定时器
    this._reconnectTimer = null

    // 连接幂等性 Promise
    this._connectingPromise = null

    // 是否曾经成功连接过
    this._hasConnectedBefore = false

    // ACK 计数器
    this._ackCounter = Date.now()

    // 初始化监听器
    this._visibilityListener = new VisibilityListener()
    this._networkListener = new NetworkListener()
    this._appActiveListener = new AppActiveListener()

    // ---- 页面可见性变化回调 ----
    this._visibilityListener.onVisibleChange((visible) => {
      if (!visible) {
        logger.log('页面不可见，暂停重连')
        if (this._reconnectTimer) {
          clearTimeout(this._reconnectTimer)
          this._reconnectTimer = null
          this._pendingReconnect = true
        }
      } else {
        logger.log('页面重新可见，检查是否需要恢复重连')
        if (this._connectingPromise || this.isConnected) {
          logger.log('已有连接或正在连接，跳过页面可见触发的重连')
          return
        }
        if (this._pendingReconnect && !this.isConnected && this._networkListener.getIsOnline()) {
          this._pendingReconnect = false
          logger.log('页面重新可见，触发重连')
          this._reconnect({ immediate: true })
        }
      }
    })

    // ---- 网络状态变化回调 ----
    this._networkListener.onOnlineChange((online) => {
      if (online) {
        logger.log('网络恢复，检查是否需要重连')
        if (this._connectingPromise || this.isConnected) {
          logger.log('已有连接或正在连接，跳过网络恢复触发的重连')
          return
        }
        if (this._pendingReconnect || this._reconnectAttempts > 0) {
          this._pendingReconnect = false
          this._reconnectAttempts = 0
          logger.log('网络恢复，触发重连')
          this._reconnect({ immediate: true })
        } else if (!this.isConnected) {
          logger.log('网络恢复，尝试建立 WebSocket 连接')
          this.connect()
        }
      } else {
        logger.log('网络断开，暂停重连尝试')
        if (this._reconnectTimer) {
          clearTimeout(this._reconnectTimer)
          this._reconnectTimer = null
          this._pendingReconnect = true
        }
      }
    })

    // ---- App 活跃状态变化回调 ----
    this._appActiveListener.onActiveChange((active) => {
      if (!active) {
        logger.log('App 变为不活跃，暂停重连')
        if (this._reconnectTimer) {
          clearTimeout(this._reconnectTimer)
          this._reconnectTimer = null
          this._pendingReconnect = true
        }
      } else {
        logger.log('App 重新活跃，检查是否需要恢复重连')
        if (this._connectingPromise || this.isConnected) {
          logger.log('已有连接或正在连接，跳过 App 活跃触发的重连')
          return
        }
        if (
          this._pendingReconnect &&
          !this.isConnected &&
          this._networkListener.getIsOnline() &&
          this._visibilityListener.getIsVisible()
        ) {
          this._pendingReconnect = false
          logger.log('App 重新活跃，触发重连')
          this._reconnect({ immediate: true })
        }
      }
    })
  }

  /**
   * 建立 WebSocket 连接
   * 1:1 对齐原版 connect()
   * @param {Object} [options] 连接选项
   * @param {boolean} [options.showLoading=true] 是否显示连接 loading
   * @returns {Promise<WebSocket|null>}
   */
  connect(options) {
    const { showLoading = true } = options || {}

    // 懒加载初始化监听器
    this._visibilityListener.init()
    this._networkListener.init()
    this._appActiveListener.init()

    // 幂等性：正在连接中则复用
    if (this._connectingPromise) {
      logger.log('检测到正在进行的连接，返回现有 Promise')
      return this._connectingPromise
    }

    const that = this
    logger.log(`开始建立连接，目标地址: ${that._url}`)

    this._connectingPromise = new Promise((resolve) => {
      if (showLoading) {
        store.commit('SET_WS_CONNECTING', true)
      }

      let connectTimer = null

      try {
        if (that.isConnected) {
          logger.log('连接跳过：连接已存在且正常')
          resolve(that._socket)
          return
        }

        // 清理旧连接
        if (that._socket) {
          logger.log('清理历史 WebSocket 实例')
          that._stopHeartbeat()

          if (
            that._socket.readyState !== WebSocketReadyState.CLOSED &&
            that._socket.readyState !== WebSocketReadyState.CLOSING
          ) {
            const closeEvent = new CloseEvent('close', {
              code: 1000,
              reason: '建立新连接前清理旧连接',
              wasClean: true
            })
            that.emit('close', closeEvent)
            that._socket.close()
          }

          that._removeEventHandlers()
          that._socket = null
        }

        // 转换为 Socket.IO WebSocket URL
        const socketIoUrl = transformToSocketIoUrl(that._url)
        that._socket = new WebSocket(socketIoUrl)
        that._initEventHandlers()

        const cleanup = () => {
          if (connectTimer) {
            clearTimeout(connectTimer)
            connectTimer = null
          }
          that._socket && that._socket.removeEventListener('open', onOpen)
          that._socket && that._socket.removeEventListener('error', onError)
          that._socket && that._socket.removeEventListener('close', onClose)
        }

        const onOpen = () => {
          cleanup()
          resolve(that._socket)
        }

        const onError = (e) => {
          cleanup()
          logger.error('连接失败 (error)', e)
          if (
            that._socket &&
            that._socket.readyState !== WebSocketReadyState.CLOSED &&
            that._socket.readyState !== WebSocketReadyState.CLOSING
          ) {
            that._socket.close()
          }
          resolve(null)
        }

        const onClose = (e) => {
          cleanup()
          logger.warn('连接关闭 (close)', e)
          resolve(null)
        }

        that._socket.addEventListener('open', onOpen)
        that._socket.addEventListener('error', onError)
        that._socket.addEventListener('close', onClose)

        // 连接超时 10 秒
        connectTimer = setTimeout(() => {
          logger.error('连接超时')
          cleanup()
          if (that._socket && that._socket.readyState === WebSocketReadyState.CONNECTING) {
            that._socket.close()
          }
          resolve(null)
        }, 10000)
      } catch (error) {
        logger.error('连接异常:', error)
        resolve(null)
      }
    })
      .then((res) => {
        if (showLoading) {
          store.commit('SET_WS_CONNECTING', false)
        }
        if (res) {
          logger.log(`连接完成，连接状态: ${res.readyState}`)
        } else {
          logger.warn('连接完成，但未获得有效连接')
        }
        return res
      })
      .finally(() => {
        this._connectingPromise = null
      })

    return this._connectingPromise
  }

  /**
   * 处理连接成功事件
   * 1:1 对齐原版 handleOpen
   */
  _handleOpen(event) {
    const wasReconnecting = this._reconnectAttempts > 0
    const isReconnect = this._hasConnectedBefore
    this._hasConnectedBefore = true

    this.emit('open', { ...event, reconnect: isReconnect })

    this._reconnectAttempts = 0

    if (this._reconnectTimer) {
      clearTimeout(this._reconnectTimer)
      this._reconnectTimer = null
      logger.log('清理重连定时器')
    }

    logger.log(`WebSocket连接成功${wasReconnecting ? '(重连恢复)' : '(首次连接)'}`, {
      readyState: this._socket && this._socket.readyState,
      url: this._socket && this._socket.url
    })

    if (wasReconnecting) {
      logger.log('触发连接恢复事件，处理离线期间的消息队列')
      if (typeof window !== 'undefined') {
        window.dispatchEvent(new CustomEvent('websocket:reconnected'))
      }
    }
  }

  /**
   * 处理连接关闭事件
   * 1:1 对齐原版 handleClose
   */
  _handleClose(event) {
    logger.log('WebSocket连接关闭', {
      code: event.code,
      reason: event.reason || '无具体原因',
      wasClean: event.wasClean,
      reconnectAttempts: this._reconnectAttempts
    })
    this.emit('close', event)
    this._reconnect()
  }

  /**
   * 处理连接错误事件
   * 1:1 对齐原版 handleError
   */
  _handleError(error) {
    logger.error('WebSocket连接错误', {
      error,
      readyState: this._socket && this._socket.readyState,
      url: this._socket && this._socket.url,
      reconnectAttempts: this._reconnectAttempts
    })
    this.emit('error', error)
  }

  /**
   * 处理消息接收事件
   * 1:1 对齐原版 handleMessage
   */
  _handleMessage(event) {
    this.emit('message', event)
    try {
      const engineIoPacketType = event.data.slice(0, 1)
      switch (engineIoPacketType) {
        case EngineIoPacketType.OPEN:
          this._handleOpenPacket(event)
          break
        case EngineIoPacketType.PONG:
          this._handlePongPacket()
          break
        case EngineIoPacketType.MESSAGE:
          this._receiveMessagePacket(event)
          break
        default:
          break
      }
    } catch (error) {
      logger.error('onmessage error:', error)
    }
  }

  /**
   * 移除 WebSocket 事件监听器
   * 1:1 对齐原版 removeEventHandlers
   */
  _removeEventHandlers() {
    if (!this._socket) return

    this._socket.removeEventListener('open', this._handleOpenBound)
    this._socket.removeEventListener('close', this._handleCloseBound)
    this._socket.removeEventListener('error', this._handleErrorBound)
    this._socket.removeEventListener('message', this._handleMessageBound)
  }

  /**
   * 初始化 WebSocket 事件处理器
   * 1:1 对齐原版 initEventHandlers
   */
  _initEventHandlers() {
    if (!this._socket) return

    // 绑定 this 上下文，保持引用一致以便 removeEventListener
    this._handleOpenBound = this._handleOpen.bind(this)
    this._handleCloseBound = this._handleClose.bind(this)
    this._handleErrorBound = this._handleError.bind(this)
    this._handleMessageBound = this._handleMessage.bind(this)

    this._removeEventHandlers()

    this._socket.addEventListener('open', this._handleOpenBound)
    this._socket.addEventListener('close', this._handleCloseBound)
    this._socket.addEventListener('error', this._handleErrorBound)
    this._socket.addEventListener('message', this._handleMessageBound)
  }

  /**
   * 接收业务消息包
   * 1:1 对齐原版 receiveMessagePacket
   */
  _receiveMessagePacket(event) {
    decodeSocketIoMessage(event.data.slice(1)).then((packet) => {
      const { data: packetData } = packet
      if (Array.isArray(packetData) && packetData.length === 2) {
        const [type, payload] = packetData
        const parsedPayload = typeof payload === 'string' ? JSON.parse(payload) : payload
        this.emit('businessMessage', { type, payload: parsedPayload })
      }
    })
  }

  /**
   * 处理心跳响应 (PONG)
   * 1:1 对齐原版 handlePongPacket
   */
  _handlePongPacket() {
    if (this._lastHeartbeatTime) {
      const timeout = Date.now() - this._lastHeartbeatTime
      if (this._heartbeatTimeout && timeout > this._heartbeatTimeout) {
        logger.log('心跳超时，关闭连接', { timeout, threshold: this._heartbeatTimeout })
        this._socket && this._socket.close()
      }
      this._lastHeartbeatTime = 0
    }
  }

  /**
   * 处理连接成功包 (Engine.IO OPEN)
   * 1:1 对齐原版 handleOpenPacket
   */
  _handleOpenPacket(event) {
    try {
      const data = JSON.parse(event.data.slice(1))
      this._heartbeatInterval = data.pingInterval || 10000
      this._heartbeatTimeout = data.pingTimeout || 2000
      this._startHeartbeat()
    } catch (e) {
      logger.error('解析 OPEN 包失败', e)
    }
  }

  /**
   * 发送心跳包 (Engine.IO PING)
   * 1:1 对齐原版 sendHeartbeatPacket
   */
  _sendHeartbeatPacket() {
    if (this._socket && this._socket.readyState === WebSocketReadyState.OPEN) {
      this._socket.send(EngineIoPacketType.PING)
      this._lastHeartbeatTime = Date.now()
    }
  }

  /**
   * 启动心跳检测机制
   * 1:1 对齐原版 startHeartbeat
   */
  _startHeartbeat() {
    if (this._heartbeatTimer) {
      clearInterval(this._heartbeatTimer)
      this._heartbeatTimer = null
    }

    this._sendHeartbeatPacket()
    this._heartbeatTimer = setInterval(() => {
      this._sendHeartbeatPacket()
    }, this._heartbeatInterval)
  }

  /**
   * 停止心跳检测
   * 1:1 对齐原版 stopHeartbeat
   */
  _stopHeartbeat() {
    if (this._heartbeatTimer) {
      clearInterval(this._heartbeatTimer)
      this._heartbeatTimer = null
    }
  }

  /**
   * 计算指数退避重连间隔
   * 1:1 对齐原版 calculateReconnectDelay
   * @param {number} attempt 当前尝试次数
   * @returns {number} 延迟毫秒数
   */
  _calculateReconnectDelay(attempt) {
    return Math.min(
      this._baseReconnectInterval * Math.pow(2, attempt),
      this._maxReconnectInterval
    )
  }

  /**
   * 执行自动重连策略
   * 1:1 对齐原版 reconnect
   * @param {Object} [options]
   * @param {boolean} [options.immediate=false] 是否立即重连
   * @returns {Promise<WebSocket|null>}
   */
  _reconnect(options) {
    const { immediate = false } = options || {}
    return new Promise((resolve) => {
      // 如果已经在连接中
      if (this._connectingPromise) {
        logger.log('已有连接正在进行，跳过重连')
        resolve(
          this._connectingPromise.then((socket) => {
            if (socket) return socket
            logger.log('当前连接尝试失败，继续执行重连逻辑')
            return this._reconnect()
          })
        )
        return
      }

      // 已经连接成功
      if (this.isConnected) {
        logger.log('连接已存在，跳过重连')
        resolve(this._socket)
        return
      }

      // 已有重连定时器在运行
      if (this._reconnectTimer) {
        logger.log('已有重连定时器在运行，跳过本次重连请求')
        resolve(null)
        return
      }

      // 触发重连开始事件
      this.emit('reconnecting', undefined)

      // 检查网络状态
      if (!this._networkListener.getIsOnline()) {
        logger.log('网络离线，暂存重连请求')
        this._pendingReconnect = true
        resolve(null)
        return
      }

      // 检查页面可见性
      if (!this._visibilityListener.getIsVisible()) {
        logger.log('页面不可见，暂存重连请求')
        this._pendingReconnect = true
        resolve(null)
        return
      }

      // 检查 App 活跃状态
      if (!this._appActiveListener.getIsActive()) {
        logger.log('App 不活跃，暂存重连请求')
        this._pendingReconnect = true
        resolve(null)
        return
      }

      const that = this
      const attemptReconnect = (reconnectDelay) => {
        if (!that._networkListener.getIsOnline()) {
          logger.log('网络离线，暂存重连请求')
          that._pendingReconnect = true
          resolve(null)
          return
        }

        if (!that._visibilityListener.getIsVisible()) {
          logger.log('页面不可见，暂存重连请求')
          that._pendingReconnect = true
          resolve(null)
          return
        }

        if (!that._appActiveListener.getIsActive()) {
          logger.log('App 不活跃，暂存重连请求')
          that._pendingReconnect = true
          resolve(null)
          return
        }

        const attemptNumber = that._reconnectAttempts + 1
        const delayLabel = reconnectDelay > 0 ? `${reconnectDelay}ms` : '0ms'
        const maxAttemptsLabel =
          that._maxReconnectAttempts === Infinity ? '' : `/${that._maxReconnectAttempts}`
        logger.log(`尝试重连 (${attemptNumber}${maxAttemptsLabel})，延迟: ${delayLabel}`)
        that._reconnectAttempts += 1
        resolve(that.connect())
      }

      if (immediate) {
        attemptReconnect(0)
        return
      }

      const delay = this._calculateReconnectDelay(this._reconnectAttempts)

      this._reconnectTimer = setTimeout(() => {
        that._reconnectTimer = null
        attemptReconnect(delay)
      }, delay)
    })
  }

  /**
   * 发送消息（无响应等待）
   * 1:1 对齐原版 send
   * @param {string|ArrayBuffer|Blob} message
   */
  send(message) {
    if (this.isConnected) {
      this._socket.send(message)
    } else {
      throw new Error('WebSocket未连接')
    }
  }

  /**
   * 发送消息并等待响应 (sendAsync)
   * 1:1 对齐原版 sendAsync
   * @param {string|ArrayBuffer|Blob} message
   * @param {number} [ackId]
   * @returns {Promise<{id: number, data: *}>}
   */
  sendAsync(message, ackId) {
    const that = this
    let socket = that._socket

    if (!socket) {
      return that.connect().then((s) => {
        socket = s
        if (!socket) throw new Error('WebSocket 连接失败')
        return that._doSendAsync(socket, message, ackId)
      })
    }

    return that._doSendAsync(socket, message, ackId)
  }

  /**
   * 实际发送并等待响应
   * @private
   */
  _doSendAsync(socket, message, ackId) {
    return new Promise((resolve, reject) => {
      let timeoutId = null
      let isHandlerRemoved = false

      const cleanup = () => {
        if (isHandlerRemoved) return
        isHandlerRemoved = true

        socket.removeEventListener('message', handler)
        if (timeoutId) {
          clearTimeout(timeoutId)
          timeoutId = null
        }
      }

      const handler = (e) => {
        const event = e
        const engineIoPacketType = event.data.slice(0, 1)
        if (engineIoPacketType === EngineIoPacketType.MESSAGE) {
          decodeSocketIoMessage(event.data.slice(1)).then((packet) => {
            const { id: ackIdResponse, data: response } = packet

            if (Array.isArray(response)) {
              if (
                response.length === 1 &&
                (ackId !== undefined ? ackId === ackIdResponse : true)
              ) {
                const data = response[0]
                if (data && data.code === 1000) {
                  cleanup()
                  resolve({ id: ackIdResponse, data: data.data })
                } else {
                  cleanup()
                  logger.error('ws response error:', data)
                  reject(data)
                }
              }
            }
          })
        }
      }

      socket.addEventListener('message', handler)
      this.send(message)

      // 30 秒超时
      timeoutId = setTimeout(() => {
        cleanup()
        reject(new Error('发送超时，请求未得到响应'))
      }, 30000)
    })
  }

  /**
   * 获取下一个 ACK ID
   * 1:1 对齐原版 getNextAckId
   */
  _getNextAckId() {
    this._ackCounter += 1
    return this._ackCounter
  }

  /**
   * 标准化 ACK payload（嵌入 ackId 到消息中）
   * 1:1 对齐原版 normalizeAckPayload
   */
  _normalizeAckPayload(message, ackId) {
    if (typeof message !== 'string') {
      return { ackId, payload: message }
    }

    const bracketIndex = message.indexOf('[')
    if (bracketIndex === -1) {
      return { ackId, payload: message }
    }

    const commaIndex = message.lastIndexOf(',', bracketIndex)
    const ackStartIndex = commaIndex === -1 ? 2 : commaIndex + 1
    const targetAckId = ackId !== undefined ? ackId : this._getNextAckId()
    const payload = `${message.slice(0, ackStartIndex)}${targetAckId}${message.slice(bracketIndex)}`

    return { ackId: targetAckId, payload }
  }

  /**
   * 通过 WebSocket 发送 API 请求并等待响应
   * 1:1 对齐原版 apiSend — ChatAPI 的核心发送方法
   * @param {string|ArrayBuffer|Blob} message 编码后的消息
   * @param {number} [ackId] ACK ID
   * @returns {Promise<{id: number, data: *}>}
   */
  apiSend(message, ackId) {
    const { ackId: normalizedAckId, payload } = this._normalizeAckPayload(message, ackId)

    if (!this.isConnected) {
      return Promise.race([
        this.connect(),
        new Promise((_, reject) => setTimeout(() => reject(new Error('websocket 连接超时')), 3000))
      ]).then(() => this._doApiSend(payload, normalizedAckId))
    }

    return this._doApiSend(payload, normalizedAckId)
  }

  /**
   * 实际 API 发送逻辑
   * @private
   */
  _doApiSend(payload, normalizedAckId) {
    return new Promise((resolve, reject) => {
      const socket = this.getWebSocket()
      let timeoutId = null
      let isHandlerRemoved = false

      const cleanup = () => {
        if (isHandlerRemoved) return
        isHandlerRemoved = true

        socket && socket.removeEventListener('message', handler)
        if (timeoutId) {
          clearTimeout(timeoutId)
          timeoutId = null
        }
      }

      const handler = (e) => {
        const event = e
        const engineIoPacketType = event.data.slice(0, 1)
        if (engineIoPacketType === EngineIoPacketType.MESSAGE) {
          decodeSocketIoMessage(event.data.slice(1)).then((packet) => {
            const { id: ackIdResponse, data: response } = packet

            if (normalizedAckId === undefined || ackIdResponse === normalizedAckId) {
              try {
                if (Array.isArray(response)) {
                  if (response[0] && response[0].code === 1000) {
                    cleanup()
                    resolve({
                      id: ackIdResponse,
                      data: response[0].data
                    })
                  } else {
                    cleanup()
                    logger.error('业务层错误', response)
                    reject(response[0].data)
                  }
                }
              } catch (error) {
                cleanup()
                reject(error)
              }
            }
          })
        }
      }

      socket && socket.addEventListener('message', handler)

      this.send(payload)

      timeoutId = setTimeout(() => {
        cleanup()
        reject(new Error('发送超时，请求未得到响应'))
      }, 3000)
    })
  }

  /**
   * 主动关闭连接
   * 1:1 对齐原版 close
   */
  close() {
    // 1. 停止心跳
    this._stopHeartbeat()

    // 2. 清理重连定时器
    if (this._reconnectTimer) {
      clearTimeout(this._reconnectTimer)
      this._reconnectTimer = null
    }

    // 3. 清理状态标识
    this._pendingReconnect = false
    this._connectingPromise = null

    // 4. 销毁监听器
    this._visibilityListener.destroy()
    this._networkListener.destroy()
    this._appActiveListener.destroy()

    // 5. 手动触发 close 事件
    if (this._socket) {
      const closeEvent = new CloseEvent('close', {
        code: 1000,
        reason: '主动关闭连接',
        wasClean: true
      })
      this.emit('close', closeEvent)
    }

    // 6. 移除事件处理器
    this._removeEventHandlers()

    // 7. 关闭 WebSocket 连接
    this._socket && this._socket.close()
    this._socket = null
  }

  /**
   * 获取 WebSocket 连接状态
   * 1:1 对齐原版 isConnected getter
   * @returns {boolean}
   */
  get isConnected() {
    return !!(this._socket && this._socket.readyState === WebSocketReadyState.OPEN)
  }

  /**
   * 获取原始 WebSocket 实例
   * 1:1 对齐原版 getWebSocket
   * @returns {WebSocket|null}
   */
  getWebSocket() {
    return this._socket
  }
}

// 创建单例
const chatWebSocket = new ChatWebSocket()

// 注册状态同步监听
chatWebSocket.on('open', () => {
  store.commit('SET_WS_READY_STATE', WebSocketReadyState.OPEN)
})

chatWebSocket.on('close', () => {
  store.commit('SET_WS_READY_STATE', WebSocketReadyState.CLOSED)
})

chatWebSocket.on('error', () => {
  store.commit('SET_WS_READY_STATE', WebSocketReadyState.CLOSED)
})

export default chatWebSocket
