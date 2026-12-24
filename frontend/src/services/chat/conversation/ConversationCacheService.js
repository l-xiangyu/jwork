import { platformKey, wrapperVersion, unwrapperVersion } from '@/utils/storage'

/**
 * 对话 localStorage 缓存服务
 * 对应原版 services/chat/conversation/ConversationCacheService.ts
 *
 * 缓存侧边栏对话分组数据到 localStorage，版本化实现向后兼容
 */
class ConversationCacheService {
  static version = 0

  /**
   * 获取侧边栏缓存 key
   * @param {string} magicId
   * @param {string} organizationCode
   * @returns {string}
   */
  static getConversationSiderbarGroupsKey(magicId, organizationCode) {
    return platformKey(`conversation_siderbar/${magicId}/${organizationCode}`)
  }

  /**
   * 缓存侧边栏会话组
   * @param {string|undefined} magicId
   * @param {string|undefined} organizationCode
   * @param {Record<string, string[]>} conversationSiderbarGroups
   */
  static cacheConversationSiderbarGroups(magicId, organizationCode, conversationSiderbarGroups) {
    if (typeof requestIdleCallback !== 'undefined') {
      requestIdleCallback(() => {
        if (!magicId || !organizationCode) return
        const key = ConversationCacheService.getConversationSiderbarGroupsKey(
          magicId,
          organizationCode
        )
        const value = JSON.stringify(
          wrapperVersion(conversationSiderbarGroups, ConversationCacheService.version)
        )
        try {
          localStorage.setItem(key, value)
        } catch (e) {
          console.warn('cacheConversationSiderbarGroups failed:', e)
        }
      })
    } else {
      // Fallback for environments without requestIdleCallback
      setTimeout(() => {
        if (!magicId || !organizationCode) return
        const key = ConversationCacheService.getConversationSiderbarGroupsKey(
          magicId,
          organizationCode
        )
        const value = JSON.stringify(
          wrapperVersion(conversationSiderbarGroups, ConversationCacheService.version)
        )
        try {
          localStorage.setItem(key, value)
        } catch (e) {
          console.warn('cacheConversationSiderbarGroups failed:', e)
        }
      }, 0)
    }
  }

  /**
   * 获取缓存的侧边栏会话组
   * @param {string} magicId
   * @param {string} organizationCode
   * @returns {Record<string, string[]>|undefined}
   */
  static getCacheConversationSiderbarGroups(magicId, organizationCode) {
    if (!magicId || !organizationCode) return undefined
    const key = ConversationCacheService.getConversationSiderbarGroupsKey(
      magicId,
      organizationCode
    )
    try {
      const value = localStorage.getItem(key)
      return value ? unwrapperVersion(JSON.parse(value)) : undefined
    } catch (e) {
      console.warn('getCacheConversationSiderbarGroups failed:', e)
      return undefined
    }
  }
}

export default ConversationCacheService
