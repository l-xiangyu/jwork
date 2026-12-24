/**
 * 底部「思考中…」加载条显示逻辑 — 对齐原版 LoadingMessage/index.tsx
 * (data.length === 1 || (showLoading && !isStreamLoading))，并补充工具执行阶段可见性
 */

function isRunningToolMessage(message) {
  if (!message || message.role !== 'tool') return false
  if (message.status === 'running' || message.status === 'processing') return true
  const tool = message.tool || {}
  return tool.status === 'running' || tool.status === 'processing'
}

/**
 * @param {object} params
 * @param {object[]} params.messages
 * @param {boolean} params.showLoading
 * @param {boolean} params.isStreaming
 */
export function shouldShowTopicStreamLoading({ messages, showLoading, isStreaming }) {
  const list = Array.isArray(messages) ? messages : []
  if (!list.length) return false

  if (list.length === 1 && list[0] && list[0].role === 'user') {
    return true
  }

  if (!showLoading) return false

  // 整轮仍在流式：哪怕上一条已是「已完成思考」，也必须持续提示「还在处理」
  // （典型：write_file 大 HTML 参数还在生成，工具事件尚未到达）
  if (isStreaming) return true

  if (list.some(isRunningToolMessage)) return true

  return false
}
