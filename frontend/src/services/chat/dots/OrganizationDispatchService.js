/**
 * OrganizationDispatchService — 组织红点跨 tab 分发
 * 1:1 对齐原版 services/chat/dots/OrganizationDispatchService.ts (32行)
 *
 * 监听 BroadcastChannel 的 UPDATE_ORGANIZATION_DOT 事件
 * 当其他 tab 更新组织红点时，同步更新本 tab 的 OrganizationDotsStore
 */

import OrganizationDotsStore from '@/store/modules/organizationDots'
import { BroadcastChannelReceiver } from '@/broadcastChannel/index'

/** @type {string} 当前用户 magicId */
let currentMagicId = ''

/**
 * 设置当前用户 magicId（在登录成功后调用）
 * @param {string} magicId
 */
export function setOrganizationDispatchMagicId(magicId) {
  currentMagicId = magicId || ''
}

/**
 * 初始化跨 tab 监听
 * 在应用启动时调用一次
 */
export function initOrganizationDispatch() {
  BroadcastChannelReceiver.onUpdateOrganizationDot((data) => {
    const { magicId, organizationCode, count, seqId } = data || {}

    // 只有相同 magicId（同一用户）的 tab 才同步红点
    if (magicId === currentMagicId) {
      OrganizationDotsStore.setOrganizationDots(organizationCode, count)

      if (seqId) {
        OrganizationDotsStore.setOrganizationDotSeqId(organizationCode, seqId)
      }
    }
  })
}

export default {
  initOrganizationDispatch,
}
