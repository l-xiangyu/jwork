/**
 * 发布订阅基础实现
 * 1:1 对齐原版 utils/eventBus/index.ts
 */
class EventBus {
  constructor() {
    this._eventMap = {}
  }

  /**
   * 注册事件监听
   * @param {string} event 事件名
   * @param {Function} callback 回调
   */
  on(event, callback) {
    this._eventMap[event] = this._eventMap[event] || []
    this._eventMap[event].push(callback)
  }

  /**
   * 取消事件监听
   * @param {string} event 事件名
   * @param {Function} callback 回调引用
   */
  off(event, callback) {
    this._eventMap[event] = this._eventMap[event] || []
    this._eventMap[event] = this._eventMap[event].filter(cb => cb !== callback)
  }

  /**
   * 触发事件
   * @param {string} event 事件名
   * @param {*} data 事件数据
   */
  emit(event, data) {
    this._eventMap[event] = this._eventMap[event] || []
    this._eventMap[event].forEach(cb => cb(data))
  }
}

export default EventBus
