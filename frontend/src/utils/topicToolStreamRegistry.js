/**
 * 工具参数流式预览注册表（方案 2 = 当前生效）
 *
 * 结构：
 * - 默认（方案 1 能力）：未注册的工具 → DefaultToolView + 参数原文预览
 * - 专用（方案 2 增量）：write_file 注册 enricher + WriteFileToolView（路径/正文）
 *
 * 切回方案 1：注释下方两处「WRITE 注册」行即可。
 * 后端 SSE 始终通用推 tool_preparing / tool_args，与方案无关。
 */
import { resolveToolDisplayType, extractPartialWriteFileArgs } from '@/utils/topicToolMessage'

/**
 * 默认 enrich：仅当 arguments 已是完整 JSON 时写入 detail.data。
 * 流式中途不完整 → 返回 {}，预览改走 rawArguments 原文（DefaultToolView）。
 *
 * @param {string} rawArgs SSE 累计的 arguments 字符串
 * @returns {Object} 可合并进 tool.detail.data 的字段；不完整时为 {}
 */
function enrichGenericArgs(rawArgs) {
  if (!rawArgs || typeof rawArgs !== 'string') return {}
  try {
    const parsed = JSON.parse(rawArgs) // 完整才成功
    if (parsed && typeof parsed === 'object' && !Array.isArray(parsed)) {
      return parsed
    }
  } catch (e) {
    // 流式中途 JSON 不完整——不落 data，避免半截对象污染
  }
  return {}
}

/**
 * write 专用 enrich：从不完整 JSON 尽量抽出 path / content。
 * 供 WriteFileToolView 显示「路径 + 正在写的正文」。
 *
 * @param {string} rawArgs SSE 累计的 arguments 字符串（可能未闭合）
 * @returns {{path?: string, file_path?: string, content?: string}}
 */
function enrichWriteFileArgs(rawArgs) {
  const partial = extractPartialWriteFileArgs(rawArgs) // 容错解析 path/content
  const out = {}
  if (partial.path) {
    out.path = partial.path // 兼容常见字段名 path
    out.file_path = partial.path // 兼容 file_path
  }
  if (partial.content) {
    out.content = partial.content // 正文增量，供预览区渲染
  }
  return out
}

/**
 * displayType → 参数增量 enricher（只影响 detail.data，不改 SSE 管道）
 * 【WRITE 注册 1/2】注释下一行 = 方案 1；保留 = 方案 2（当前）
 */
const SPECIAL_ARG_ENRICHERS = {
  write_file: enrichWriteFileArgs, // 方案 2：write 类抠 path/content
}

/**
 * displayType → Vue 组件名（须在 TopicToolCallList.components 里同名注册）
 * 未命中 → DefaultToolView（通用预览）
 * 【WRITE 注册 2/2】注释下一行 = 方案 1；保留 = 方案 2（当前）
 */
const SPECIAL_TOOL_VIEWS = {
  thinking: 'ThinkingToolView',
  write_file: 'WriteFileToolView', // 方案 2：write 专用卡片
  web_search: 'WebSearchToolView',
  terminal: 'TerminalToolView',
  mcp: 'McpToolView',
}

/**
 * SSE tool_args 到达时：把累计 arguments 转成 detail.data 增量字段。
 * 有专用 enricher 用专用；否则 enrichGenericArgs。
 *
 * @param {string} toolName 工具名（用于解析 displayType）
 * @param {string} rawArgs 累计 arguments 原文
 * @returns {Object} 合并进 tool.detail.data 的增量
 */
export function enrichToolArgsFromStream(toolName, rawArgs) {
  if (!rawArgs || typeof rawArgs !== 'string') return {}
  const displayType = resolveToolDisplayType(toolName, null) // 如 write_file / default
  const special = SPECIAL_ARG_ENRICHERS[displayType]
  if (special) return special(rawArgs) // 方案 2 专用路径
  return enrichGenericArgs(rawArgs) // 方案 1 默认路径
}

/**
 * 按 displayType 选卡片组件名。
 *
 * @param {string} displayType resolveToolDisplayType 的结果
 * @returns {string} Vue 组件名；未注册时 DefaultToolView
 */
export function resolveToolViewComponent(displayType) {
  return SPECIAL_TOOL_VIEWS[displayType] || 'DefaultToolView'
}

/**
 * 通用参数预览文案（未注册专用视图的工具用）。
 * 完整 JSON → pretty；不完整 → 原文；过长保留尾部，方便看「生成到哪」。
 *
 * @param {string} rawArgs 累计 arguments
 * @param {number} [maxChars=8000] 超出则截断前部、保留尾部
 * @returns {string} 可直接放进 <pre> 的预览文本
 */
export function formatGenericArgsPreview(rawArgs, maxChars = 8000) {
  if (!rawArgs || typeof rawArgs !== 'string') return ''
  let text = rawArgs
  try {
    const parsed = JSON.parse(rawArgs)
    text = JSON.stringify(parsed, null, 2) // 完整时美化，便于阅读
  } catch (e) {
    text = rawArgs // 不完整：原样展示，字会持续变长
  }
  if (text.length <= maxChars) return text
  // 超长只留尾部，避免 DOM 过大，同时仍能看到「写到哪」
  return `…(前部已省略 ${text.length - maxChars} 字)\n` + text.slice(-maxChars)
}
