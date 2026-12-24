/**
 * 工具图标 / 客户可见文案
 */

const TOOL_ICON_MAP = Object.freeze({
  thinking: { glyph: '🧠', bg: '#5E39F4' },
  agent_think: { glyph: '🧠', bg: '#5E39F4' },
  init_virtual_machine: { glyph: '🖥', bg: '#6B84FF' },
  web_search: { glyph: '🔍', bg: '#22C55E' },
  bing_search: { glyph: '🔍', bg: '#22C55E' },
  write_file: { glyph: '📝', bg: '#3FCCFF' },
  write_to_file: { glyph: '📝', bg: '#3FCCFF' },
  replace_in_file: { glyph: '📝', bg: '#3FCCFF' },
  edit_file: { glyph: '📝', bg: '#3FCCFF' },
  shell_exec: { glyph: '⌘', bg: '#A855F7' },
  shell_execute: { glyph: '⌘', bg: '#A855F7' },
  mcp_tool_call: { glyph: '🔌', bg: '#242424' },
  list_dir: { glyph: '📂', bg: '#3FCCFF' },
  read_file: { glyph: '📄', bg: '#3FCCFF' },
  read_files: { glyph: '📄', bg: '#3FCCFF' },
  digest_workspace_files: { glyph: '📚', bg: '#5B8DEF' },
  document_recognition: { glyph: '👁', bg: '#6366F1' },
  http_request: { glyph: '🌐', bg: '#0EA5E9' },
  query_json_file: { glyph: '📦', bg: '#94A3B8' },
  create_slide_project: { glyph: '📊', bg: '#F59E0B' },
  create_slide: { glyph: '📊', bg: '#F59E0B' },
  create_canvas: { glyph: '🎨', bg: '#F59E0B' },
  generate_canvas_images: { glyph: '🎨', bg: '#F59E0B' },
  run_sdk_snippet: { glyph: '⚙', bg: '#6B7280' },
})

const ACTION_LABELS = Object.freeze({
  web_search: '互联网搜索',
  bing_search: '互联网搜索',
  init_virtual_machine: '虚拟机初始化完成',
  thinking: '已完成思考',
  agent_think: '已完成思考',
  list_dir: '列出目录',
  read_file: '读取文件',
  read_files: '读取文件',
  digest_workspace_files: '消化文档语料',
  document_recognition: '文档识别完成',
  write_file: '生成文件',
  write_to_file: '生成文件',
  http_request: '正在获取数据',
  query_json_file: '正在整理数据',
  create_slide_project: '创建幻灯片项目',
  create_canvas: '创建画布',
  generate_canvas_images: '生成图片',
  shell_exec: '执行命令',
})

/**
 * 连续同类工具在时间线上合并为一条。
 * groupKey 相同且相邻 → 合并。
 */
const TIMELINE_COLLAPSE = Object.freeze({
  http_request: { groupKey: 'fetch_data', label: '正在获取数据' },
  query_json_file: { groupKey: 'refine_data', label: '正在整理数据' },
})

export function getToolIconConfig(toolName) {
  const key = String(toolName || '').trim()
  if (TOOL_ICON_MAP[key]) return TOOL_ICON_MAP[key]
  // Host 挂载名：mcp__{server}__{tool}
  if (key.startsWith('mcp__')) return TOOL_ICON_MAP.mcp_tool_call
  return { glyph: '⚙', bg: '#9CA3AF' }
}

export function resolveToolActionLabel(toolName, fallback) {
  const key = String(toolName || '').trim()
  if (ACTION_LABELS[key]) return ACTION_LABELS[key]
  if (key.startsWith('mcp__') || key === 'mcp_tool_call') return 'MCP 工具'
  return fallback || key || '工具调用'
}

export function getTimelineCollapseMeta(toolName) {
  const key = String(toolName || '').trim()
  return TIMELINE_COLLAPSE[key] || null
}

export function isCollapsibleTimelineTool(toolName) {
  return !!getTimelineCollapseMeta(toolName)
}

/** @deprecated 用 isCollapsibleTimelineTool */
export function isPlatformRefetchTool(toolName) {
  return isCollapsibleTimelineTool(toolName)
}
