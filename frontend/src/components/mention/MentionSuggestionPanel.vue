<template>
  <div
    v-if="visible"
    class="mention-suggestion-panel"
    data-testid="mention-suggestion-panel"
    @mousedown.prevent
  >
    <div class="mention-panel-header">
      <button
        type="button"
        class="mention-back-btn"
        title="返回上一层"
        @mousedown.prevent="$emit('back')"
      >
        ←
      </button>
      <div class="mention-search-wrap" @mousedown.stop>
        <span class="mention-search-icon" aria-hidden="true">⌕</span>
        <input
          ref="searchInput"
          class="mention-search-input"
          type="text"
          :value="query"
          placeholder="搜索"
          autocomplete="off"
          @input="onSearchInput"
          @keydown="onSearchKeydown"
        />
      </div>
      <button
        v-if="allowMultiSelect"
        type="button"
        class="mention-multi-hint"
        :class="{ 'is-on': multiMode }"
        :title="multiHintTitle"
        @mousedown.prevent="$emit('enable-multi')"
      >
        {{ multiHintLabel }}
      </button>
    </div>

    <div v-if="loading" class="mention-panel-loading">加载中…</div>
    <template v-else>
      <div class="mention-panel-body">
        <div v-if="sectionTitle" class="mention-section-title">{{ sectionTitle }}</div>
        <div v-if="!items.length" class="mention-panel-empty">无匹配内容</div>
        <ul v-else class="mention-panel-list" role="listbox">
          <li
            v-for="(item, index) in items"
            :key="item.id || `${item.type}-${item.name}-${index}`"
            class="mention-panel-item"
            :class="{
              active: index === selectedIndex,
              checked: isSelected(item),
            }"
            role="option"
            :aria-selected="index === selectedIndex"
            @mouseenter="$emit('hover', index)"
            @mousedown.prevent="onItemMouseDown(item, $event)"
          >
            <span v-if="showCheck(item)" class="mention-item-check">
              <span v-if="isSelected(item)" class="mention-check-icon">✓</span>
            </span>
            <span class="mention-item-icon" aria-hidden="true">{{ item.icon || defaultIcon(item) }}</span>
            <span class="mention-item-body">
              <span class="mention-item-name-row">
                <span class="mention-item-name">{{ itemDisplayName(item) }}</span>
                <span v-if="itemSlug(item)" class="mention-item-slug">{{ itemSlug(item) }}</span>
              </span>
              <span v-if="itemSubtitle(item)" class="mention-item-sub">{{ itemSubtitle(item) }}</span>
            </span>
            <span v-if="itemBadge(item)" class="mention-item-badge">{{ itemBadge(item) }}</span>
            <span v-if="isFolder(item)" class="mention-item-arrow">›</span>
          </li>
        </ul>
      </div>

      <div v-if="allowMultiSelect && multiMode && selectedCount" class="mention-panel-confirm">
        <button type="button" class="mention-confirm-btn" @mousedown.prevent="$emit('confirm')">
          插入 {{ selectedCount }} 项 · {{ confirmShortcut }}
        </button>
      </div>

      <div class="mention-panel-footer">
        <span><kbd>↓</kbd><kbd>↑</kbd> 切换</span>
        <span v-if="allowMultiSelect && multiMode"><kbd>↵</kbd> 勾选</span>
        <span v-else><kbd>↵</kbd> 确认</span>
        <span v-if="allowMultiSelect && multiMode"><kbd>{{ confirmKbd }}</kbd> 插入</span>
        <span><kbd>←</kbd> 返回</span>
      </div>
    </template>
  </div>
</template>

<script>
import { MENTION_CATALOG } from '@/utils/mentionEditor'

function detectWindows() {
  const p = typeof navigator !== 'undefined' ? navigator.platform : ''
  return String(p).indexOf('Win') !== -1
}

