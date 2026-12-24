/**
 * 页面可见性监听器
 * 1:1 对齐原版 apis/clients/chatWebSocket/VisibilityListener.ts
 * 负责监听页面可见性变化，并提供状态查询接口
 */
export class VisibilityListener {
  constructor() {
    this._isVisible = true
    this._initialized = false
    this._changeHandler = null
    this._onVisibleChangeCallback = null
  }

  /**
   * 初始化页面可见性监听
   */
  init() {
    if (this._initialized) return

    // SSR 环境检查
    if (typeof document === 'undefined') return

    this._isVisible = !document.hidden
    this._initialized = true

    this._changeHandler = () => {
      const wasVisible = this._isVisible
      this._isVisible = !document.hidden

      if (wasVisible !== this._isVisible && this._onVisibleChangeCallback) {
        this._onVisibleChangeCallback(this._isVisible)
      }
    }

    document.addEventListener('visibilitychange', this._changeHandler)
    console.log('[VisibilityListener] 页面可见性监听器已初始化')
  }

  /**
   * 设置可见性变化回调
   * @param {function(boolean): void} callback
   */
  onVisibleChange(callback) {
    this._onVisibleChangeCallback = callback
  }

  /**
   * 获取当前页面是否可见
   * @returns {boolean}
   */
  getIsVisible() {
    return this._isVisible
  }

  /**
   * 清理页面可见性监听器
   */
  destroy() {
    if (this._changeHandler && typeof document !== 'undefined') {
      document.removeEventListener('visibilitychange', this._changeHandler)
      this._changeHandler = null
    }
    this._initialized = false
  }
}
