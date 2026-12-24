import { loadMentionPanelItems } from '@/services/mention/mentionDataService'
import {
  MENTION_CATALOG,
  buildMentionNodeAttrs,
  cycleMentionSelectedIndex,
  getDefaultMentionCategories,
  resolveMentionDisplayLabel,
} from '@/utils/mentionEditor'

const ACTIVATION_WINDOW_MS = 1200 // 保留常量，兼容旧引用；allow 已不再依赖时间窗

function isFolderItem(item) {
  return !!(item && (item.isFolder || item.hasChildren || item.catalog))
}

function isModEnter(event) {
  return !!(event && event.key === 'Enter' && (event.metaKey || event.ctrlKey))
}

function isPrintableKey(event) {
  if (!event || event.metaKey || event.ctrlKey || event.altKey) return false
  if (event.key === 'Enter' || event.key === 'Escape' || event.key === 'Backspace' || event.key === 'Tab') {
    return false
  }
  if (event.key === 'ArrowUp' || event.key === 'ArrowDown' || event.key === 'ArrowLeft' || event.key === 'ArrowRight') {
    return false
  }
  return typeof event.key === 'string' && event.key.length === 1
}

/**
 * @param {object} vm MessageEditor 实例
 */
export function createMentionSuggestion(vm) {
  let suggestionCommand = null
  let savedEditor = null
  let savedRange = null
  /** @type {'typed'|'button'} */
  let openMode = 'typed'
  let lastKeySig = ''
  let outsideBound = false

  function isSelected(item) {
    if (!item) return false
    return vm.mentionSuggestion.selectedItems.indexOf(item.id) !== -1
  }

  function setQuery(query) {
    vm.mentionSuggestion.query = query || ''
    vm.mentionSuggestion.selectedIndex = 0
    refreshItems()
  }

  async function refreshItems() {
    const state = vm.mentionSuggestion
    if (!state.visible) return
    state.loading = true
    try {
      state.items = await loadMentionPanelItems({
        workspaceId: vm.mentionWorkspaceId,
        projectFolder: vm.mentionProjectFolder,
        projectId: vm.mentionProjectId,
        query: state.query,
        catalog: state.catalog,
      })
      if (state.selectedIndex >= state.items.length) {
        state.selectedIndex = Math.max(0, state.items.length - 1)
      }
    } finally {
      state.loading = false
    }
  }

  function buildMentionNodes(items) {
    const content = []
    items.forEach((item) => {
      if (!item || isFolderItem(item)) return
      const attrs = buildMentionNodeAttrs(item)
      if (!attrs) return
      const label = resolveMentionDisplayLabel(item)
      content.push({
        type: 'mention',
        attrs: {
          id: attrs.data.file_id || attrs.data.id || attrs.data.name || item.id,
          label,
          type: attrs.type,
          data: attrs.data,
          mentionSuggestionChar: '@',
        },
      })
    })
    content.push({ type: 'text', text: ' ' })
    return content
  }

  function insertMentions(items) {
    if (!savedEditor || !items || !items.length) return
    const leafItems = items.filter((item) => item && !isFolderItem(item))
    if (!leafItems.length) return

    // 键盘 @ 触发 + 单选：走 TipTap command，正确清掉触发符
    if (
      openMode === 'typed'
      && suggestionCommand
      && leafItems.length === 1
      && !vm.mentionSuggestion.selectedItems.length
    ) {
      const item = leafItems[0]
      const attrs = buildMentionNodeAttrs(item)
      if (!attrs) return
      suggestionCommand({
        id: attrs.data.file_id || attrs.data.id || attrs.data.name || item.id,
        label: resolveMentionDisplayLabel(item),
        type: attrs.type,
        data: attrs.data,
      })
      vm.mentionPanelOpen = true
      closePanel({ restoreFocus: true })
      return
    }

    const content = buildMentionNodes(leafItems)
    if (content.length <= 1) return

    const range = savedRange || {
      from: savedEditor.state.selection.from,
      to: savedEditor.state.selection.to,
    }
    savedEditor.chain().focus().insertContentAt(range, content).run()
    vm.mentionPanelOpen = true
    closePanel({ restoreFocus: true })
  }

  function isInMultiMode() {
    return !!vm.mentionSuggestion.multiMode
  }

  function setMultiMode(on) {
    vm.mentionSuggestion.multiMode = !!on
    if (!on) {
      vm.mentionSuggestion.selectedItems = []
    }
  }

  function enableMultiMode() {
    // 根目录只有「技能/MCP」分类，不支持多选
    if (vm.mentionSuggestion.catalog === MENTION_CATALOG.DEFAULT) return
    vm.mentionSuggestion.multiMode = true
  }

  function canMultiSelect() {
    return vm.mentionSuggestion.catalog !== MENTION_CATALOG.DEFAULT
  }

  function toggleItem(item) {
    if (!item || isFolderItem(item)) return
    enableMultiMode()
    const selected = vm.mentionSuggestion.selectedItems
    const idx = selected.indexOf(item.id)
    if (idx >= 0) {
      selected.splice(idx, 1)
    } else {
      selected.push(item.id)
    }
    vm.mentionSuggestion.selectedItems = selected.slice()
  }

  function confirmSelection() {
    const selectedIds = vm.mentionSuggestion.selectedItems
    if (!selectedIds.length) return
    const idToItem = new Map()
    vm.mentionSuggestion.items.forEach((item) => idToItem.set(item.id, item))
    const items = selectedIds.map((id) => idToItem.get(id)).filter(Boolean)
    insertMentions(items)
  }

  /** 普通 Enter：多选模式只勾选；否则直接插入/进入目录 */
  function insertCurrentOrConfirm() {
    const state = vm.mentionSuggestion
    const item = state.items[state.selectedIndex]
    if (!item) return
    if (isFolderItem(item)) {
      enterFolder(item)
      return
    }
    if (isInMultiMode()) {
      toggleItem(item)
      return
    }
    insertMentions([item])
  }

  /** ⌘↵ / Ctrl+Enter：未开多选则开启；已开则确认插入 */
  function handleModEnter() {
    if (!canMultiSelect()) return
    const state = vm.mentionSuggestion
    if (!isInMultiMode()) {
      enableMultiMode()
      const item = state.items[state.selectedIndex]
      if (item && !isFolderItem(item)) {
        toggleItem(item)
      }
      return
    }
    if (state.selectedItems.length > 0) {
      confirmSelection()
      return
    }
    const item = state.items[state.selectedIndex]
    if (item && !isFolderItem(item)) {
      toggleItem(item)
    }
  }

  function enterFolder(item) {
    if (!item || !item.catalog) return
    setMultiMode(false)
    vm.mentionSuggestion.navigationStack.push({
      catalog: vm.mentionSuggestion.catalog,
      query: vm.mentionSuggestion.query,
    })
    vm.mentionSuggestion.catalog = item.catalog
    vm.mentionSuggestion.query = ''
    vm.mentionSuggestion.selectedIndex = 0
    refreshItems()
    focusSearchSoon()
  }

  function goBack() {
    const stack = vm.mentionSuggestion.navigationStack
    const prev = stack.pop()
    if (!prev) {
      closePanel({ removeTrigger: openMode === 'typed' })
      return
    }
    setMultiMode(false)
    vm.mentionSuggestion.catalog = prev.catalog
    vm.mentionSuggestion.query = prev.query
    vm.mentionSuggestion.selectedIndex = 0
    refreshItems()
    focusSearchSoon()
  }

  function getPanelEl() {
    const panel = vm.$refs && vm.$refs.mentionPanel
    if (!panel) return null
    return panel.$el || panel
  }

  function shouldRestoreFocusAfterOutsideClick(target) {
    if (!target || typeof target.closest !== 'function') return true
    const inEditor = target.closest('.ProseMirror, .editor-wrapper, .editor-content')
    if (inEditor) return true
    const interactive = target.closest('button, a, input, textarea, select, [contenteditable="true"]')
    // 点到别处的按钮/输入框：不抢焦点
    return !interactive
  }

  function onDocMouseDown(e) {
    if (!vm.mentionSuggestion || !vm.mentionSuggestion.visible) return
    const panelEl = getPanelEl()
    if (panelEl && typeof panelEl.contains === 'function' && panelEl.contains(e.target)) {
      return
    }
    // 再点 @ 按钮：先关，交给 openMentionPanel 重新打开，避免抢焦点
    if (e.target && typeof e.target.closest === 'function' && e.target.closest('.at-mention-btn')) {
      closePanel({ removeTrigger: openMode === 'typed', restoreFocus: false })
      return
    }
    closePanel({
      removeTrigger: openMode === 'typed',
      restoreFocus: shouldRestoreFocusAfterOutsideClick(e.target),
    })
  }

  function bindOutsideClose() {
    if (outsideBound || typeof document === 'undefined') return
    document.addEventListener('mousedown', onDocMouseDown, true)
    outsideBound = true
  }

  function unbindOutsideClose() {
    if (!outsideBound || typeof document === 'undefined') return
    document.removeEventListener('mousedown', onDocMouseDown, true)
    outsideBound = false
  }

  function closePanel(options) {
    const opts = options || {}
    const removeTrigger = !!opts.removeTrigger
    const restoreFocus = opts.restoreFocus !== false
    const editorRef = savedEditor || vm.editor

    unbindOutsideClose()

    if (removeTrigger && openMode === 'typed' && editorRef && savedRange) {
      try {
        const { from, to } = savedRange
        if (typeof from === 'number' && typeof to === 'number' && to >= from) {
          editorRef.chain().focus().deleteRange({ from, to }).run()
        }
      } catch (e) {
        // 忽略：文档可能已变化
      }
    }

    vm.closeMentionSuggestion()
    openMode = 'typed'
    suggestionCommand = null
    savedEditor = null
    savedRange = null

    if (restoreFocus && editorRef) {
      vm.$nextTick(() => {
        try {
          editorRef.chain().focus().run()
        } catch (e) {
          // ignore
        }
      })
    }
  }

  function focusSearchSoon() {
    if (typeof vm.focusMentionSearch === 'function') {
      vm.$nextTick(() => vm.focusMentionSearch())
    }
  }

  function clientRectFromEditor(editor, pos) {
    return () => {
      try {
        const coords = editor.view.coordsAtPos(pos)
        return {
          bottom: coords.bottom,
          height: Math.max(1, coords.bottom - coords.top),
          left: coords.left,
          right: coords.right,
          top: coords.top,
          width: Math.max(1, coords.right - coords.left),
        }
      } catch (e) {
        return null
      }
    }
  }

  function openManually() {
    const editor = vm.editor
    if (!editor || !vm.mentionEnabled) return

    openMode = 'button'
    suggestionCommand = null
    savedEditor = editor
    const from = editor.state.selection.from
    savedRange = { from, to: from }

    editor.chain().focus().run()

    vm.mentionSuggestion.visible = true
    vm.mentionSuggestion.openMode = 'button'
    vm.mentionSuggestion.query = ''
    vm.mentionSuggestion.command = null
    vm.mentionSuggestion.clientRect = clientRectFromEditor(editor, from)
    vm.mentionSuggestion.selectedIndex = 0
    vm.mentionSuggestion.selectedItems = []
    vm.mentionSuggestion.multiMode = false
    vm.mentionSuggestion.navigationStack = []
    vm.mentionSuggestion.catalog = MENTION_CATALOG.DEFAULT
    vm.mentionPanelOpen = true
    refreshItems()
    bindOutsideClose()
    focusSearchSoon()
  }

  /**
   * 面板内键盘（搜索框 / 编辑器转发共用）
   * @param {KeyboardEvent} event
   * @returns {boolean} 是否已处理
   */
  function onEditorKeyDown(event) {
    const state = vm.mentionSuggestion
    if (!state.visible || !event) return false

    const sig = `${event.timeStamp}:${event.key}:${event.type}:${event.metaKey}:${event.ctrlKey}`
    if (sig === lastKeySig) return true
    lastKeySig = sig

    if (event.key === 'ArrowUp') {
      state.selectedIndex = cycleMentionSelectedIndex(state.selectedIndex, -1, state.items.length)
      event.preventDefault()
      return true
    }
    if (event.key === 'ArrowDown') {
      state.selectedIndex = cycleMentionSelectedIndex(state.selectedIndex, 1, state.items.length)
      event.preventDefault()
      return true
    }
    if (event.key === 'ArrowLeft') {
      goBack()
      event.preventDefault()
      return true
    }
    if (event.key === 'Escape') {
      closePanel({ removeTrigger: openMode === 'typed' })
      event.preventDefault()
      return true
    }
    if (isModEnter(event)) {
      handleModEnter()
      event.preventDefault()
      return true
    }
    if (event.key === 'Enter' && !event.shiftKey) {
      insertCurrentOrConfirm()
      event.preventDefault()
      return true
    }
    if (event.key === 'Backspace') {
      const tag = event.target && event.target.tagName
      if (tag === 'INPUT' || tag === 'TEXTAREA') return false
      // 搜索框自己处理删字；编辑器焦点时删搜索词
      if (state.query) {
        setQuery(state.query.slice(0, -1))
        event.preventDefault()
        return true
      }
      if (state.navigationStack.length) {
        goBack()
        event.preventDefault()
        return true
      }
      if (openMode === 'button') {
        closePanel()
        event.preventDefault()
        return true
      }
      return false
    }
    if (isPrintableKey(event)) {
      // 焦点在搜索框时由 input 处理；编辑器焦点时写入面板搜索
      const tag = event.target && event.target.tagName
      if (tag === 'INPUT' || tag === 'TEXTAREA') return false
      setQuery(state.query + event.key)
      event.preventDefault()
      return true
    }
    return false
  }

  function selectItem(item, event) {
    if (!item) return
    if (isFolderItem(item) && item.catalog) {
      enterFolder(item)
      return
    }
    // 多选模式 / Ctrl·⌘ 点击：只勾选
    if (isInMultiMode() || (event && (event.metaKey || event.ctrlKey))) {
      toggleItem(item)
      return
    }
    insertMentions([item])
  }

  vm._mentionSuggestionHandlers = {
    back: () => goBack(),
    select: (item, event) => selectItem(item, event),
    hover: (index) => {
      vm.mentionSuggestion.selectedIndex = index
    },
    toggleSelect: (item) => toggleItem(item),
    confirm: () => confirmSelection(),
    enableMultiMode: () => enableMultiMode(),
    openManual: () => openManually(),
    onEditorKeyDown: (event) => onEditorKeyDown(event),
    setQuery: (query) => setQuery(query),
    /** 编辑器内容变化时：键盘 @ 触发符已没了则关掉面板，避免假选中卡住 */
    onEditorDocChange: (editor) => {
      if (!vm.mentionSuggestion.visible) return
      if (vm.mentionSuggestion.openMode !== 'typed') return
      if (!editor) return
      const text = editor.getText() || ''
      if (text.indexOf('@') === -1) {
        closePanel({ restoreFocus: false, removeTrigger: false })
      }
    },
    forceClose: () => closePanel({ restoreFocus: false }),
  }

  return {
    char: '@',
    allowSpaces: true,
    startOfLine: false,
    items: () => getDefaultMentionCategories({
      includeProjectFiles: !!(vm.mentionProjectId),
    }),
    allow: ({ editor, range }) => {
      if (!vm.mentionEnabled) return false
      // 按钮打开的面板占用中，不要再被键盘 @ 抢触发
      if (vm.mentionSuggestion.visible && vm.mentionSuggestion.openMode === 'button') {
        return false
      }
      const storage = editor.storage.mention || {}
      if (storage.enabled === false) return false
      // TipTap 已匹配到 @ 时直接放行，并同步位置（避免全选删除后旧 pos 导致再次 @ 失败）
      storage.lastAtInputAt = Date.now()
      storage.lastAtInputPos = range.from
      return true
    },
    render: () => ({
      onStart: (props) => {
        openMode = 'typed'
        suggestionCommand = props.command
        savedEditor = props.editor
        savedRange = props.range
        vm.mentionSuggestion.visible = true
        vm.mentionSuggestion.openMode = 'typed'
        vm.mentionSuggestion.query = ''
        vm.mentionSuggestion.command = props.command
        vm.mentionSuggestion.clientRect = props.clientRect
        vm.mentionSuggestion.selectedIndex = 0
        vm.mentionSuggestion.selectedItems = []
        vm.mentionSuggestion.multiMode = false
        vm.mentionSuggestion.navigationStack = []
        vm.mentionSuggestion.catalog = MENTION_CATALOG.DEFAULT
        vm.mentionPanelOpen = true
        if (props.editor && props.editor.storage && props.editor.storage.mention) {
          props.editor.storage.mention.lastAtInputAt = Date.now()
          props.editor.storage.mention.lastAtInputPos = props.range.from
        }
        refreshItems()
        bindOutsideClose()
        focusSearchSoon()
      },
      onUpdate: (props) => {
        if (vm.mentionSuggestion.openMode === 'button') return
        suggestionCommand = props.command
        savedEditor = props.editor
        savedRange = props.range
        vm.mentionSuggestion.command = props.command
        vm.mentionSuggestion.clientRect = props.clientRect
        // 搜索由面板自管，不把 TipTap query 写回（避免覆盖面板输入）
      },
      onKeyDown: (props) => {
        return onEditorKeyDown(props.event)
      },
      onExit: () => {
        if (vm.mentionSuggestion.openMode === 'button') return
        // TipTap 自己退出时面板可能已关；仍走 closePanel 做清理解绑 + 回焦
        if (!vm.mentionSuggestion.visible) {
          unbindOutsideClose()
          return
        }
        closePanel({ restoreFocus: true })
      },
    }),
  }
}

export default createMentionSuggestion
