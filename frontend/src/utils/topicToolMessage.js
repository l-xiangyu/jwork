/**
 * 话题工具消息解析 — 对齐原版 Tool/index.tsx + MessageNode/ToolCall.tsx
 */

import { resolveToolActionLabel } from '@/utils/topicToolIconConfig'

export const SPECIAL_TOOL_TYPES = Object.freeze({
  THINKING: 'thinking',
  WRITE_TO_FILE: 'write_to_file',
  WRITE_FILE: 'write_file',
  WEB_SEARCH: 'web_search',
  BING_SEARCH: 'bing_search',
  TERMINAL: 'shell_exec',
  TERMINAL_EXECUTE: 'shell_execute',
  MCP: 'mcp_tool_call',
  REPLACE_IN_FILE: 'replace_in_file',
  EDIT_FILE: 'edit_file',
  MULTI_EDIT_FILE: 'multi_edit_file',
})

const WRITE_FILE_NAMES = new Set([
  SPECIAL_TOOL_TYPES.WRITE_TO_FILE,
  SPECIAL_TOOL_TYPES.WRITE_FILE,
  SPECIAL_TOOL_TYPES.REPLACE_IN_FILE,
  SPECIAL_TOOL_TYPES.EDIT_FILE,
  SPECIAL_TOOL_TYPES.MULTI_EDIT_FILE,
])

const WEB_SEARCH_NAMES = new Set([
  SPECIAL_TOOL_TYPES.WEB_SEARCH,
  SPECIAL_TOOL_TYPES.BING_SEARCH,
])

const TERMINAL_NAMES = new Set([
  SPECIAL_TOOL_TYPES.TERMINAL,
  SPECIAL_TOOL_TYPES.TERMINAL_EXECUTE,
])

export function resolveToolDisplayType(toolName, detail) {
  const name = toolName || ''
  if (name === SPECIAL_TOOL_TYPES.THINKING || (detail && detail.type === 'thinking')) return 'thinking'
  if (WRITE_FILE_NAMES.has(name)) return 'write_file'
  if (WEB_SEARCH_NAMES.has(name) || (detail && detail.type === 'web_search')) return 'web_search'
  if (TERMINAL_NAMES.has(name) || (detail && detail.type === 'terminal')) return 'terminal'
  if (name === SPECIAL_TOOL_TYPES.MCP || name.startsWith('mcp__')) return 'mcp'
  return 'default'
}

export function resolveToolStatus(response, detail) {
  const detailData = detail && detail.data
  return (
    (response && response.status)
    || (detail && detail.status)
    || (detailData && detailData.status)
    || null
  )
}

/**
 * 统一工具展示文案：有中文标签用标签，禁止把英文工具名直接当 action 甩给用户。
 *
 * @param {string} toolName
 * @param {string} [preferred] 已有文案（若本身就是英文工具名则忽略）
 * @returns {string}
 */
export function resolveToolDisplayAction(toolName, preferred) {
  const name = String(toolName || '').trim()
  const pref = String(preferred || '').trim()
  // preferred 若等于英文工具名，视为无效，走标签表
  if (pref && pref !== name) {
    return pref
  }
  return resolveToolActionLabel(name, name || '工具调用')
}

/**
 * 把后端落库形态与流式形态收成前端卡片统一结构。
 * 后端常见：{ name, callId, args, result }
 * 流式常见：{ name, action, status, detail: { data, rawArguments } }
 *
 * @param {Object|null} tool
 * @param {string} [messageStatus]
 * @returns {Object|null}
 */
