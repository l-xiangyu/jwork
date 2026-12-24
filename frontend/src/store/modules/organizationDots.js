/**
 * OrganizationDotsStore — 组织级红点状态管理
 * 1:1 对齐原版 stores/chatNew/dots/OrganizationDotsStore.ts (87行)
 *
 * 使用 Vue reactive 替代原版 MobX makeAutoObservable
 * 管理所有组织的未读红点数量和最后更新的 seqId
 */

/**
 * @typedef {{ dots: Record<string, number>, dotSeqId: Record<string, string> }} DotsState
 */

// Vue 2 不支持 reactive，使用普通对象。
// 本 store 的方法直接操作 state 属性，无需响应式代理。
const state = {
  /** 组织红点数量 { [organizationCode]: number } */
  dots: {},
  /** 组织红点序列号 { [organizationCode]: seqId } */
  dotSeqId: {},
}

export default {
  // ============ 读取 ============

  /**
   * 获取组织红点
   * @param {string} organizationCode 组织编码
   * @returns {number} 红点数量
   */
  getOrganizationDots(organizationCode) {
    return state.dots[organizationCode] || 0
  },

  /**
   * 获取组织红点 seqId
   * @param {string} organizationCode 组织编码
   * @returns {string} seqId
   */
  getOrganizationDotSeqId(organizationCode) {
    return state.dotSeqId[organizationCode] || ''
  },

  /**
   * 获取所有红点数据（快照）
   * @returns {{ dots: Record<string, number>, dotSeqId: Record<string, string> }}
   */
  getSnapshot() {
    return {
      dots: { ...state.dots },
      dotSeqId: { ...state.dotSeqId },
    }
  },

  // ============ 写入 ============

  /**
   * 重置（从持久化数据恢复）
   * @param {Record<string, number>} data 红点数据
   * @param {Record<string, string>} seqId seqId 数据
   */
  reset(data, seqId) {
    state.dots = data || {}
    state.dotSeqId = seqId || {}
  },

  /**
   * 设置组织红点
   * @param {string} organizationCode 组织编码
   * @param {number} dots 红点数量
   */
  setOrganizationDots(organizationCode, dots) {
    console.log('setOrganizationDots ====> ', organizationCode, dots)
    state.dots[organizationCode] = dots
  },

  /**
   * 清除组织红点
   * @param {string} organizationCode 组织编码
   */
  clearOrganizationDots(organizationCode) {
    delete state.dots[organizationCode]
  },

  /**
   * 清除所有组织红点
   */
  clearAllOrganizationDots() {
    state.dots = {}
  },

  /**
   * 设置组织红点 seqId
   * @param {string} organizationCode 组织编码
   * @param {string} seqId seqId
   */
  setOrganizationDotSeqId(organizationCode, seqId) {
    state.dotSeqId[organizationCode] = seqId
  },

  /**
   * 清除组织红点 seqId
   * @param {string} organizationCode 组织编码
   */
  clearOrganizationDotSeqId(organizationCode) {
    delete state.dotSeqId[organizationCode]
  },

  /**
   * 清除所有组织红点 seqId
   */
  clearAllOrganizationDotSeqId() {
    state.dotSeqId = {}
  },

  // ============ 响应式引用（供 computed/watch 使用） ============

  /** @type {import('vue').Ref<Record<string, number>>} */
  get dotsRef() {
    return state.dots
  },

  /** @type {import('vue').Ref<Record<string, string>>} */
  get dotSeqIdRef() {
    return state.dotSeqId
  },
}
