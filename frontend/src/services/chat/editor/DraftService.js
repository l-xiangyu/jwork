/**
 * DraftService — 草稿持久化服务
 * 1:1 对齐原版 services/chat/editor/DraftService.ts
 *
 * 使用 IndexedDB (Dexie) 持久化编辑器草稿
 * draftMap: key = `${conversationId}-${topicId}`
 */

import chatDb from '@/database/chat'
import store from '@/store'

function cloneDeep(obj) {
  return JSON.parse(JSON.stringify(obj))
}

class DraftService {
  constructor() {
    /** @type {number|null} 持久化草稿的定时器ID */
    this.persistDraftTimer = null
  }

  /**
   * 初始化草稿（从 IndexedDB 加载到 store）
   */
  initDrafts() {
    const table = chatDb.getEditorDraftTable()
    if (!table) return Promise.resolve()

    return table.toArray().then((drafts) => {
      store.dispatch('editorDraft/initDrafts', drafts)
    })
  }

  /**
   * 写入草稿
   * @param {string} conversationId
   * @param {string} topicId
   * @param {Object} draft - { content, files }
   */
  writeDraft(conversationId, topicId, draft) {
    store.dispatch('editorDraft/setDraft', { conversationId, topicId, draft })
    this.persistDraft(conversationId, topicId, draft)
  }

  /**
   * 删除草稿
   * @param {string} conversationId
   * @param {string} topicId
   */
  deleteDraft(conversationId, topicId) {
    store.dispatch('editorDraft/deleteDraft', { conversationId, topicId })
    this.persistDraft(conversationId, topicId, undefined)
  }

  /**
   * 持久化草稿到 IndexedDB
   * @param {string} conversationId
   * @param {string} topicId
   * @param {Object|undefined} draft - undefined 表示删除
   */
  persistDraft(conversationId, topicId, draft) {
    if (this.persistDraftTimer) {
      clearTimeout(this.persistDraftTimer)
    }

    this.persistDraftTimer = setTimeout(() => {
      const table = chatDb.getEditorDraftTable()
      if (!table) return

      const key = `${conversationId}-${topicId}`

      if (!draft) {
        table.delete(key).catch((error) => {
          console.error('删除草稿失败', error)
        })
        return
      }

      // 深拷贝并清理文件数据中的 error/cancel 字段
      const draftWithInfo = cloneDeep({
        key,
        topic_id: topicId,
        conversation_id: conversationId,
        content: draft.content,
        files: (draft.files || []).map((item) => {
          const { error, cancel, ...rest } = item
          return rest
        }),
      })

      table.put(draftWithInfo).catch((error) => {
        console.error('持久化草稿失败', error, draftWithInfo)
      })

      this.persistDraftTimer = null
    }, 0) // Using setTimeout with 0 instead of requestIdleCallback for better cross-browser support
  }

  /**
   * 检查草稿是否存在
   * @param {string} conversationId
   * @param {string} topicId
   * @returns {boolean}
   */
  hasDraft(conversationId, topicId) {
    return store.getters['editorDraft/hasDraft'](conversationId, topicId)
  }

  /**
   * 获取草稿
   * @param {string} conversationId
   * @param {string} topicId
   * @returns {Object|undefined}
   */
  getDraft(conversationId, topicId) {
    return store.getters['editorDraft/getDraft'](conversationId, topicId)
  }
}

export default new DraftService()
