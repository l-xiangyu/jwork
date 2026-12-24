/**
 * 网络状态监听器
 * 1:1 对齐原版 apis/clients/chatWebSocket/NetworkListener.ts
 * 负责监听网络状态变化，并提供状态查询接口
 */
export class NetworkListener {
  constructor() {
    this._isOnline = true
    this._initialized = false
    this._onlineHandler = null
    this._offlineHandler = null
    this._onOnlineChangeCallback = null
  }

  /**
   * 初始化网络状态监听
   */
  init() {
    if (this._initialized) return

    // 浏览器环境检查
    if (typeof window === 'undefined' || typeof navigator === 'undefined') return

    this._isOnline = navigator.onLine
    this._initialized = true

    this._onlineHandler = () => {
      const wasOffline = !this._isOnline
      this._isOnline = true

      if (wasOffline && this._onOnlineChangeCallback) {
        this._onOnlineChangeCallback(true)
      }
    }

    this._offlineHandler = () => {
      this._isOnline = false
      if (this._onOnlineChangeCallback) {
        this._onOnlineChangeCallback(false)
      }
    }

    window.addEventListener('online', this._onlineHandler)
    window.addEventListener('offline', this._offlineHandler)
    console.log('[NetworkListener] 网络状态监听器已初始化')
  }

  /**
   * 设置网络状态变化回调
   * @param {function(boolean): void} callback
   */
  onOnlineChange(callback) {
    this._onOnlineChangeCallback = callback
  }

  /**
   * 获取当前网络是否在线
   * @returns {boolean}
   */
  getIsOnline() {
    return this._isOnline
  }

  /**
   * 清理网络状态监听器
   */
  destroy() {
    if (typeof window === 'undefined') return

    if (this._onlineHandler) {
      window.removeEventListener('online', this._onlineHandler)
      this._onlineHandler = null
    }

    if (this._offlineHandler) {
      window.removeEventListener('offline', this._offlineHandler)
      this._offlineHandler = null
    }

    this._initialized = false
  }
}
