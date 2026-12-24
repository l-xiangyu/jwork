/**
 * 组织红点 localStorage 持久化服务
 * 1:1 对齐原版 services/chat/dots/OrganizationDotsDbService.ts (69行)
 *
 * 在用户切换组织或首次加载时恢复红点数据
 * 使用显式 init(magicId) 替代原版 MobX observe 自动监听
 */

import { platformKey } from '@/utils/storage'
import OrganizationDotsStore from '@/store/modules/organizationDots'

class OrganizationDotsDbService {
  constructor() {
    /** @type {string|undefined} */
    this.magicId = undefined
  }

  // ============ 存储 key 计算 ============

  /**
   * 红点 seqId key
   * 格式: magic_{env}/organization_dots_seqid/{magicId}
   */
  get dotSeqIdKey() {
    return platformKey(`organization_dots_seqid/${this.magicId}`)
  }

  /**
   * 红点数据 key
   * 格式: magic_{env}/organization_dots/{magicId}
   */
  get persistenceKey() {
    return platformKey(`organization_dots/${this.magicId}`)
  }

  // ============ 初始化 ============

  /**
   * 初始化（原版通过 MobX observe 自动触发，我们改为显式调用）
   * 设置 magicId 并从 localStorage 恢复数据到 Store
   *
   * @param {string} magicId 用户 magicId
   */
  init(magicId) {
    if (!magicId) return
    this.magicId = magicId

    // 从 localStorage 加载并重置 Store
    const dots = this.getPersistenceData()
    const seqIds = this.getDotSeqIdData()
    OrganizationDotsStore.reset(dots, seqIds)
  }

  // ============ 持久化数据 ============

  /**
   * 获取红点持久化数据
   * @returns {Record<string, number>}
   */
  getPersistenceData() {
    try {
      const data = localStorage.getItem(this.persistenceKey)
      return data ? JSON.parse(data) : {}
    } catch (e) {
      return {}
    }
  }

  /**
   * 设置红点持久化数据
   * @param {Record<string, number>} data
   */
  setPersistenceData(data) {
    try {
      localStorage.setItem(this.persistenceKey, JSON.stringify(data))
    } catch (e) {
      console.warn('OrganizationDotsDbService: setPersistenceData failed', e)
    }
  }

  // ============ seqId 数据 ============

  /**
   * 获取最后更新红点的 seqId 数据
   * @returns {Record<string, string>}
   */
  getDotSeqIdData() {
    try {
      const data = localStorage.getItem(this.dotSeqIdKey)
      return data ? JSON.parse(data) : {}
    } catch (e) {
      return {}
    }
  }

  /**
   * 设置最后更新红点的 seqId 数据
   * @param {Record<string, string>} data
   */
  setDotSeqIdData(data) {
    try {
      localStorage.setItem(this.dotSeqIdKey, JSON.stringify(data))
    } catch (e) {
      console.warn('OrganizationDotsDbService: setDotSeqIdData failed', e)
    }
  }
}

export default new OrganizationDotsDbService()
