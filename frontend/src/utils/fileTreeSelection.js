/**
 * 文件树多选状态 — 对齐原版 TopicFilesButton 选择模式
 */

/** 收集所有可选文件（叶子节点） */
export function collectAllFiles(nodes) {
  const files = []
  function walk(node) {
    if (node.dir && node.children && node.children.length) {
      node.children.forEach(walk)
    } else if (!node.dir) {
      files.push(node)
    }
  }
  ;(nodes || []).forEach(walk)
  return files
}

/**
 * 节点复选框状态
 * @returns {{ checked: boolean, indeterminate: boolean }}
 */
export function getNodeCheckState(node, selectedPaths) {
  if (!node.dir) {
    return {
      checked: Boolean(selectedPaths[node.path]),
      indeterminate: false,
    }
  }
  const descendants = collectAllFiles([node])
  if (!descendants.length) {
    return { checked: false, indeterminate: false }
  }
  const selectedCount = descendants.filter((f) => selectedPaths[f.path]).length
  if (selectedCount === 0) return { checked: false, indeterminate: false }
  if (selectedCount === descendants.length) return { checked: true, indeterminate: false }
  return { checked: false, indeterminate: true }
}

/** 切换节点选中态，返回新的 path -> true 映射 */
export function toggleNodeSelection(node, selectedPaths, select) {
  const next = { ...selectedPaths }
  if (node.dir) {
    collectAllFiles([node]).forEach((f) => {
      if (select) next[f.path] = true
      else delete next[f.path]
    })
  } else if (select) {
    next[node.path] = true
  } else {
    delete next[node.path]
  }
  return next
}

/** 全选 */
export function selectAllFiles(nodes) {
  const next = {}
  collectAllFiles(nodes).forEach((f) => {
    next[f.path] = true
  })
  return next
}

/** 反选 */
export function invertFileSelection(nodes, selectedPaths) {
  const next = { ...selectedPaths }
  collectAllFiles(nodes).forEach((f) => {
    if (next[f.path]) delete next[f.path]
    else next[f.path] = true
  })
  return next
}

/** 根据选中映射返回文件节点列表 */
export function getSelectedFileNodes(nodes, selectedPaths) {
  return collectAllFiles(nodes).filter((f) => selectedPaths[f.path])
}

/** 统计选中数量 */
export function countSelectedFiles(nodes, selectedPaths) {
  return getSelectedFileNodes(nodes, selectedPaths).length
}
