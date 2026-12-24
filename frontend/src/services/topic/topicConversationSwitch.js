/**
 * 对话切换辅助 — 会话快照与路由解析（D20：仅 project_id）
 */
import { buildProjectRoute } from '@/services/chat/home/HomeSendService'

export function captureTopicPageSnapshot(vm) {
  if (!vm) return createTopicPageSnapshotFromState({})
  return createTopicPageSnapshotFromState({
    messages: vm.messages,
    isSending: vm.isSending,
    isStreamActive: vm.isStreamActive,
    showMessageLoading: vm.showMessageLoading,
    historyPageToken: vm.historyPageToken,
    hasMoreHistory: vm.hasMoreHistory,
    isTopicMessagesReady: vm.isTopicMessagesReady,
  })
}

export function createTopicPageSnapshotFromState(state) {
  return {
    messages: Array.isArray(state.messages) ? state.messages.slice() : [],
    isSending: !!state.isSending,
    isStreamActive: !!state.isStreamActive,
    showMessageLoading: !!state.showMessageLoading,
    historyPageToken: state.historyPageToken || '',
    hasMoreHistory: !!state.hasMoreHistory,
    isTopicMessagesReady: !!state.isTopicMessagesReady,
  }
}

/**
 * @param {object} vm
 * @param {object|null} snapshot
 * @returns {boolean}
 */
export function applyTopicPageSnapshot(vm, snapshot) {
  if (!vm || !snapshot) return false
  vm.messages = Array.isArray(snapshot.messages) ? snapshot.messages.slice() : []
  vm.isSending = !!snapshot.isSending
  vm.isStreamActive = !!snapshot.isStreamActive
  vm.showMessageLoading = !!snapshot.showMessageLoading
  vm.historyPageToken = snapshot.historyPageToken || ''
  vm.hasMoreHistory = !!snapshot.hasMoreHistory
  vm.isTopicMessagesReady = !!snapshot.isTopicMessagesReady
  return true
}

/**
 * D20：兼容旧调用；返回 projectId 充当 session key。
 */
export function resolveTopicIdForProject({ projectId }) {
  return projectId || ''
}

/**
 * @param {{ projectId: string }} params
 * @returns {string}
 */
export function buildProjectConversationRoute({ projectId }) {
  return buildProjectRoute(projectId)
}

/**
 * 后台 SSE 更新时：仅当仍是发送目标会话才写入当前页面
 * @param {string} sendSessionKey
 * @param {string} currentSessionKey
 */
export function shouldApplyLiveTopicUpdate(sendSessionKey, currentSessionKey) {
  return !!sendSessionKey && sendSessionKey === currentSessionKey
}
