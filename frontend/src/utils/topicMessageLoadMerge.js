/**
 * 话题消息加载与发送中的合并策略 — 避免 API 空列表覆盖乐观插入的用户消息
 */

export function isTopicSendInFlight({ isSending, isStreamActive, showMessageLoading }) {
  return !!(isSending || isStreamActive || showMessageLoading)
}

/**
 * 发送/流式进行中时，若远端仍为空而本地已有消息，保留本地
 * @param {{ inFlight: boolean, localMessages: object[], remoteMessages: object[] }} params
 */
export function shouldPreserveLocalMessagesOnFetch({ inFlight, localMessages, remoteMessages }) {
  if (!inFlight) return false
  const local = localMessages || []
  const remote = remoteMessages || []
  if (!local.length) return false
  if (!remote.length) return true
  return local.length > remote.length
}

/**
 * @param {object[]} localMessages
 * @param {object[]} remoteMessages
 * @param {boolean} inFlight
 */
export function mergeTopicMessagesAfterFetch(localMessages, remoteMessages, inFlight) {
  const local = Array.isArray(localMessages) ? localMessages : []
  const remote = Array.isArray(remoteMessages) ? remoteMessages : []
  if (shouldPreserveLocalMessagesOnFetch({ inFlight, localMessages: local, remoteMessages: remote })) {
    return local
  }
  return remote
}
