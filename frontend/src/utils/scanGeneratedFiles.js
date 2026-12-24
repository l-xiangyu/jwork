/**
 * 从工具结果 / 助手回复中扫描 workspace 产出路径。
 * <p>
 * 注意：工具 JSON 里大量出现通用键 {@code "path"}（如 spill 的 array_hints.path=rows），
 * 不得一律当成工作区文件；只登记「像真实文件路径」的值。
 */

/**
 * 是否像可展示的工作区文件路径（须有后缀；禁止 .. / 绝对路径）。
 * @param {string} path
 * @returns {boolean}
 */
export function isPlausibleWorkspaceFilePath(path) {
  if (path == null || typeof path !== 'string') return false
  const p = path.trim()
  if (!p) return false
  if (p.includes('..') || p.startsWith('/') || p.includes('\\') || p.includes('\0')) {
    return false
  }
  const parts = p.split('/').filter(Boolean)
  if (!parts.length) return false
  const base = parts[parts.length - 1]
  // 无后缀单名（如 JSON 字段 rows）不是工作区文件
  if (!base.includes('.')) return false
  // 后缀至少 1 字符；禁止以点结尾
  const dot = base.lastIndexOf('.')
  if (dot <= 0 || dot === base.length - 1) return false
  return true
}

/**
 * @param {string|object} text
 * @param {(path: string, name?: string) => void} register
 */
export function scanTextForGeneratedFiles(text, register) {
  if (!text || typeof register !== 'function') return
  const str = typeof text === 'string' ? text : JSON.stringify(text)
  const safeRegister = (path, name) => {
    if (!isPlausibleWorkspaceFilePath(path)) return
    register(path, name)
  }
  const patterns = [
    /slides\/[a-zA-Z0-9_\-\u4e00-\u9fff./]+\.pptx/g,
    /slides\/[a-zA-Z0-9_\-\u4e00-\u9fff./]+\/index\.html/g,
    /slides\/[a-zA-Z0-9_\-\u4e00-\u9fff./]+\/[a-zA-Z0-9_\-\u4e00-\u9fff.]+\.html/g,
    /documents\/[a-zA-Z0-9_\-\u4e00-\u9fff./]+\.docx/g,
    /[a-zA-Z0-9_\-\u4e00-\u9fff/]+\/poster\.html/g,
    /(?:^|[\s"'])([a-zA-Z0-9_\-\u4e00-\u9fff]+\.html)(?=[\s"']|$)/g,
    /chat\/[a-zA-Z0-9_\-./]+\.[a-zA-Z0-9]+/g,
    /"file"\s*:\s*"([^"]+)"/g,
    /"path"\s*:\s*"([^"]+)"/g,
    /"project"\s*:\s*"(slides\/[^"]+)"/g,
  ]
  patterns.forEach((pat, idx) => {
    let m
    if (idx === 7 || idx === 8) {
      while ((m = pat.exec(str)) !== null) {
        safeRegister(m[1], null)
      }
    } else if (idx === 9) {
      while ((m = pat.exec(str)) !== null) {
        safeRegister(m[1] + '/index.html', null)
      }
    } else if (idx === 5) {
      while ((m = pat.exec(str)) !== null) {
        const name = m[1]
        if (name !== 'index.html') safeRegister(name, null)
      }
    } else {
      const matches = str.match(pat)
      if (matches) {
        matches.forEach((p) => safeRegister(p, null))
      }
    }
  })
}

/**
 * @param {object[]} messages
 * @param {(path: string, name?: string) => void} register
 */
export function scanMessagesForGeneratedFiles(messages, register) {
  ;(messages || []).forEach((msg) => {
    if (!msg) return
    if (msg.role === 'assistant' && msg.content) {
      scanTextForGeneratedFiles(msg.content, register)
    }
    if (msg.role === 'tool' && msg.tool && msg.tool.detail) {
      const data = msg.tool.detail.data
      if (data && data.result) {
        scanTextForGeneratedFiles(data.result, register)
      }
    }
  })
}
