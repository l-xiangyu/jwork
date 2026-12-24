/**
 * FileApi — 聊天附件暂存 API（D26）
 *
 * request.js 的 baseURL 已是 `/api`，此处路径不要再写 `/api` 前缀。
 * AjaxResult 由 request 拦截器统一解包。
 */

import request from '@/api/request'
import { unwrapAjaxList } from '@/utils/ajaxResult'

export const FileApi = {
  /**
   * 报告文件上传完成（暂存元数据确认，返回 file_id / file_key 列表）
   * @param {Array<{file_extension: string, file_key: string, file_size: number, file_name: string}>} files
   * @returns {Promise<Array<{file_id: string, file_key: string, ...}>>}
   */
  reportFileUploads(files) {
    return request.post('/v1/file/report-uploads', { files }).then(unwrapAjaxList)
  },
}
