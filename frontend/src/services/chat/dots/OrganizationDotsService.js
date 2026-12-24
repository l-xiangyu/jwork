/**
 * OrganizationDotsService — 组织新消息提示服务
 * 1:1 对齐原版 services/chat/dots/OrganizationDotsService.ts (109行)
 *
 * 核心逻辑：
 * - 通过 seqId 比较防止重复增加红点（消息 seqId 需大于存储的 seqId）
 * - 增加/减少组织红点数量
 * - 同步更新 localStorage 和 BroadcastChannel
 *
 * 使用方式：在用户登录后调用 OrganizationDotsService.setMagicId(magicId)
 */

import OrganizationDotsStore from '@/store/modules/organizationDots'
import OrganizationDotsDbService from './OrganizationDotsDbService'
import { bigNumCompare } from '@/utils/bigNumCompare'
import { BroadcastChannelSender } from '@/broadcastChannel/index'

class OrganizationDotsService {
  constructor() {
    /** @type {string} 当前用户 magicId（用于 BroadcastChannel 匹配） */
    this.magicId = ''
  }

  /**
   * 设置当前用户 magicId
   * @param {string} magicId
   */
  setMagicId(magicId) {
    this.magicId = magicId || ''
  }
  /**
   * 添加组织新消息提示
   * 对齐原版 addOrganizationDot(organizationCode, seqId, count)
   *
   * @param {string} organizationCode 组织编码
   * @param {string} seqId 消息序列号
   * @param {number} count 数量 (默认 1)
   */
  addOrganizationDot(organizationCode, seqId, count = 1) {
    console.log('添加组织新消息提示', organizationCode, seqId, count)

    // seqId 去重：如果新 seqId 不大于存储的 seqId，说明已经处理过，跳过
    if (
      bigNumCompare(
        OrganizationDotsStore.getOrganizationDotSeqId(organizationCode),
        seqId,
      ) >= 0
    ) {
      console.log(
        'addOrganizationDot: 消息已过期',
        OrganizationDotsStore.getOrganizationDotSeqId(organizationCode),
        seqId,
      )
      return
    }

    const newCount = OrganizationDotsStore.getOrganizationDots(organizationCode) + count

    OrganizationDotsStore.setOrganizationDots(organizationCode, newCount)
    OrganizationDotsStore.setOrganizationDotSeqId(organizationCode, seqId)

    // 跨 tab 同步
    BroadcastChannelSender.updateOrganizationDot({
      magicId: this.magicId,
      organizationCode,
      count: newCount,
      seqId,
    })

    // 异步持久化
    const timer = setTimeout(() => {
      OrganizationDotsDbService.setPersistenceData(OrganizationDotsStore.dotsRef)
      OrganizationDotsDbService.setDotSeqIdData(OrganizationDotsStore.dotSeqIdRef)
      clearTimeout(timer)
    }, 0)
  }

  /**
   * 减少组织新消息提示
   * 对齐原版 reduceOrganizationDot(organizationCode, count)
   *
   * @param {string} organizationCode 组织编码
   * @param {number} count 数量 (默认 1)
   */
  reduceOrganizationDot(organizationCode, count = 1) {
    const newCount = Math.max(
      OrganizationDotsStore.getOrganizationDots(organizationCode) - count,
      0,
    )
    OrganizationDotsStore.setOrganizationDots(organizationCode, newCount)

    BroadcastChannelSender.updateOrganizationDot({
      magicId: this.magicId,
      organizationCode,
      count: newCount,
    })

    setTimeout(() => {
      OrganizationDotsDbService.setPersistenceData(OrganizationDotsStore.dotsRef)
    }, 0)
  }

  /**
   * 获取组织新消息提示
   * @param {string} organizationCode 组织编码
   * @returns {number} 新消息数量
   */
  getOrganizationDot(organizationCode) {
    return OrganizationDotsStore.getOrganizationDots(organizationCode)
  }

  /**
   * 获取组织新消息提示序列号
   * @param {string} organizationCode 组织编码
   * @returns {string} seqId
   */
  getOrganizationDotSeqId(organizationCode) {
    return OrganizationDotsStore.getOrganizationDotSeqId(organizationCode)
  }

  /**
   * 清除组织新消息提示
   * @param {string} organizationCode 组织编码
   */
  clearOrganizationDot(organizationCode) {
    OrganizationDotsStore.clearOrganizationDots(organizationCode)
    OrganizationDotsDbService.setPersistenceData(OrganizationDotsStore.dotsRef)
  }

  /**
   * 清除所有组织新消息提示
   */
  clearAllOrganizationDots() {
    OrganizationDotsStore.clearAllOrganizationDots()
    OrganizationDotsDbService.setPersistenceData(OrganizationDotsStore.dotsRef)
  }
}

export default new OrganizationDotsService()
