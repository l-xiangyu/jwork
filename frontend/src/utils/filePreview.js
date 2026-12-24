import { getLanguageFromFileName, isCodeFileName } from '@/utils/textFileLanguage'
import {
  resolveDisplayConfigPreviewType,
  inferTypeFromJsonContent,
  tryParseJson,
} from '@/utils/documentFilePreview'
import {
  resolveSpecialDisplayConfigType,
  isDeletedFile,
  inferSpecialTypeFromJson,
} from '@/utils/specialFilePreview'

/**
 * 将文件 id 编码为 /api/files/{id} URL
 * @param {string} idOrPath 优先当作文件 id；兼容误传 path 时仍拼接（不推荐）
 */
export function encodeWorkspaceFileUrl(idOrPath) {
  const raw = String(idOrPath || '').replace(/^\/+/, '')
  if (!raw) return '/api/files/'
  // 含斜杠则视为旧 path（不应再使用）；否则按 id
  if (raw.includes('/')) {
    return '/api/files/' + raw.split('/').map(encodeURIComponent).join('/')
  }
  return '/api/files/' + encodeURIComponent(raw)
}

/**
 * 将 workspace 文件解析为浏览器可预览 URL（优先 file.id）
 */
export function resolveFilePreview(file) {
  if (!file) return { type: 'empty', url: '', name: '' }

  const fileId = file.id || file.file_id || ''
  const path = String(file.path || file.relative_file_path || '').replace(/^\/+/, '')
  const name = file.name || (path ? path.split('/').pop() : '') || (fileId ? String(fileId) : '')
  const apiUrl = fileId
    ? encodeWorkspaceFileUrl(fileId)
    : (path ? encodeWorkspaceFileUrl(path) : '')

  if (!apiUrl) return { type: 'empty', url: '', name: '' }

  if (isDeletedFile(file)) {
    return {
      type: 'deleted',
      url: apiUrl,
      name,
      path,
      id: fileId,
      file_extension: resolveFileExtension(name),
    }
  }

  const specialDisplayType = resolveSpecialDisplayConfigType(file)
  if (specialDisplayType) {
    return { type: specialDisplayType, url: apiUrl, name, path, id: fileId }
  }

  const displayType = resolveDisplayConfigPreviewType(file)
  if (displayType) {
    return { type: displayType, url: apiUrl, name, path, id: fileId }
  }

  if (file.content) {
    const parsed = tryParseJson(file.content)
    const inferred = inferTypeFromJsonContent(parsed)
    if (inferred) {
      return { type: inferred, url: apiUrl, name, path, id: fileId }
    }
    const specialInferred = inferSpecialTypeFromJson(parsed)
    if (specialInferred) {
      return { type: specialInferred, url: apiUrl, name, path, id: fileId }
    }
  }

  if (path.startsWith('slides/')) {
    const rest = path.slice('slides/'.length)
    const slash = rest.indexOf('/')
    const project = slash >= 0 ? rest.slice(0, slash) : rest
    const sub = slash >= 0 ? rest.slice(slash + 1) : 'index.html'
    const encodedProject = encodeURIComponent(project)
    const encodedSub = sub.split('/').map(encodeURIComponent).join('/')
    return {
      type: 'slides',
      project,
      url: '/slides-preview/' + encodedProject + '/' + encodedSub,
      name,
      id: fileId,
    }
  }

  const lower = name.toLowerCase()

  if (/\.(png|jpe?g|gif|webp|svg|bmp|ico)$/i.test(lower)) {
    return { type: 'image', url: apiUrl, name }
  }
  // 视频 — 对齐原版 getFileType() video 扩展名列表
  if (/\.(mp4|webm|mov|mkv|avi|m4v)$/i.test(lower)) {
    return { type: 'video', url: apiUrl, name }
  }
  // 音频 — 对齐原版 getFileType() audio 扩展名列表
  if (/\.(mp3|wav|ogg|m4a|aac|flac)$/i.test(lower)) {
    return { type: 'audio', url: apiUrl, name }
  }
  // PDF — 浏览器原生支持 iframe 预览
  if (/\.pdf$/i.test(lower)) {
    return { type: 'pdf', url: apiUrl, name }
  }
  // Office（doc/xls/ppt 等）浏览器无法直接渲染；暂不接 OnlyOffice，走「不支持预览」提示页
  if (/\.(docx?|doc|xlsx?|xls|pptx?|ppt)$/i.test(lower)) {
    return {
      type: 'notSupport',
      url: apiUrl,
      name,
      path,
      id: fileId,
      file_extension: resolveFileExtension(name),
      file_size: file.file_size || file.size || file.sizes,
    }
  }
  if (/\.(html?|htm)$/i.test(lower)) {
    return { type: 'html', url: apiUrl, name }
  }
  if (/\.(md|markdown)$/i.test(lower)) {
    return { type: 'markdown', url: apiUrl, name, language: 'markdown' }
  }
  if (/\.(txt|log)$/i.test(lower)) {
    return { type: 'text', url: apiUrl, name }
  }
  if (isCodeFileName(name)) {
    return {
      type: 'code',
      url: apiUrl,
      name,
      language: getLanguageFromFileName(name),
    }
  }

  return {
    type: 'notSupport',
    url: apiUrl,
    name,
    path,
    id: fileId,
    file_extension: resolveFileExtension(name),
    file_size: file.file_size || file.size || file.sizes,
  }
}

function resolveFileExtension(name) {
  if (!name || !name.includes('.')) return ''
  return name.split('.').pop().toLowerCase()
}

export function isPreviewableFile(file) {
  const info = resolveFilePreview(file)
  return info.type !== 'empty' && info.type !== 'notSupport'
}
