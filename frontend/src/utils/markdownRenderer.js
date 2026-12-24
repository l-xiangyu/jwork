import marked from 'marked'
import { highlightCode } from '@/utils/codeHighlight'

let configured = false

function ensureMarkedConfig() {
  if (configured) return
  marked.setOptions({
    breaks: true,
    gfm: true,
    highlight(code, lang) {
      return highlightCode(code, lang || 'markdown')
    },
  })
  configured = true
}

/**
 * 将 Markdown 渲染为 HTML
 * @param {string} source
 * @returns {string}
 */
export function renderMarkdownHtml(source = '') {
  if (!source) return ''
  ensureMarkedConfig()
  try {
    return marked.parse(source)
  } catch (e) {
    return source
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/\n/g, '<br>')
  }
}