export function normalizeToolShape(tool, messageStatus) {
  if (!tool || typeof tool !== 'object') return tool
  const name = tool.name || ''
  const existingDetail = (tool.detail && typeof tool.detail === 'object') ? tool.detail : {}
  const data = (existingDetail.data && typeof existingDetail.data === 'object')
    ? { ...existingDetail.data }
    : {}

  // 落库 args → detail.data（对象直接合并；字符串留给 rawArguments）
  const args = tool.args != null ? tool.args : null
  let rawFromArgs = ''
  if (args != null) {
    if (typeof args === 'string') {
      rawFromArgs = args
      try {
        const parsed = JSON.parse(args)
        if (parsed && typeof parsed === 'object' && !Array.isArray(parsed)) {
          Object.assign(data, parsed)
        }
      } catch (e) {
        // 保持 raw 即可
      }
    } else if (typeof args === 'object' && !Array.isArray(args)) {
      Object.assign(data, args)
      rawFromArgs = JSON.stringify(args)
    }
  }
  // 落库 result → data.result（不覆盖已有预览字段）
  if (tool.result != null && data.result == null) {
    data.result = tool.result
  }

  const rawArguments = existingDetail.rawArguments
    || tool.rawArguments
    || rawFromArgs
    || ''
  const displayType = resolveToolDisplayType(name, existingDetail)
  const detailType = existingDetail.type
    || (displayType === 'write_file' ? 'write_to_file' : displayType)

  return {
    ...tool,
    id: tool.id || tool.callId || tool.call_id || '',
    name,
    // 统一中文（或配置表）文案，避免 UI 露出 write_file 等内部名
    action: resolveToolDisplayAction(name, tool.action),
    status: tool.status || messageStatus || (tool.result != null ? 'finished' : null),
    detail: {
      ...existingDetail,
      type: detailType,
      rawArguments,
      data,
    },
  }
}

export function buildToolData(toolCall, toolResponse, messageStatus) {
  const effective = toolResponse || (toolCall && toolCall.tool) || {}
  const fn = (toolCall && toolCall.function) || {}
  const detail = effective.detail || (toolCall && toolCall.tool && toolCall.tool.detail)
  const resolvedStatus = resolveToolStatus(effective, detail) || messageStatus || null
  const name = fn.name || effective.name || (toolCall && toolCall.tool && toolCall.tool.name)

  return {
    id: (toolCall && toolCall.id) || effective.id,
    name,
    // 展示文案走统一解析，禁止直接把 function.name 当用户可见文案
    action: resolveToolDisplayAction(name, effective.action || fn.label || ''),
    remark: effective.remark || '',
    status: resolvedStatus,
    rawArguments: fn.arguments || (detail && detail.rawArguments) || '',
    detail,
    attachments: effective.attachments || [],
  }
}

export function isToolRoleMessage(message) {
  if (!message) return false
  return message.role === 'tool'
}

/**
 * 从 tool 角色消息取出展示用 toolData。
 * 先 normalize 落库/流式字段，再 buildToolData。
 *
 * @param {Object} message role=tool 的话题消息
 * @returns {Object|null}
 */
export function getToolRoleData(message) {
  if (!message) return null
  const tool = normalizeToolShape(message.tool || {}, message.status) || {}
  const raw = (tool.detail && tool.detail.rawArguments)
    || tool.rawArguments
    || ''
  return buildToolData(
    { tool, function: { name: tool.name, arguments: raw } },
    tool,
    message.status,
  )
}

/**
 * JSON 字符串字面量的部分反转义。
 * 流式未闭合时也能尽量还原 \n / \" 等，供 content 预览。
 *
 * @param {string} s 引号内的原始片段（可能未结束）
 * @returns {string} 反转义后的文本
 */
function unescapePartialJsonString(s) {
  if (!s) return ''
  let out = ''
  for (let i = 0; i < s.length; i += 1) {
    const ch = s[i]
    if (ch === '\\') {
      if (i + 1 >= s.length) break // 末尾残缺转义，停止
      const n = s[i + 1]
      if (n === 'n') { out += '\n'; i += 1; continue }
      if (n === 'r') { out += '\r'; i += 1; continue }
      if (n === 't') { out += '\t'; i += 1; continue }
      if (n === '"' || n === '\\' || n === '/') { out += n; i += 1; continue }
      if (n === 'u' && i + 5 < s.length) {
        const hex = s.slice(i + 2, i + 6)
        if (/^[0-9a-fA-F]{4}$/.test(hex)) {
          out += String.fromCharCode(parseInt(hex, 16))
          i += 5
          continue
        }
        break
      }
      break
    }
    if (ch === '"') break // 遇到闭合引号：字符串结束
    out += ch
  }
  return out
}

