/**
 * 详情面板编辑工具栏 — 对齐原版 EditToolbar / FileEditButtons 可见性规则
 */

/** 支持在线编辑的文件预览类型 */
const EDITABLE_TYPES = new Set(['text', 'markdown', 'code', 'html'])

/** 支持导出下拉（源文件 / PDF 分页 / PDF 整页）的类型 */
const EXPORT_TYPES = new Set(['text', 'markdown', 'html', 'slides'])

/**
 * 是否支持编辑工具栏
 * @param {string} previewType
 * @param {{ allowEdit?: boolean, isNewestFileVersion?: boolean }} opts
 */
export function supportsEditToolbar(previewType, opts = {}) {
  const { allowEdit = true, isNewestFileVersion = true } = opts
  if (!allowEdit || !isNewestFileVersion) return false
  return EDITABLE_TYPES.has(previewType)
}

/**
 * 是否支持导出菜单
 * @param {string} previewType
 */
export function supportsExportMenu(previewType) {
  return EXPORT_TYPES.has(previewType)
}

/**
 * 解析编辑工具栏可见按钮
 * @param {string} previewType
 * @param {{ isEditMode?: boolean, allowEdit?: boolean, isNewestFileVersion?: boolean }} opts
 * @returns {string[]}
 */
export function resolveEditToolbarActions(previewType, opts = {}) {
  const { isEditMode = false, allowEdit = true, isNewestFileVersion = true } = opts
  if (!supportsEditToolbar(previewType, { allowEdit, isNewestFileVersion })) {
    return []
  }

  const actions = []
  if (isEditMode) {
    actions.push('save', 'saveAndExit', 'cancel')
  } else {
    actions.push('edit')
  }
  return actions
}

/**
 * AI 编辑菜单项（对齐原版 useAIEdit 基础项，插入 @文件 到对话）
 * @param {{ fileName?: string, filePath?: string }} file
 * @returns {Array<{ key: string, label: string, description: string, prompt: string }>}
 */
export function buildAiEditMenuItems(file = {}) {
  const name = file.fileName || file.name || '当前文件'
  const path = file.filePath || file.path || ''
  const mention = path ? `@${path}` : `@${name}`
  return [
    {
      key: 'optimize',
      label: '优化内容',
      description: '让 AI 优化当前文档的表达与结构',
      prompt: `请阅读 ${mention} 并优化其内容，保持原意不变。`,
    },
    {
      key: 'translate',
      label: '翻译',
      description: '将文档翻译为目标语言',
      prompt: `请阅读 ${mention} 并将其翻译为中文。`,
    },
    {
      key: 'summarize',
      label: '总结',
      description: '生成文档摘要',
      prompt: `请阅读 ${mention} 并生成简明摘要。`,
    },
    {
      key: 'proofread',
      label: '校对',
      description: '检查语法与错别字',
      prompt: `请阅读 ${mention} 并校对语法与错别字。`,
    },
  ]
}

/**
 * 导出菜单项
 * @param {string} previewType
 * @returns {Array<{ key: string, label: string }>}
 */
export function buildExportMenuItems(previewType) {
  const items = [{ key: 'source', label: '导出源文件' }]
  if (previewType === 'text' || previewType === 'markdown' || previewType === 'html') {
    items.push(
      { key: 'pdf-slice', label: '导出 PDF（分页）' },
      { key: 'pdf-full', label: '导出 PDF（整页）' },
    )
  }
  if (previewType === 'slides') {
    items.push({ key: 'pptx', label: '导出 PPTX' })
  }
  return items
}