export default {
  name: 'MentionSuggestionPanel',
  props: {
    visible: { type: Boolean, default: false },
    items: { type: Array, default: () => [] },
    selectedIndex: { type: Number, default: 0 },
    loading: { type: Boolean, default: false },
    navigationStack: { type: Array, default: () => [] },
    catalog: { type: String, default: MENTION_CATALOG.DEFAULT },
    selectedItems: { type: Array, default: () => [] },
    query: { type: String, default: '' },
    multiMode: { type: Boolean, default: false },
  },
  data() {
    return {
      isWindows: detectWindows(),
    }
  },
  computed: {
    confirmShortcut() {
      return this.isWindows ? 'Ctrl+Enter' : '⌘↵'
    },
    confirmKbd() {
      return this.isWindows ? 'Ctrl↵' : '⌘↵'
    },
    multiHintLabel() {
      if (this.multiMode) {
        return this.isWindows ? '多选中 · Ctrl+Enter 插入' : '多选中 · ⌘↵ 插入'
      }
      return this.isWindows ? '多选 (Ctrl+Enter)' : '多选 (⌘↵)'
    },
    multiHintTitle() {
      if (this.multiMode) {
        return this.isWindows
          ? '已开启多选：Enter 勾选，Ctrl+Enter 插入'
          : '已开启多选：Enter 勾选，⌘↵ 插入'
      }
      return this.isWindows
        ? '点击或 Ctrl+Enter 开启多选'
        : '点击或 ⌘↵ 开启多选'
    },
    sectionTitle() {
      if (this.query) return '搜索结果'
      if (this.catalog === MENTION_CATALOG.SKILLS) return '技能'
      if (this.catalog === MENTION_CATALOG.MCP) return 'MCP'
      if (this.catalog === MENTION_CATALOG.PROJECT_FILES) return '项目文件'
      return ''
    },
    selectedCount() {
      return this.selectedItems.length
    },
    /** 根目录（技能/MCP 分类）不展示多选 */
    allowMultiSelect() {
      return this.catalog !== MENTION_CATALOG.DEFAULT
    },
  },
  watch: {
    visible(val) {
      if (val) this.focusSearch()
    },
  },
  methods: {
    focusSearch() {
      this.$nextTick(() => {
        const el = this.$refs.searchInput
        if (el && typeof el.focus === 'function') {
          el.focus()
          if (typeof el.select === 'function' && this.query) {
            const len = el.value ? el.value.length : 0
            el.setSelectionRange(len, len)
          }
        }
      })
    },
    onSearchInput(e) {
      this.$emit('update:query', e.target.value)
    },
    onSearchKeydown(e) {
      this.$emit('search-keydown', e)
    },
    onItemMouseDown(item, event) {
      this.$emit('select', item, event)
    },
    defaultIcon(item) {
      if (item && item.isFolder) return '📁'
      if (item && item.type === 'mcp') return '🔌'
      if (item && item.type === 'skill') return '✨'
      return '📄'
    },
    itemDisplayName(item) {
      if (item.type === 'skill' && item.data) {
        return item.data.nameCn || item.name || item.data.name || '技能'
      }
      return item.name
    },
    itemSlug(item) {
      if (!item || !item.data) return ''
      if (item.type === 'skill' && item.data.name) {
        const cn = item.data.nameCn || ''
        if (cn && cn !== item.data.name) return item.data.name
      }
      return ''
    },
    itemSubtitle(item) {
      if (!item) return ''
      if (item.type === 'skill') return ''
      if (item.path) return item.path
      const data = item.data || {}
      return data.description || data.relative_file_path || ''
    },
    itemBadge(item) {
      if (!item) return ''
      if (item.badge) return item.badge
      if (item.type === 'skill') return '技能'
      if (item.type === 'mcp') return 'MCP'
      return ''
    },
    isFolder(item) {
      return !!(item && (item.isFolder || item.hasChildren || item.catalog))
    },
    showCheck(item) {
      return this.multiMode && !this.isFolder(item)
    },
    isSelected(item) {
      if (!item) return false
      return this.selectedItems.indexOf(item.id) !== -1
    },
  },
}
</script>

