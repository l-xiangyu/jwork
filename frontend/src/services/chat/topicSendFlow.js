/**
 * 话题页发送流程编排 — 对齐 README 3.3 发送消息操作流程
 */

import {
  SEND_SCROLL_DELAY_MS,
  TASK_COMPLETE_QUEUE_DELAY_MS,
  PROJECT_REFRESH_DELAY_MS,
  TOPIC_STATUS,
} from '@/constants/topicSendFlow'

/**
 * @param {() => void} scrollFn
 * @param {number} [delay]
 * @returns {number}
 */
export function scheduleScrollAfterSend(scrollFn, delay = SEND_SCROLL_DELAY_MS) {
  if (typeof scrollFn !== 'function') return 0
  return window.setTimeout(() => {
    scrollFn()
  }, delay)
}

/**
 * @param {import('vuex').Store} store
 * @param {string} topicId
 */
export function markTopicRunning(store, topicId) {
  if (!store || !topicId) return
  store.dispatch('topic/updateTopic', {
    topicId,
    updates: { task_status: TOPIC_STATUS.RUNNING, status: TOPIC_STATUS.RUNNING },
  })
}

/**
 * @param {import('vuex').Store} store
 * @param {string} topicId
 * @param {string} [status]
 */
export function markTopicFinished(store, topicId, status = TOPIC_STATUS.WAITING) {
  if (!store || !topicId) return
  store.dispatch('topic/updateTopic', {
    topicId,
    updates: { task_status: status, status },
  })
}

/**
 * @param {object} params
 * @param {import('vuex').Store} params.store
 * @param {string} params.projectId
 * @param {string} [params.workspaceId]
 * @param {number} [params.delay]
 * @returns {number}
 */
export function scheduleDelayedProjectRefresh({
  store,
  projectId,
  workspaceId,
  delay = PROJECT_REFRESH_DELAY_MS,
}) {
  if (!store || !projectId) return 0

  return window.setTimeout(() => {
    store.dispatch('conversation/updateConversationStatus', {
      conversationId: projectId,
      status: 'normal',
    })

    store.dispatch('workspace/pollGlobalConfig').catch(() => {})
  }, delay)
}

/**
 * @param {() => void} callback
 * @param {number} [delay]
 * @returns {number}
 */
export function scheduleProcessNextQueue(callback, delay = TASK_COMPLETE_QUEUE_DELAY_MS) {
  if (typeof callback !== 'function') return 0
  return window.setTimeout(() => {
    callback()
  }, delay)
}

/**
 * 判断话题是否处于运行中（含流式阶段）
 * @param {object} params
 */
export function isTopicTaskRunning({
  topicStatus,
  isStreamActive = false,
  showMessageLoading = false,
  isSending = false,
}) {
  const status = topicStatus || TOPIC_STATUS.WAITING
  if (status === TOPIC_STATUS.RUNNING || status === TOPIC_STATUS.PROCESSING) return true
  return !!(isStreamActive || showMessageLoading || isSending)
}

export default {
  scheduleScrollAfterSend,
  markTopicRunning,
  markTopicFinished,
  scheduleDelayedProjectRefresh,
  scheduleProcessNextQueue,
  isTopicTaskRunning,
}
