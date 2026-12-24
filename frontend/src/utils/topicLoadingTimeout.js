/**
 * 话题加载超时计时 — 对齐原版 LoadingMessage/index.tsx
 */
import {
  TOPIC_LOADING_WARN_SECONDS,
  TOPIC_LOADING_MAX_SECONDS,
} from '@/constants/topicLoadingTimeout'

/**
 * 从消息列表取最后一条带时间戳的消息，计算已耗时（秒）
 * @param {Array} messages
 * @param {number} [nowMs]
 * @returns {number}
 */
export function computeLoadingElapsedSeconds(messages, nowMs = Date.now()) {
  if (!messages || !messages.length) return 0

  let lastSendTime = 0
  for (let i = messages.length - 1; i >= 0; i--) {
    const msg = messages[i]
    if (msg && msg.send_time) {
      lastSendTime = msg.send_time
      break
    }
  }

  if (!lastSendTime) return 0

  const startMs = lastSendTime * 1000
  if (!Number.isFinite(startMs)) return 0

  const elapsed = Math.floor((nowMs - startMs) / 1000)
  return Number.isFinite(elapsed) ? Math.max(0, elapsed) : 0
}

/**
 * @param {number} elapsedSeconds
 * @param {object} [thresholds]
 * @param {number} [thresholds.warnSeconds]
 * @param {number} [thresholds.maxSeconds]
 */
export function resolveLoadingTimeoutState(
  elapsedSeconds,
  thresholds = {},
) {
  const warnSeconds = thresholds.warnSeconds != null
    ? thresholds.warnSeconds
    : TOPIC_LOADING_WARN_SECONDS
  const maxSeconds = thresholds.maxSeconds != null
    ? thresholds.maxSeconds
    : TOPIC_LOADING_MAX_SECONDS
  const safe = Math.max(0, Math.floor(elapsedSeconds || 0))

  return {
    elapsedSeconds: safe,
    showWarning: safe >= warnSeconds && safe < maxSeconds,
    isMaxTimedOut: safe >= maxSeconds,
    shouldHideLoading: safe >= maxSeconds,
  }
}
