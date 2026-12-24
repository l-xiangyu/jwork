/**
 * 消息轮次分组 + 时间线工具合并
 */

import {
  getNarrationDisplayText,
  isNarrationMessage,
  isReasoningSegmentMessage,
  isSuppressedNarrationMessage,
} from '@/utils/assistantMessage'
import { isBulkyProgressText } from '@/utils/topicNarrationVisibility'
import { getTimelineCollapseMeta } from '@/utils/topicToolIconConfig'
import { isToolRoleMessage } from '@/utils/topicToolMessage'

export function isUserRoleMessage(node) {
  if (!node) return false
  return node.role !== 'assistant' && node.role !== 'tool'
}

export function getMessageNodeKey(node) {
  if (!node) return ''
  return node.app_message_id || node.id || ''
}

function toolNameOf(message) {
  return (message && message.tool && message.tool.name) || ''
}

function toolCallKey(message) {
  const tool = message && message.tool
  if (!tool) return getMessageNodeKey(message)
  return tool.callId
    || tool.call_id
    || (tool.detail && (tool.detail.callId || tool.detail.call_id))
    || tool.id
    || getMessageNodeKey(message)
}

function isToolRowLoading(message) {
  const status = (message && message.tool && message.tool.status) || (message && message.status) || ''
  return status === 'running' || status === 'processing'
}

export function buildMessageTurnGroups(messages) {
  const list = Array.isArray(messages) ? messages : []
  const groups = []
  const messageKeys = []
  let leadingGroup = null
  let currentTurnGroup = null

  list.forEach((node, index) => {
    const item = { node, index }
    const nodeKey = getMessageNodeKey(node) || `${node.role || 'message'}-${index}`
    const stableKey = getMessageNodeKey(node)
    if (stableKey) messageKeys.push(stableKey)

    if (isUserRoleMessage(node)) {
      currentTurnGroup = {
        key: `turn-${nodeKey}`,
        stickyItem: item,
        items: [item],
      }
      groups.push(currentTurnGroup)
      return
    }

    if (currentTurnGroup) {
      currentTurnGroup.items.push(item)
      return
    }

    if (!leadingGroup) {
      leadingGroup = { key: 'leading-messages', stickyItem: null, items: [] }
      groups.push(leadingGroup)
    }
    leadingGroup.items.push(item)
  })

  return { messageKeys, messageTurnGroups: groups }
}

const VISIBLE_TOOL_STATUSES = new Set([
  'running', 'processing', 'finished', 'completed', 'error', 'suspended', 'failed',
])

export function shouldRenderToolMessageRow(message) {
  if (!isToolRoleMessage(message)) return true
  const toolName = message.tool && message.tool.name
  if (toolName === 'run_sdk_snippet') return false
  const toolStatus = message.tool && message.tool.status
  const msgStatus = message.status
  if (toolStatus && VISIBLE_TOOL_STATUSES.has(String(toolStatus))) return true
  if (msgStatus && VISIBLE_TOOL_STATUSES.has(String(msgStatus))) return true
  return false
}

export function resolveMessageTurnRowClass(message) {
  if (isUserRoleMessage(message)) return 'message-turn-row is-user'
  if (isToolRoleMessage(message)) return 'message-turn-row is-tool'
  return 'message-turn-row is-assistant'
}

/**
 * 过滤人话：
 * - 短进度（「数据已获取，接下来…」）保留
 * - 超长 / HTML 复述且后面跟工具 → 隐藏（写入提示改由工具卡）
 * - narration_suppressed 一律隐藏
 */
export function filterToolPairedNarrations(items) {
  const list = Array.isArray(items) ? items : []
  return list.filter((entry, idx) => {
    const node = entry && entry.node
    if (!node) return false
    if (isSuppressedNarrationMessage(node)) return false
    if (!isNarrationMessage(node)) return true
    if (!isBulkyProgressText(getNarrationDisplayText(node))) return true
    for (let j = idx + 1; j < list.length; j += 1) {
      const next = list[j] && list[j].node
      if (!next) continue
      if (isUserRoleMessage(next)) return true
      if (isNarrationMessage(next) || isReasoningSegmentMessage(next) || isSuppressedNarrationMessage(next)) {
        continue
      }
      if (isToolRoleMessage(next)) return false
      return true
    }
    return true
  })
}

/**
 * 连续可合并工具（同 groupKey）收成一条状态提示。
 */
export function collapsePlatformRefetchItems(items) {
  const list = Array.isArray(items) ? items : []
  const out = []
  let i = 0
  while (i < list.length) {
    const entry = list[i]
    const node = entry && entry.node
    if (!shouldRenderToolMessageRow(node)) {
      i += 1
      continue
    }
    const name = toolNameOf(node)
    const meta = isToolRoleMessage(node) ? getTimelineCollapseMeta(name) : null
    if (meta) {
      const start = i
      const groupKey = meta.groupKey
      const callKeys = new Set()
      const finishedKeys = new Set()
      const runningKeys = new Set()
      let displayName = name
      while (i < list.length) {
        const cur = list[i].node
        if (!isToolRoleMessage(cur) || !shouldRenderToolMessageRow(cur)) {
          if (isToolRoleMessage(cur) && !shouldRenderToolMessageRow(cur)) {
            i += 1
            continue
          }
          break
        }
        const curName = toolNameOf(cur)
        const curMeta = getTimelineCollapseMeta(curName)
        if (!curMeta || curMeta.groupKey !== groupKey) break
        const key = toolCallKey(cur) || `idx-${list[i].index}`
        callKeys.add(key)
        if (isToolRowLoading(cur)) runningKeys.add(key)
        else finishedKeys.add(key)
        displayName = curName
        i += 1
      }
      let loading = false
      runningKeys.forEach((key) => {
        if (!finishedKeys.has(key)) loading = true
      })
      const labelMeta = getTimelineCollapseMeta(displayName) || meta
      out.push({
        kind: 'platform_refetch_group',
        key: `collapse-${groupKey}-${list[start].index}`,
        toolName: displayName,
        label: labelMeta.label,
        count: Math.max(1, callKeys.size),
        loading,
        index: list[start].index,
        node: list[start].node,
      })
      continue
    }
    out.push({
      kind: 'message',
      key: getMessageNodeKey(node) || `msg-${entry.index}`,
      node,
      index: entry.index,
    })
    i += 1
  }
  return out
}
