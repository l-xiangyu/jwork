/**
 * 详情面板标签页状态 — 对齐原版 FilesViewer tabReducer
 */

/** @typedef {{ id: string, title: string, file: object, active: boolean, refreshKey: number, dirty: boolean }} DetailTab */

/**
 * @param {object} file
 * @returns {string}
 */
export function resolveTabId(file) {
  if (!file) return ''
  return String(file.id || file.file_id || file.path || file.name || '')
}

/**
 * @param {object} file
 * @returns {string}
 */
export function resolveTabTitle(file) {
  if (!file) return '未命名文件'
  return file.display_filename || file.file_name || file.filename || file.name || '未命名文件'
}

/**
 * @param {object} file
 * @returns {DetailTab}
 */
export function createTabFromFile(file) {
  return {
    id: resolveTabId(file),
    title: resolveTabTitle(file),
    file: { ...file },
    active: true,
    refreshKey: 0,
    dirty: false,
  }
}

/**
 * @param {DetailTab[]} tabs
 * @param {object} file
 * @returns {DetailTab[]}
 */
export function openFileTab(tabs, file) {
  const id = resolveTabId(file)
  if (!id) return tabs

  const existing = tabs.find((t) => t.id === id)
  if (existing) {
    return tabs.map((t) => ({
      ...t,
      active: t.id === id,
      file: t.id === id ? { ...file } : t.file,
    }))
  }

  const newTab = createTabFromFile(file)
  return [...tabs.map((t) => ({ ...t, active: false })), newTab]
}

/**
 * @param {DetailTab[]} tabs
 * @param {string} tabId
 * @returns {DetailTab[]}
 */
export function closeFileTab(tabs, tabId) {
  if (!tabId) return tabs
  const next = tabs.filter((t) => t.id !== tabId)
  if (next.length === 0) return []
  if (next.some((t) => t.active)) return next
  const closedIndex = tabs.findIndex((t) => t.id === tabId)
  const activateIndex = Math.min(closedIndex, next.length - 1)
  return next.map((t, i) => ({ ...t, active: i === activateIndex }))
}

/**
 * @param {DetailTab[]} tabs
 * @param {string} tabId
 * @returns {DetailTab[]}
 */
export function switchToTab(tabs, tabId) {
  return tabs.map((t) => ({ ...t, active: t.id === tabId }))
}

/**
 * @param {DetailTab[]} tabs
 * @param {string} tabId
 * @returns {DetailTab[]}
 */
export function closeOtherTabs(tabs, tabId) {
  return tabs.filter((t) => t.id === tabId).map((t) => ({ ...t, active: true }))
}

/**
 * @param {DetailTab[]} tabs
 * @param {string} tabId
 * @returns {DetailTab[]}
 */
export function closeTabsToRight(tabs, tabId) {
  const index = tabs.findIndex((t) => t.id === tabId)
  if (index < 0) return tabs
  const kept = tabs.slice(0, index + 1)
  if (kept.some((t) => t.active)) return kept
  return kept.map((t, i) => ({ ...t, active: i === kept.length - 1 }))
}

/**
 * @param {DetailTab[]} tabs
 * @param {string} tabId
 * @returns {DetailTab[]}
 */
export function refreshTab(tabs, tabId) {
  return tabs.map((t) => (t.id === tabId ? { ...t, refreshKey: t.refreshKey + 1 } : t))
}

/**
 * 刷新全部已打开标签（对话结束刷预览用）。
 * @param {DetailTab[]} tabs
 * @returns {DetailTab[]}
 */
export function refreshAllTabs(tabs) {
  if (!tabs || !tabs.length) return tabs || []
  return tabs.map((t) => ({ ...t, refreshKey: (t.refreshKey || 0) + 1 }))
}

/**
 * @param {DetailTab[]} tabs
 * @returns {DetailTab | null}
 */
export function getActiveTab(tabs) {
  return tabs.find((t) => t.active) || tabs[0] || null
}

/**
 * @param {DetailTab[]} tabs
 * @returns {boolean}
 */
export function hasDirtyTabs(tabs) {
  return tabs.some((t) => t.dirty)
}
