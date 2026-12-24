/**
 * 文件树图标类型 — 对齐原版 TopicFilesButton 文件类型图标
 */

const CODE_EXTS = new Set([
  'js', 'ts', 'tsx', 'jsx', 'vue', 'py', 'go', 'php', 'java', 'c', 'cpp',
  'h', 'rs', 'rb', 'sh', 'sql', 'json', 'yaml', 'yml', 'xml', 'css', 'scss',
])

const IMAGE_EXTS = new Set(['png', 'jpg', 'jpeg', 'gif', 'webp', 'svg', 'bmp', 'ico'])

const VIDEO_EXTS = new Set(['mp4', 'webm', 'mov', 'mkv', 'avi', 'm4v'])

const AUDIO_EXTS = new Set(['mp3', 'wav', 'ogg', 'm4a', 'aac', 'flac'])

const EXCEL_EXTS = new Set(['xls', 'xlsx', 'csv'])

/**
 * @param {{ name: string, dir?: boolean }} node
 * @returns {'folder'|'code'|'image'|'video'|'audio'|'pdf'|'ppt'|'excel'|'markdown'|'text'|'html'|'file'}
 */
export function resolveFileTreeIconType(node) {
  if (node && node.dir) return 'folder'
  const name = (node && node.name) || ''
  const ext = name.includes('.') ? name.split('.').pop().toLowerCase() : ''
  if (IMAGE_EXTS.has(ext)) return 'image'
  if (VIDEO_EXTS.has(ext)) return 'video'
  if (AUDIO_EXTS.has(ext)) return 'audio'
  if (ext === 'pdf') return 'pdf'
  if (ext === 'ppt' || ext === 'pptx') return 'ppt'
  if (EXCEL_EXTS.has(ext)) return 'excel'
  if (ext === 'md') return 'markdown'
  if (ext === 'txt') return 'text'
  if (ext === 'html' || ext === 'htm') return 'html'
  if (CODE_EXTS.has(ext)) return 'code'
  return 'file'
}

/** 返回路径的所有祖先文件夹路径（不含自身） */
export function getAncestorFolderPaths(filePath) {
  if (!filePath) return []
  const parts = String(filePath).split('/').filter(Boolean)
  if (parts.length <= 1) return []
  const ancestors = []
  for (let i = 1; i < parts.length; i++) {
    ancestors.push(parts.slice(0, i).join('/'))
  }
  return ancestors
}
