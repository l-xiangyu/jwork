/**
 * 网页与文档类文件预览 — 对齐原版 DetailType + display_config.type 分发
 *
 * 原版路径:
 * - docs/magic-master/.../Detail/types.ts (DetailType)
 * - docs/magic-master/.../Detail/components/ContentRenderer/index.tsx
 * - docs/magic-master/.../Detail/contents/{Browser,Search,KnowledgeSearch,HTML,Pdf,OnlyOffice}
 * - docs/magic-master/.../utils/handleFIle.ts (getFileType)
 */

/** display_config.type → 预览类型 */
const DISPLAY_CONFIG_TYPE_MAP = {
  browser: 'browser',
  search: 'search',
  knowledge_search: 'knowledge',
  slide: 'slides',
}

/**
 * 从 file.display_config.type 解析预览类型
 * @param {object} file
 * @returns {string|null}
 */
export function resolveDisplayConfigPreviewType(file) {
  if (!file || !file.display_config) return null
  const configType = file.display_config.type
  if (!configType) return null
  return DISPLAY_CONFIG_TYPE_MAP[configType] || null
}

/**
 * HTML 是否含 PPT 元数据（父级 display_config.type === slide）
 * @param {object} file
 * @param {object} [parentFile]
 */
export function hasHtmlPptMetadata(file, parentFile) {
  if (file && file.display_config && file.display_config.type === 'slide') return true
  if (parentFile && parentFile.display_config && parentFile.display_config.type === 'slide') {
    return true
  }
  return false
}

function toRecord(value) {
  return value && typeof value === 'object' ? value : null
}

/**
 * 解析知识库检索详情 — 对齐 knowledgeSearchDetail.ts
 * @param {unknown} value
 */
export function getKnowledgeSearchDetailData(value) {
  const record = toRecord(value)
  if (!record) return null

  if (record.type === 'knowledge_search' && (record.documents || record.query)) {
    return record
  }

  const nested = record.data
  if (record.type === 'knowledge_search' && toRecord(nested)) {
    return getKnowledgeSearchDetailData(nested) || nested
  }

  if (toRecord(nested)) {
    return getKnowledgeSearchDetailData(nested)
  }

  const displayConfig = toRecord(record.display_config)
  if (displayConfig && displayConfig.data) {
    return getKnowledgeSearchDetailData(displayConfig.data)
  }

  return null
}

/**
 * 解析浏览器预览数据
 * @param {unknown} value
 */
export function parseBrowserData(value) {
  const record = toRecord(value)
  if (!record) return null

  const url = record.url || record.preview || ''
  const screenshot = record.screenshot || record.preview || ''
  if (!url && !screenshot) return null

  return {
    url: String(url),
    screenshot: screenshot ? String(screenshot) : '',
    title: record.title || record.file_name || '',
  }
}

/**
 * 规范化搜索结果 groups
 * @param {unknown} value
 */
export function parseSearchData(value) {
  const record = toRecord(value)
  if (!record) return null

  if (Array.isArray(record.groups) && record.groups.length > 0) {
    return { groups: normalizeSearchGroups(record.groups) }
  }

  // 兼容 DetailSearchData.data 扁平列表
  if (Array.isArray(record.data) && record.data.length > 0) {
    const results = record.data.map((item) => ({
      title: item.title || '',
      snippet: item.snippet || '',
      url: item.link || item.url || '',
      icon_url: item.favicon || item.icon_url || '',
    }))
    const keyword = record.keyword || record.query || '搜索'
    return { groups: [{ keyword, results }] }
  }

  return null
}

function normalizeSearchGroups(groups) {
  return groups.map((group) => {
    const g = toRecord(group) || {}
    const results = Array.isArray(g.results)
      ? g.results.map((item) => {
        const r = toRecord(item) || {}
        return {
          title: r.title || '',
          snippet: r.snippet || '',
          url: r.url || r.link || '',
          icon_url: r.icon_url || r.favicon || '',
        }
      })
      : []
    return {
      keyword: g.keyword || '搜索',
      results,
    }
  })
}

/**
 * 从 JSON 文本推断特殊预览类型
 * @param {unknown} parsed
 */
export function inferTypeFromJsonContent(parsed) {
  if (getKnowledgeSearchDetailData(parsed)) return 'knowledge'
  if (parseSearchData(parsed)) return 'search'
  if (parseBrowserData(parsed)) return 'browser'
  return null
}

/**
 * 尝试解析 JSON 字符串
 * @param {string} text
 */
export function tryParseJson(text) {
  if (!text || typeof text !== 'string') return null
  const trimmed = text.trim()
  if (!trimmed.startsWith('{') && !trimmed.startsWith('[')) return null
  try {
    return JSON.parse(trimmed)
  } catch (e) {
    return null
  }
}

/**
 * 根据已加载内容解析文档类预览载荷
 * @param {string} previewType
 * @param {string} rawContent
 * @param {object} [file]
 */
export function resolveDocumentPreviewPayload(previewType, rawContent, file) {
  const parsed = tryParseJson(rawContent)

  if (previewType === 'browser') {
    return (
      parseBrowserData(file && file.display_config && file.display_config.data) ||
      parseBrowserData(parsed) ||
      parseBrowserData(file && file.content) ||
      null
    )
  }

  if (previewType === 'search') {
    return (
      parseSearchData(file && file.display_config && file.display_config.data) ||
      parseSearchData(parsed) ||
      null
    )
  }

  if (previewType === 'knowledge') {
    return (
      getKnowledgeSearchDetailData(file && file.display_config && file.display_config.data) ||
      getKnowledgeSearchDetailData(parsed) ||
      getKnowledgeSearchDetailData(file && file.content) ||
      null
    )
  }

  return null
}
