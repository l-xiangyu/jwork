/**
 * 剪贴板工具 — 对齐 docs/magic-master/.../utils/clipboard-helpers.ts
 * 支持将 Magic 消息元数据嵌入 HTML data 属性，便于粘贴回编辑器。
 */

/** @typedef {{ richText?: string, mentions?: unknown[], type?: string, messageId?: string, sourceProjectId?: string }} MagicClipboardMetadata */

function escapeHtml(text) {
  return String(text).replace(/[&<>"']/g, (m) => ({
    '&': '&amp;',
    '<': '&lt;',
    '>': '&gt;',
    '"': '&quot;',
    "'": '&#039;',
  }[m]))
}

function fallbackCopyWithExecCommand(plainText, htmlWithMetadata, metadata) {
  const container = document.createElement('div')
  container.contentEditable = 'true'
  container.style.cssText = 'position:fixed;top:-9999px;left:-9999px;opacity:0;pointer-events:none;width:1px;height:1px'
  container.innerHTML = htmlWithMetadata
  document.body.appendChild(container)

  const range = document.createRange()
  range.selectNodeContents(container)
  const selection = window.getSelection()
  if (selection) {
    selection.removeAllRanges()
    selection.addRange(range)
  }
  container.focus()

  let copyHandled = false
  const handleCopy = (e) => {
    e.preventDefault()
    e.stopPropagation()
    copyHandled = true
    e.clipboardData.setData('text/plain', plainText)
    e.clipboardData.setData('text/html', htmlWithMetadata)
    try {
      if (metadata.richText) {
        e.clipboardData.setData('text/x-magic-message-rich-text', metadata.richText)
      }
      if (metadata.mentions) {
        e.clipboardData.setData('text/x-magic-message-mentions', JSON.stringify(metadata.mentions))
      }
    } catch (err) {
      // 部分浏览器不支持自定义 MIME
    }
    document.removeEventListener('copy', handleCopy)
  }
  document.addEventListener('copy', handleCopy)

  let success = false
  try {
    success = document.execCommand('copy')
  } finally {
    if (selection) selection.removeAllRanges()
    document.removeEventListener('copy', handleCopy)
    document.body.removeChild(container)
  }

  if (!success && !copyHandled) {
    throw new Error('Copy operation failed')
  }
}

/**
 * @param {string} plainText
 * @param {MagicClipboardMetadata} metadata
 * @param {string} [htmlContent]
 */
export function copyWithMetadata(plainText, metadata, htmlContent) {
  const metadataBase64 = btoa(encodeURIComponent(JSON.stringify(metadata)))
  const htmlWithMetadata = htmlContent
    ? `<div data-magic-clipboard="${metadataBase64}">${htmlContent}</div>`
    : `<div data-magic-clipboard="${metadataBase64}">${escapeHtml(plainText)}</div>`

  if (navigator.clipboard && window.isSecureContext && typeof ClipboardItem !== 'undefined') {
    const items = {
      'text/plain': new Blob([plainText], { type: 'text/plain' }),
      'text/html': new Blob([htmlWithMetadata], { type: 'text/html' }),
    }
    return navigator.clipboard.write([new ClipboardItem(items)]).catch(() => {
      fallbackCopyWithExecCommand(plainText, htmlWithMetadata, metadata)
    })
  }

  fallbackCopyWithExecCommand(plainText, htmlWithMetadata, metadata)
  return Promise.resolve()
}

/** @param {DataTransfer|null} clipboardData */
export function isMagicClipboard(clipboardData) {
  if (!clipboardData) return false
  const html = clipboardData.getData('text/html')
  if (html && html.includes('data-magic-clipboard')) return true
  const types = Array.from(clipboardData.types || [])
  return types.includes('text/x-magic-message-rich-text')
}

/** @param {string} html */
export function extractMetadataFromHTML(html) {
  try {
    const match = html.match(/data-magic-clipboard=["']([^"']+)["']/)
    if (!match) return null
    const metadataJson = decodeURIComponent(atob(match[1]))
    return JSON.parse(metadataJson)
  } catch (err) {
    return null
  }
}

/** @param {DataTransfer|null} clipboardData */
export function extractClipboardMetadata(clipboardData) {
  if (!clipboardData) return null
  try {
    const html = clipboardData.getData('text/html')
    if (html) {
      const metadata = extractMetadataFromHTML(html)
      if (metadata) return metadata
    }
    const richTextCustom = clipboardData.getData('text/x-magic-message-rich-text')
    const mentionsCustom = clipboardData.getData('text/x-magic-message-mentions')
    if (richTextCustom || mentionsCustom) {
      return {
        richText: richTextCustom || undefined,
        mentions: mentionsCustom ? JSON.parse(mentionsCustom) : undefined,
      }
    }
    return null
  } catch (error) {
    return null
  }
}
