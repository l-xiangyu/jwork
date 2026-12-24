/**
 * 文件树搜索过滤 — 对齐原版 TopicFilesButton 搜索模式逻辑
 */

/**
 * 将扁平文件列表合并为树形结构
 * @param {Array<{name:string, path:string, dir?:boolean, children?:Array}>} roots
 * @param {Array<{name:string, path:string, dir?:boolean}>} extraFiles
 */
export function mergeFilesIntoTree(roots, extraFiles) {
  const tree = cloneNodes(roots || [])
  ;(extraFiles || []).forEach((file) => {
    if (!file || !file.path) return
    insertPath(tree, file.path, file)
  })
  return tree
}

function cloneNodes(nodes) {
  return nodes.map((n) => ({
    ...n,
    children: n.children ? cloneNodes(n.children) : undefined,
  }))
}

function insertPath(roots, fullPath, file) {
  const parts = fullPath.split('/').filter(Boolean)
  if (!parts.length) return
  let current = roots
  let builtPath = ''
  for (let i = 0; i < parts.length; i++) {
    const part = parts[i]
    builtPath = builtPath ? `${builtPath}/${part}` : part
    const isLast = i === parts.length - 1
    let node = current.find((n) => n.name === part)
    if (!node) {
      node = {
        name: part,
        path: builtPath,
        dir: !isLast || Boolean(file.dir),
        children: !isLast || file.dir ? [] : undefined,
      }
      current.push(node)
      current.sort(sortNodes)
    }
    if (!isLast) {
      if (!node.children) node.children = []
      node.dir = true
      current = node.children
    } else if (!file.dir) {
      Object.assign(node, { ...file, name: part, path: fullPath })
      node.dir = false
      delete node.children
    }
  }
}

function sortNodes(a, b) {
  if (a.dir !== b.dir) return a.dir ? -1 : 1
  return a.name.localeCompare(b.name)
}

/**
 * 按关键词过滤文件树，返回过滤后树与需展开的文件夹路径
 */
export function filterFileTree(nodes, query) {
  const trimmed = (query || '').trim()
  if (!trimmed) {
    return { nodes: nodes || [], expandedPaths: [] }
  }
  const q = trimmed.toLowerCase()
  const expandedPaths = []

  function walk(node) {
    const nameMatch = node.name.toLowerCase().includes(q)
    if (node.dir && node.children && node.children.length) {
      const filteredChildren = node.children.map(walk).filter(Boolean)
      if (nameMatch || filteredChildren.length > 0) {
        if (filteredChildren.length > 0) expandedPaths.push(node.path)
        return { ...node, children: filteredChildren }
      }
      return nameMatch ? { ...node, children: [] } : null
    }
    return nameMatch ? { ...node } : null
  }

  const filtered = (nodes || []).map(walk).filter(Boolean)
  return { nodes: filtered, expandedPaths }
}

/**
 * 将文件名拆分为高亮片段
 * @returns {Array<{text:string, match:boolean}>}
 */
export function splitHighlight(text, query) {
  const trimmed = (query || '').trim()
  if (!trimmed || !text) return [{ text: text || '', match: false }]
  const lowerText = text.toLowerCase()
  const lowerQuery = trimmed.toLowerCase()
  const idx = lowerText.indexOf(lowerQuery)
  if (idx < 0) return [{ text, match: false }]
  const parts = []
  if (idx > 0) parts.push({ text: text.slice(0, idx), match: false })
  parts.push({ text: text.slice(idx, idx + trimmed.length), match: true })
  if (idx + trimmed.length < text.length) {
    parts.push({ text: text.slice(idx + trimmed.length), match: false })
  }
  return parts
}
