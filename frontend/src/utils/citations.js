const REFERENCES_OPEN = '<references>'
const REFERENCES_CLOSE = '</references>'
const REF_TAG_PATTERN = /<ref\s+([^>]*?)\/>/g
const ATTR_PATTERN = /([a-z_]+)="([^"]*)"/g
const COMPLETE_CITATION_PREFIX = /^<citation\b[^<>]*(?:\/>|><\/citation>)/i
const FENCE_OPEN_LINE = /^\s*(`{3,}|~{3,})/

function decodeHtmlEntities(str) {
  return String(str)
    .replace(/&amp;/g, '&')
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .replace(/&quot;/g, '"')
    .replace(/&#39;/g, "'")
}

function parseAttributes(attrsStr) {
  const attrs = {}
  let match
  ATTR_PATTERN.lastIndex = 0
  while ((match = ATTR_PATTERN.exec(attrsStr)) !== null) {
    attrs[match[1]] = decodeHtmlEntities(match[2])
  }
  return attrs
}

function inferCitationType(attrs) {
  if (attrs.url && !attrs.knowledge_base_id && !attrs.document_code && !attrs.file_key) {
    return 'url'
  }
  if (attrs.knowledge_base_id || attrs.document_code || attrs.file_key || attrs.knowledge_base_name) {
    return 'knowledge_base'
  }
  if (attrs.type === 'url') return 'url'
  return 'knowledge_base'
}

function getFenceOpen(line) {
  const match = line.match(FENCE_OPEN_LINE)
  if (!match) return null
  const marker = match[1]
  const char = marker[0]
  if (char !== '`' && char !== '~') return null
  return { char, length: marker.length }
}

function isFenceCloseLine(line, fence) {
  const trimmed = line.trim()
  if (!trimmed || trimmed[0] !== fence.char) return false
  let markerLength = 0
  while (trimmed[markerLength] === fence.char) markerLength += 1
  return markerLength >= fence.length && trimmed.slice(markerLength).trim() === ''
}

function findReferencesContent(content) {
  const openIndex = content.toLowerCase().indexOf(REFERENCES_OPEN)
  if (openIndex === -1) return null
  const refsStart = openIndex + REFERENCES_OPEN.length
  const closeIndex = content.toLowerCase().indexOf(REFERENCES_CLOSE, refsStart)
  if (closeIndex === -1) return content.slice(refsStart)
  return content.slice(refsStart, closeIndex)
}

function parseRefTags(refsContent) {
  const citations = []
  let match
  REF_TAG_PATTERN.lastIndex = 0
  while ((match = REF_TAG_PATTERN.exec(refsContent)) !== null) {
    const attrs = parseAttributes(match[1])
    const index = Number(attrs.index) || citations.length + 1
    citations.push({
      index,
      type: inferCitationType(attrs),
      title: attrs.title || attrs.name || `引用 ${index}`,
      knowledge_base_name: attrs.knowledge_base_name,
      knowledge_base_id: attrs.knowledge_base_id,
      document_code: attrs.document_code,
      file_key: attrs.file_key,
      file_extension: attrs.file_extension,
      url: attrs.url,
    })
  }
  return citations
}

/** @param {string} content */
export function extractCitations(content) {
  if (!content) return []
  const refsContent = findReferencesContent(content)
  return refsContent ? parseRefTags(refsContent) : []
}

/** @param {string} content */
export function stripReferencesBlock(content) {
  if (!content) return ''
  const lower = content.toLowerCase()
  const openIndex = lower.indexOf(REFERENCES_OPEN)
  if (openIndex === -1) return content
  const closeIndex = lower.indexOf(REFERENCES_CLOSE, openIndex + REFERENCES_OPEN.length)
  if (closeIndex === -1) {
    return content.slice(0, openIndex).trimEnd()
  }
  return (content.slice(0, openIndex) + content.slice(closeIndex + REFERENCES_CLOSE.length)).trim()
}

function isInsideUnclosedFence(content) {
  const lines = content.split('\n')
  let fence = null
  for (let i = 0; i < lines.length; i++) {
    const line = lines[i]
    if (fence) {
      if (isFenceCloseLine(line, fence)) fence = null
      continue
    }
    const openFence = getFenceOpen(line)
    if (openFence) fence = openFence
  }
  return !!fence
}

/** @param {string} content */
export function trimIncompleteCitationTag(content) {
  if (!content || isInsideUnclosedFence(content)) return content || ''
  const lower = content.toLowerCase()
  const lastCitationStart = lower.lastIndexOf('<citation')
  if (lastCitationStart === -1) return content
  const citationTail = content.slice(lastCitationStart)
  if (COMPLETE_CITATION_PREFIX.test(citationTail)) return content
  return content.slice(0, lastCitationStart)
}

/**
 * 获取可安全渲染的 AI 回复 Markdown
 * @param {string} content
 * @param {boolean} isStreaming
 */
export function getAssistantDisplayContent(content, isStreaming) {
  let text = stripReferencesBlock(content || '')
  if (isStreaming) text = trimIncompleteCitationTag(text)
  return text
}
