import hljs from 'highlight.js/lib/common'

/**
 * 对代码进行语法高亮，返回 HTML 字符串
 * @param {string} code
 * @param {string} [language]
 * @returns {string}
 */
export function highlightCode(code = '', language = '') {
  const lang = (language || '').toLowerCase()
  if (lang && lang !== 'plaintext' && hljs.getLanguage(lang)) {
    try {
      return hljs.highlight(code, { language: lang }).value
    } catch (e) {
      /* fall through */
    }
  }
  try {
    return hljs.highlightAuto(code).value
  } catch (e) {
    return code
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
  }
}