/**
 * 从不完整 arguments JSON 尽量抽出 path + content（方案 2 write enricher / 预览用）。
 *
 * @param {string} raw 累计 arguments 字符串
 * @returns {{filePath: string, preview: string, path: string, content: string, file_path: string}}
 */
export function extractPartialWriteFileArgs(raw) {
  if (!raw || typeof raw !== 'string') return { filePath: '', preview: '', path: '', content: '' }
  try {
    const args = JSON.parse(raw) // 已完整：直接取字段
    const filePath = args.file_path || args.path || ''
    const preview = args.content || args.file_content || ''
    return { filePath, preview, path: filePath, content: preview, file_path: filePath }
  } catch (e) {
    // 流式中途 JSON 不完整 → 下面用正则抠字段
  }
  let filePath = ''
  const pathM = raw.match(/"(?:path|file_path)"\s*:\s*"((?:[^"\\]|\\.)*)"/)
  if (pathM) {
    filePath = unescapePartialJsonString(pathM[1]) // path 通常先完整到达
  }
  let preview = ''
  const contentKey = raw.match(/"(?:content|file_content)"\s*:\s*"/)
  if (contentKey) {
    const start = contentKey.index + contentKey[0].length
    preview = unescapePartialJsonString(raw.slice(start)) // content 可能仍在增长
  }
  return {
    filePath,
    preview,
    path: filePath,
    content: preview,
    file_path: filePath,
  }
}

/**
 * 解析 write 工具的展示预览（路径 + 正文）。
 * 优先 detail.data；缺省再从 rawArguments 增量抽取。
 *
 * @param {Object} toolData buildToolData 结果
 * @returns {{ filePath: string, preview: string }}
 */
export function parseWriteFilePreview(toolData) {
  const data = (toolData && toolData.detail && toolData.detail.data) || {}
  let content = data.content || data.file_content || ''
  let filePath = data.file_path || data.path || ''
  // data 未齐时，再从 rawArguments 做增量抽取（方案 2 流式写入预览）
  if ((!content || !filePath) && toolData && toolData.rawArguments) {
    const partial = extractPartialWriteFileArgs(toolData.rawArguments)
    if (!filePath) filePath = partial.filePath
    if (!content) content = partial.preview
  }
  return { filePath, preview: content }
}

export function parseWebSearchGroups(toolData) {
  const groups = (toolData && toolData.detail && toolData.detail.data && toolData.detail.data.groups) || []
  if (groups.length) return groups
  const keyword = toolData && toolData.action
  if (keyword) {
    return [{ keyword, results: (toolData.remark && [{ title: toolData.remark, url: '' }]) || [] }]
  }
  return []
}

export function parseTerminalData(toolData) {
  const data = (toolData && toolData.detail && toolData.detail.data) || {}
  return {
    command: data.command || toolData.action || '',
    output: data.output || toolData.remark || '',
    exitCode: data.exit_code != null ? data.exit_code : 0,
  }
}

export function isToolLoading(toolData) {
  if (!toolData) return false
  const status = toolData.status
  if (!status) return false
  if (status === 'suspended') return false
  return status === 'running' || status === 'processing'
}

export function isToolSuspended(toolData) {
  return !!(toolData && toolData.status === 'suspended')
}

export function isOrphanToolMessage(message) {
  if (!message || message.role !== 'tool') return false
  const tool = message.tool || {}
  const hasName = !!(tool.name || tool.action)
  const hasDetail = !!(tool.detail && (tool.detail.data || tool.detail.type))
  const hasContent = !!(message.content || tool.remark)
  return !hasName && !hasDetail && !hasContent
}
