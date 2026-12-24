/**
 * H-7 特殊类型文件预览 — 对齐原版 DetailType + display_config.type 分发
 *
 * 原版路径:
 * - docs/magic-master/.../Detail/types.ts
 * - docs/magic-master/.../Detail/components/ContentRenderer/index.tsx
 * - docs/magic-master/.../Detail/components/FilesViewer/utils/preview.ts
 */

/** display_config.type → 预览类型 */
const SPECIAL_DISPLAY_CONFIG_MAP = {
  design: 'design',
  'self-media': 'selfMedia',
  terminal: 'terminal',
  file_tree: 'fileTree',
}

/** 自媒体平台配置 — 对齐原版 SelfMediaPlatform */
export const SELF_MEDIA_PLATFORMS = [
  { id: 'rednote', label: '小红书', icon: '📕' },
  { id: 'instagram', label: 'Instagram', icon: '📷' },
  { id: 'x', label: 'X', icon: '𝕏' },
  { id: 'facebook', label: 'Facebook', icon: '📘' },
  { id: 'tiktok', label: 'TikTok', icon: '🎵' },
  { id: 'wechat-official-accounts', label: '公众号', icon: '💬' },
  { id: 'wechat-channels', label: '视频号', icon: '📺' },
]

function toRecord(value) {
  return value && typeof value === 'object' ? value : null
}

/**
 * 从 file.display_config.type 解析 H-7 特殊预览类型
 * @param {object} file
 * @returns {string|null}
 */
export function resolveSpecialDisplayConfigType(file) {
  if (!file || !file.display_config) return null
  const configType = file.display_config.type
  if (!configType) return null
  return SPECIAL_DISPLAY_CONFIG_MAP[configType] || null
}

/**
 * 检测文件是否已删除
 * @param {object} file
 */
export function isDeletedFile(file) {
  if (!file) return false
  return !!(file.is_deleted || file.deleted || file.isDeleted)
}

/**
 * 解析终端输出数据 — 对齐 DetailTerminalData
 * @param {unknown} value
 */
export function parseTerminalData(value) {
  const record = toRecord(value)
  if (!record) return null

  const command = record.command != null ? String(record.command) : ''
  const output = record.output != null ? String(record.output) : ''
  const exitCode = record.exit_code != null ? record.exit_code : record.exitCode

  if (!command && !output) return null

  return {
    command,
    output,
    exit_code: exitCode,
    finished: record.finished !== false,
    shellId: record.shellId || record.shell_id || '',
  }
}

/**
 * 规范化文件树节点
 * @param {unknown} node
 */
function normalizeFileTreeNode(node) {
  const record = toRecord(node)
  if (!record) return null

  const children = Array.isArray(record.children)
    ? record.children.map(normalizeFileTreeNode).filter(Boolean)
    : null

  return {
    file_name: record.file_name || record.name || '',
    relative_file_path: record.relative_file_path || record.path || record.file_name || '',
    is_directory: !!(record.is_directory || record.dir || record.type === 'directory'),
    file_size: record.file_size != null ? record.file_size : (record.size != null ? record.size : null),
    updated_at: record.updated_at || record.updatedAt || '',
    children,
    type: record.is_directory || record.dir ? 'directory' : 'file',
    error: record.error || null,
  }
}

/**
 * 解析文件树详情 — 对齐 DetailFileTreeData
 * @param {unknown} value
 */
export function parseFileTreeData(value) {
  const record = toRecord(value)
  if (!record) return null

  const treeSource = record.tree || record.children
  if (!Array.isArray(treeSource)) return null

  const tree = treeSource.map(normalizeFileTreeNode).filter(Boolean)
  if (!tree.length && !record.root_path) return null

  return {
    root_path: record.root_path || '.',
    level: record.level || 0,
    filter_binary: !!record.filter_binary,
    total_files: record.total_files != null ? record.total_files : countFiles(tree),
    total_dirs: record.total_dirs != null ? record.total_dirs : countDirs(tree),
    total_size: record.total_size != null ? record.total_size : sumSize(tree),
    tree,
  }
}

function countFiles(nodes) {
  let count = 0
  for (const node of nodes) {
    if (!node.is_directory) count += 1
    if (node.children) count += countFiles(node.children)
  }
  return count
}

