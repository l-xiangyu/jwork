/**
 * 聊天文件业务服务 — 工作区文件按 id 预览（D19），不再走旧 IM download-urls。
 */

import chatDb from '@/database/chat'
import { workspaceFileUrl } from '@/services/file/WorkspaceFileApi'

/**
 * @typedef {Object} FileCacheData
 * @property {string} file_id
 * @property {string} message_id
 * @property {string} url
 * @property {number} expires
 * @property {string} [download_name]
 */

class ChatFileService {
  constructor() {
    /** @type {Map<string, FileCacheData>} */
    this.fileInfoCache = new Map()
  }

  init() {
    const table = chatDb && chatDb.getFileUrlsTable()
    if (table) {
      table.toArray().then((res) => {
        res.forEach((item) => {
          this.fileInfoCache.set(item.file_id, item)
        })
      }).catch((err) => {
        console.warn('[ChatFileService] Failed to load file URLs from DB:', err)
      })
    }
  }

  getFileInfoCache(fileId) {
    if (!fileId) return undefined
    return this.fileInfoCache.get(fileId)
  }

  cacheFileUrl(fileInfo) {
    this.fileInfoCache.set(fileInfo.file_id, fileInfo)
    const table = chatDb && chatDb.getFileUrlsTable()
    if (table) {
      table.put(fileInfo)
    }
  }

  checkFileExpired(fileId, expiredTime) {
    if (expiredTime === undefined) {
      expiredTime = 30 * 60 * 1000
    }
    const fileInfo = this.fileInfoCache.get(fileId)
    if (!fileInfo) return true
    return fileInfo.expires * 1000 < Date.now() + expiredTime
  }

  /**
   * 按工作区文件 id 解析预览 URL（/api/files/{id}）。
   * @param {Array<{ file_id: string, message_id: string }>} [datas]
   */
  async fetchFileUrl(datas) {
    if (!datas || !datas.length) return {}

    const result = {}
    const expires = Math.floor(Date.now() / 1000) + 86400
    for (const item of datas) {
      if (!item || !item.file_id) continue
      const cached = this.fileInfoCache.get(item.file_id)
      if (cached && !this.checkFileExpired(item.file_id)) {
        result[item.file_id] = cached
        continue
      }
      const info = {
        file_id: item.file_id,
        message_id: item.message_id || '',
        url: workspaceFileUrl(item.file_id),
        expires,
      }
      this.cacheFileUrl(info)
      result[item.file_id] = info
    }
    return result
  }
}

export default new ChatFileService()