<style scoped>
.mention-suggestion-panel {
  min-width: 320px;
  max-width: 420px;
  max-height: 360px;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  background: #fff;
  border: 1px solid #e5e7eb;
  border-radius: 12px;
  box-shadow: 0 8px 24px rgba(15, 23, 42, 0.12);
  z-index: 2000;
}
.mention-panel-header {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 10px;
  border-bottom: 1px solid #f0f0f0;
  flex-shrink: 0;
}
.mention-back-btn {
  border: none;
  background: transparent;
  color: #666;
  cursor: pointer;
  padding: 2px 6px;
  font-size: 14px;
  line-height: 1;
  border-radius: 6px;
}
.mention-back-btn:hover {
  background: #f3f4f6;
  color: #333;
}
.mention-search-wrap {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 6px;
  background: #f5f6f8;
  border-radius: 8px;
  padding: 6px 10px;
}
.mention-search-icon {
  color: #9ca3af;
  font-size: 13px;
  line-height: 1;
}
.mention-search-input {
  flex: 1;
  min-width: 0;
  border: none;
  outline: none;
  background: transparent;
  font-size: 13px;
  color: #111827;
  line-height: 1.4;
}
.mention-multi-hint {
  flex-shrink: 0;
  border: 1px solid #e5e7eb;
  background: #fff;
  border-radius: 6px;
  padding: 4px 8px;
  font-size: 12px;
  color: #6b7280;
  white-space: nowrap;
  cursor: pointer;
  line-height: 1.3;
}
.mention-multi-hint:hover {
  border-color: #c4b5fd;
  color: #7c5cfc;
}
.mention-multi-hint.is-on {
  border-color: #7c5cfc;
  background: rgba(124, 92, 252, 0.08);
  color: #7c5cfc;
}
.mention-section-title {
  padding: 8px 12px 4px;
  font-size: 12px;
  color: #9ca3af;
}
.mention-panel-body {
  flex: 1;
  overflow-y: auto;
  min-height: 0;
}
.mention-panel-loading,
.mention-panel-empty {
  padding: 16px 12px;
  font-size: 13px;
  color: #999;
}
.mention-panel-list {
  list-style: none;
  margin: 0;
  padding: 4px 6px 8px;
}
.mention-panel-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 10px;
  border-radius: 8px;
  cursor: pointer;
  font-size: 13px;
  color: #333;
}
.mention-panel-item:hover,
.mention-panel-item.active {
  background: #f3f4f6;
}
/* 已勾选：不要背景色，只靠前面对勾 */
.mention-panel-item.checked {
  background: transparent;
}
.mention-panel-item.checked.active,
.mention-panel-item.checked:hover {
  background: #f3f4f6;
}
.mention-item-check {
  flex-shrink: 0;
  width: 16px;
  height: 16px;
  display: flex;
  align-items: center;
  justify-content: center;
  border: 1.5px solid #ccc;
  border-radius: 4px;
}
.mention-panel-item.checked .mention-item-check {
  border-color: #7c5cfc;
  background: #7c5cfc;
}
.mention-check-icon {
  color: #fff;
  font-size: 11px;
  line-height: 1;
}
.mention-item-icon {
  flex-shrink: 0;
  width: 18px;
  text-align: center;
}
.mention-item-body {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.mention-item-name-row {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}
.mention-item-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-weight: 500;
}
.mention-item-slug {
  flex-shrink: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 11px;
  color: #9ca3af;
  background: #f3f4f6;
  border-radius: 999px;
  padding: 1px 6px;
}
.mention-item-sub {
  font-size: 11px;
  color: #999;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.mention-item-badge {
  flex-shrink: 0;
  font-size: 11px;
  color: #9ca3af;
}
.mention-item-arrow {
  flex-shrink: 0;
  color: #bbb;
}
.mention-panel-confirm {
  flex-shrink: 0;
  padding: 6px 10px;
  border-top: 1px solid #f0f0f0;
  display: flex;
  justify-content: flex-end;
}
.mention-confirm-btn {
  border: none;
  background: #7c5cfc;
  color: #fff;
  cursor: pointer;
  padding: 5px 14px;
  border-radius: 6px;
  font-size: 12px;
  line-height: 1.4;
}
.mention-confirm-btn:hover {
  background: #6a4de6;
}
.mention-panel-footer {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 6px 12px;
  border-top: 1px solid #f0f0f0;
  background: #fafafa;
  font-size: 11px;
  color: #9ca3af;
}
.mention-panel-footer kbd {
  display: inline-block;
  min-width: 14px;
  padding: 0 4px;
  margin-right: 2px;
  border: 1px solid #e5e7eb;
  border-radius: 4px;
  background: #fff;
  font-size: 10px;
  line-height: 16px;
  text-align: center;
  color: #6b7280;
}
</style>