function countDirs(nodes) {
  let count = 0
  for (const node of nodes) {
    if (node.is_directory) {
      count += 1
      if (node.children) count += countDirs(node.children)
    }
  }
  return count
}

function sumSize(nodes) {
  let total = 0
  for (const node of nodes) {
    if (!node.is_directory && node.file_size) total += Number(node.file_size) || 0
    if (node.children) total += sumSize(node.children)
  }
  return total
}

/**
 * 解析设计项目数据
 * @param {unknown} value
 * @param {object} [file]
 */
export function parseDesignData(value, file) {
  const record = toRecord(value)
  const canvas = record && record.canvas ? record.canvas : null
  const elements = canvas && Array.isArray(canvas.elements) ? canvas.elements : []

  const name = (record && (record.name || record.project_name))
    || (file && (file.name || file.display_filename))
    || '设计项目'

  return {
    name,
    project_path: (record && record.project_path) || (file && file.path) || '',
    elements,
    elementCount: elements.length,
    canvas,
  }
}

/**
 * 解析自媒体配置 — 从 magic.project.js 或 display_config
 * @param {unknown} value
 */
export function parseSelfMediaData(value) {
  const record = toRecord(value)
  if (!record) return { platforms: [], postsByPlatform: {} }

  const selfMediaRaw = record['self-media'] || record.selfMedia || record
  const smRecord = toRecord(selfMediaRaw)
  if (!smRecord) return { platforms: [], postsByPlatform: {} }

  const postsByPlatform = {}
  const platforms = []

  for (const platform of SELF_MEDIA_PLATFORMS) {
    const slice = smRecord[platform.id]
    if (!slice) continue

    const posts = normalizeSelfMediaPosts(slice)
    if (posts.length > 0) {
      platforms.push(platform.id)
      postsByPlatform[platform.id] = posts
    }
  }

  return { platforms, postsByPlatform }
}

function normalizeSelfMediaPosts(slice) {
  const record = toRecord(slice)
  if (!record) return []

  const rawPosts = record.posts || record.items || (Array.isArray(slice) ? slice : [])
  if (!Array.isArray(rawPosts)) return []

  return rawPosts.map((item, index) => {
    const post = toRecord(item) || {}
    return {
      id: post.id || post.post_id || `post-${index}`,
      title: post.title || post.name || `帖子 ${index + 1}`,
      status: post.status || post.state || '',
      updated_at: post.updated_at || post.updatedAt || '',
    }
  })
}

/**
 * 从 JSON 文本推断 H-7 特殊预览类型
 * @param {unknown} parsed
 */
export function inferSpecialTypeFromJson(parsed) {
  if (parseTerminalData(parsed)) return 'terminal'
  if (parseFileTreeData(parsed)) return 'fileTree'
  return null
}

/**
 * 根据已加载内容解析 H-7 预览载荷
 * @param {string} previewType
 * @param {string} rawContent
 * @param {object} [file]
 */
export function resolveSpecialPreviewPayload(previewType, rawContent, file) {
  let parsed = null
  if (rawContent) {
    try {
      parsed = JSON.parse(rawContent)
    } catch (e) {
      parsed = null
    }
  }

  if (previewType === 'terminal') {
    return (
      parseTerminalData(file && file.display_config && file.display_config.data) ||
      parseTerminalData(parsed) ||
      parseTerminalData(file && file.content) ||
      null
    )
  }

  if (previewType === 'fileTree') {
    return (
      parseFileTreeData(file && file.display_config && file.display_config.data) ||
      parseFileTreeData(parsed) ||
      null
    )
  }

  if (previewType === 'design') {
    return parseDesignData(
      (file && file.display_config && file.display_config.data) || parsed,
      file,
    )
  }

  if (previewType === 'selfMedia') {
    return parseSelfMediaData(
      (file && file.display_config && file.display_config.data) || parsed,
    )
  }

  return null
}

/**
 * 格式化文件大小
 * @param {number|null|undefined} bytes
 */
export function formatFileSize(bytes) {
  const size = Number(bytes)
  if (!size || size <= 0) return '-'
  if (size < 1024) return `${size} B`
  if (size < 1024 * 1024) return `${(size / 1024).toFixed(1)} KB`
  if (size < 1024 * 1024 * 1024) return `${(size / (1024 * 1024)).toFixed(1)} MB`
  return `${(size / (1024 * 1024 * 1024)).toFixed(1)} GB`
}
