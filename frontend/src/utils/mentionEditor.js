import { MENTION_ITEM_TYPES } from '@/utils/userMessage'

export { MENTION_ITEM_TYPES }

export const MENTION_CATALOG = {
  DEFAULT: 'default',
  PROJECT_FILES: 'project_files',
  MCP: 'mcp',
  SKILLS: 'skills',
}

const CATEGORY_ITEMS = [
  {
    id: 'catalog:project_files',
    type: 'project_directory',
    name: '当前项目文件',
    icon: '📁',
    catalog: MENTION_CATALOG.PROJECT_FILES,
    isFolder: true,
    hasChildren: true,
  },
  {
    id: 'catalog:mcp',
    type: 'mcp',
    name: 'MCP 扩展',
    icon: '🔌',
    catalog: MENTION_CATALOG.MCP,
    isFolder: true,
    hasChildren: true,
  },
  {
    id: 'catalog:skills',
    type: 'skill',
    name: '技能',
    icon: '✨',
    catalog: MENTION_CATALOG.SKILLS,
    isFolder: true,
    hasChildren: true,
  },
]

/** @param {object} file */
export function buildProjectFileMentionAttrs(file) {
  const fileName = file.file_name || file.name || '文件'
  const filePath = file.relative_file_path || file.path || file.file_path || ''
  return {
    type: MENTION_ITEM_TYPES.PROJECT_FILE,
    data: {
      file_id: file.file_id || file.id || filePath,
      file_name: fileName,
      display_filename: file.display_filename || fileName,
      relative_file_path: filePath,
      path: filePath,
      file_path: filePath,
      file_extension: file.file_extension || inferExtension(fileName),
      file_size: file.size || file.file_size || 0,
    },
  }
}

/** @param {object} item */
export function buildMentionNodeAttrs(item) {
  if (!item) return null
  if (item.attrs) return item.attrs
  if (item.type === MENTION_ITEM_TYPES.PROJECT_FILE && item.data) {
    return { type: item.type, data: item.data }
  }
  if (item.type === 'project_file' && item.data) {
    return { type: MENTION_ITEM_TYPES.PROJECT_FILE, data: item.data }
  }
  if (item.isFile || item.type === MENTION_ITEM_TYPES.PROJECT_FILE) {
    return buildProjectFileMentionAttrs(item)
  }
  if (item.type === 'mcp' && item.data) {
    return { type: 'mcp', data: item.data }
  }
  if (item.type === 'skill' && item.data) {
    return { type: 'skill', data: item.data }
  }
  return null
}

/**
 * 插入/展示用标签：技能优先中文名，后端仍用 data.name（英文 id）。
 * @param {object} itemOrAttrs mention 列表项，或带 data 的 attrs
 */
export function resolveMentionDisplayLabel(itemOrAttrs) {
  if (!itemOrAttrs) return '提及'
  const data = itemOrAttrs.data || {}
  const type = itemOrAttrs.type || ''
  if (type === 'skill' || data.nameCn) {
    return data.nameCn || itemOrAttrs.name || data.name || '技能'
  }
  return (
    data.display_filename ||
    data.file_name ||
    itemOrAttrs.name ||
    data.name ||
    data.title ||
    '提及'
  )
}

/** 编辑器内展示：前面带 @，如 @项目跟踪 */
export function getMentionNodeLabel(attrs) {
  const label = resolveMentionDisplayLabel(attrs)
  if (!label) return '@提及'
  return label.charAt(0) === '@' ? label : `@${label}`
}

/** @param {Array<{name:string,path?:string,dir?:boolean,children?:Array}>} nodes */
export function flattenFileTreeToMentionItems(nodes, parentPath) {
  const out = []
  ;(nodes || []).forEach((node) => {
    if (!node) return
    if (node.dir && Array.isArray(node.children) && node.children.length) {
      out.push(...flattenFileTreeToMentionItems(node.children, node.path || parentPath))
      return
    }
    if (node.dir) return
    const path = node.path || (parentPath ? `${parentPath}/${node.name}` : node.name)
    out.push({
      id: `file:${node.id || path}`,
      type: MENTION_ITEM_TYPES.PROJECT_FILE,
      name: node.name,
      path,
      isFile: true,
      data: buildProjectFileMentionAttrs({
        id: node.id,
        name: node.name,
        path,
        size: node.size,
      }).data,
    })
  })
  return out
}

/** @param {object[]} items @param {string} query */
export function filterMentionItems(items, query) {
  const q = String(query || '').trim().toLowerCase()
  if (!q) return items || []
  return (items || []).filter((item) => {
    const name = String(item.name || '').toLowerCase()
    const data = item.data || {}
    const path = String(item.path || data.path || '').toLowerCase()
    const dataName = String(data.name || '').toLowerCase()
    const nameCn = String(data.nameCn || '').toLowerCase()
    return name.includes(q) || path.includes(q) || dataName.includes(q) || nameCn.includes(q)
  })
}

/**
 * @ 根菜单分类。未建项目时不展示「当前项目文件」。
 * @param {{ includeProjectFiles?: boolean }} [options]
 */
export function getDefaultMentionCategories(options) {
  const includeProjectFiles = !!(options && options.includeProjectFiles)
  if (includeProjectFiles) return CATEGORY_ITEMS.slice()
  return CATEGORY_ITEMS.filter((item) => item.catalog !== MENTION_CATALOG.PROJECT_FILES)
}

/** @ 列表上下键循环：到头绕回另一头 */
export function cycleMentionSelectedIndex(selectedIndex, delta, length) {
  const n = Number(length) || 0
  if (n <= 0) return 0
  const cur = Number(selectedIndex) || 0
  return ((cur + delta) % n + n) % n
}

/** @param {object|undefined} json */
export function extractMentionsFromContent(json) {
  const mentions = []
  walkContent(json, mentions)
  return mentions
}

/**
 * 规范化 mention attrs：优先用 data；name 缺失时用 id/label 兜底。
 * type 必须由编辑器节点带出（TipTap schema 须注册），不能从纯文本猜。
 * @param {object} attrs
 */
function normalizeMentionAttrs(attrs) {
  const rawType = attrs.type || null
  let data = attrs.data && typeof attrs.data === 'object' ? { ...attrs.data } : {}
  if (!data.name && (attrs.id || attrs.label)) {
    const name = String(attrs.id || attrs.label)
    data = { ...data, name }
    if (attrs.label && !data.nameCn) {
      data.nameCn = String(attrs.label)
    }
  }
  return { type: rawType, data }
}

function walkContent(node, mentions) {
  if (!node || typeof node !== 'object') return
  if (node.type === 'mention' && node.attrs) {
    const normalized = normalizeMentionAttrs(node.attrs)
    mentions.push({
      type: 'mention',
      attrs: normalized,
    })
    return
  }
  if (Array.isArray(node.content)) {
    node.content.forEach((child) => walkContent(child, mentions))
  }
}

function inferExtension(fileName) {
  const parts = String(fileName || '').split('.')
  return parts.length > 1 ? parts.pop().toLowerCase() : ''
}
