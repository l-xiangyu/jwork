/**
 * 项目消息历史 API — POST /api/projects/{projectId}/messages（D20，无话题）
 */

import { readFetchJson, apiFetch } from '@/utils/ajaxResult'
import { normalizeToolShape } from '@/utils/topicToolMessage'

/**
 * 后端扁平消息 → 前端列表消息形态。
 * @param {object} m
 */
export function mapProjectMessageToUi(m) {
  if (!m || typeof m !== 'object') return m
  if (m.role && m.app_message_id && !m.projectId && !m.reasoningContent) {
    return m
  }
  const payload = m.payload && typeof m.payload === 'object' ? m.payload : {}
  const id = m.id || m.app_message_id || ''
  const status = m.status || ''
  // 落库 tool 常为 {name,callId,args,result}，归一成卡片可用的 detail 形态
  const rawTool = m.tool || payload.tool || null
  const tool = rawTool ? normalizeToolShape(rawTool, status) : null
  return {
    id,
    app_message_id: id,
    seq_id: m.seq != null ? String(m.seq) : m.seq_id || '',
    project_id: m.projectId || m.project_id || '',
    role: m.role || 'user',
    content: m.content != null ? m.content : '',
    reasoning_content: m.reasoningContent || m.reasoning_content || '',
    status,
    turn_id: m.turnId || m.turn_id || '',
    correlation_id: m.correlation_id || payload.correlation_id || '',
    tool,
    kind: m.kind || payload.kind || null,
    payload: Object.keys(payload).length ? payload : null,
    attachments: m.attachments || payload.attachments || null,
    extra: m.extra || payload.extra || null,
    rich_text: m.rich_text || payload.rich_text || null,
    type: m.type || payload.type || null,
    model_id: m.model_id || payload.model || payload.model_id || null,
    model_name: m.model_name || payload.model_name || null,
    create_time: m.createTime || m.create_time || null,
    update_time: m.updateTime || m.update_time || null,
  }
}

/**
 * 拉取项目历史消息。
 * @param {string} projectId 业务项目 ID
 * @param {{ limit?: number, order?: string, page_token?: string }} params
 * @returns {Promise<{ items: object[], page_token: string, messages: object[] }>}
 */
export async function fetchConversationMessages(projectId, params = {}) {
  if (!projectId) {
    throw new Error('projectId 不能为空')
  }
  const res = await apiFetch(
    '/api/projects/' + encodeURIComponent(projectId) + '/messages',
    {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        limit: params.limit != null ? params.limit : 100,
        order: params.order || 'desc',
        page_token: params.page_token || '',
      }),
    },
  )
  const data = await readFetchJson(res, 'messages queries failed')
  const rawList = (data && (data.messages || data.items)) || []
  const items = Array.isArray(rawList) ? rawList.map(mapProjectMessageToUi) : []
  const pageToken = (data && data.page_token) || ''
  return {
    messages: items,
    items,
    page_token: pageToken,
  }
}
