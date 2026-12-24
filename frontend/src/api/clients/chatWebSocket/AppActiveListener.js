/**
 * App 活跃状态监听器
 * 1:1 对齐原版 apis/clients/chatWebSocket/AppActiveListener.ts
 *
 * 原版用于监听原生 App 的前后台切换。在纯 Web 环境中，
 * 页面可见性已由 VisibilityListener 覆盖，本监听器作为
 * 扩展预留，当前默认始终返回 active=true。
 */
export class AppActiveListener {
  constructor() {
    this._isActive = true
    this._initialized = false
    this._onActiveChangeCallback = null
  }

  /**
   * 初始化 App 活跃状态监听
   * Web 环境下无需原生桥接，始终标记为已初始化
   */
  init() {
    if (this._initialized) return
    this._isActive = true
    this._initialized = true
    console.log('[AppActiveListener] App 活跃状态监听器已初始化 (Web 模式)')
  }

  /**
   * 设置活跃状态变化回调
   * @param {function(boolean): void} callback
   */
  onActiveChange(callback) {
    this._onActiveChangeCallback = callback
  }

  /**
   * 获取当前 App 是否活跃
   * @returns {boolean}
   */
  getIsActive() {
    return this._isActive
  }

  /**
   * 清理 App 活跃状态监听器
   */
  destroy() {
    this._onActiveChangeCallback = null
    this._initialized = false
  }
}
