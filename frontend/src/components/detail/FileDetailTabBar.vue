<template>
  <div
    class="file-detail-tab-bar"
    data-testid="file-detail-tab-bar"
    @contextmenu="onBarContextMenu"
  >
    <div ref="scrollEl" class="tab-scroll" data-testid="tab-scroll">
      <file-detail-tab-item
        v-for="tab in tabs"
        :key="tab.id"
        :tab="tab"
        :is-active="tab.id === activeTabId"
        @select="$emit('select', $event)"
        @close="$emit('close', $event)"
        @contextmenu="onTabContextMenu"
      />
    </div>

    <!-- 溢出菜单 ☰ -->
    <div class="tab-bar-actions">
      <div v-click-outside="closeOverflow" class="overflow-wrap">
        <button
          type="button"
          class="tab-action-btn"
          title="全部标签"
          data-testid="tab-overflow-button"
          @click="overflowOpen = !overflowOpen"
        >
          <svg viewBox="0 0 18 18" width="18" height="18" fill="none" stroke="currentColor" stroke-width="1.5">
            <path d="M3 5h12M3 9h12M3 13h12" stroke-linecap="round"/>
          </svg>
        </button>
        <div v-if="overflowOpen" class="overflow-panel" data-testid="tab-overflow-panel">
          <div
            v-for="tab in tabs"
            :key="'overflow-' + tab.id"
            class="overflow-item"
            @click="onOverflowSelect(tab.id)"
          >
            <file-tree-type-icon :node="tab.file" />
            <span class="overflow-title">{{ tab.title }}</span>
            <button
              type="button"
              class="overflow-close"
              aria-label="关闭"
              @click.stop="$emit('close', tab.id)"
            >
              <svg viewBox="0 0 12 12" width="12" height="12" fill="none" stroke="currentColor" stroke-width="1.5">
                <path d="M2 2l8 8M10 2L2 10" stroke-linecap="round"/>
              </svg>
            </button>
          </div>
        </div>
      </div>

      <!-- 关闭所有 -->
      <button
        type="button"
        class="tab-action-btn"
        title="关闭所有标签"
        data-testid="tab-close-all-button"
        @click="$emit('close-all')"
      >
        <svg viewBox="0 0 16 16" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.5">
          <path d="M4 4l8 8M12 4l-8 8" stroke-linecap="round"/>
        </svg>
      </button>
    </div>

    <!-- 右键菜单 -->
    <div
      v-if="contextMenu.visible"
      class="tab-context-menu"
      data-testid="tab-context-menu"
      :style="{ left: contextMenu.x + 'px', top: contextMenu.y + 'px' }"
    >
      <button type="button" class="ctx-item" data-testid="ctx-refresh" @click="emitCtx('refresh')">刷新标签</button>
      <button type="button" class="ctx-item" data-testid="ctx-close" @click="emitCtx('close')">关闭</button>
      <button
        type="button"
        class="ctx-item"
        data-testid="ctx-close-others"
        :disabled="tabs.length <= 1"
        @click="emitCtx('close-others')"
      >关闭其他</button>
      <button
        type="button"
        class="ctx-item"
        data-testid="ctx-close-right"
        :disabled="!hasTabsToRight"
        @click="emitCtx('close-right')"
      >关闭右侧所有</button>
      <button type="button" class="ctx-item" data-testid="ctx-close-all" @click="emitCtx('close-all')">关闭全部</button>
    </div>
  </div>
</template>

<script>
import FileDetailTabItem from './FileDetailTabItem.vue'
import FileTreeTypeIcon from '@/components/file-tree/FileTreeTypeIcon.vue'

export default {
  name: 'FileDetailTabBar',
  components: { FileDetailTabItem, FileTreeTypeIcon },
  directives: {
    clickOutside: {
      bind(el, binding) {
        el._clickOutside = (e) => {
          if (!el.contains(e.target)) binding.value(e)
        }
        document.addEventListener('click', el._clickOutside)
      },
      unbind(el) {
        document.removeEventListener('click', el._clickOutside)
      },
    },
  },
  props: {
    tabs: { type: Array, default: () => [] },
    activeTabId: { type: String, default: '' },
  },
  data() {
    return {
      overflowOpen: false,
      contextMenu: { visible: false, x: 0, y: 0, tabId: null },
    }
  },
  computed: {
    hasTabsToRight() {
      if (!this.contextMenu.tabId) return false
      const idx = this.tabs.findIndex((t) => t.id === this.contextMenu.tabId)
      return idx >= 0 && idx < this.tabs.length - 1
    },
  },
  mounted() {
    document.addEventListener('click', this.hideContextMenu)
    document.addEventListener('contextmenu', this.hideContextMenuUnlessTab)
  },
  beforeDestroy() {
    document.removeEventListener('click', this.hideContextMenu)
    document.removeEventListener('contextmenu', this.hideContextMenuUnlessTab)
  },
  methods: {
    closeOverflow() {
      this.overflowOpen = false
    },
    onOverflowSelect(tabId) {
      this.$emit('select', tabId)
      this.overflowOpen = false
    },
    onTabContextMenu(e, tabId) {
      this.contextMenu = { visible: true, x: e.clientX, y: e.clientY, tabId }
    },
    onBarContextMenu(e) {
      const el = e.target.closest('[data-tab-id]')
      if (el) return
      this.hideContextMenu()
    },
    hideContextMenu() {
      this.contextMenu = { visible: false, x: 0, y: 0, tabId: null }
    },
    hideContextMenuUnlessTab(e) {
      const el = e.target.closest('[data-tab-id]')
      if (el && this.contextMenu.visible) return
      if (!el) this.hideContextMenu()
    },
    emitCtx(action) {
      const tabId = this.contextMenu.tabId
      this.hideContextMenu()
      if (!tabId) return
      this.$emit('context-action', { action, tabId })
    },
    scrollActiveIntoView(activeId) {
      const container = this.$refs.scrollEl
      if (!container || !activeId) return
      const el = container.querySelector(`[data-tab-id="${activeId}"]`)
      if (!el) return
      const target = el.offsetLeft - container.offsetWidth / 2 + el.offsetWidth / 2
      if (typeof container.scrollTo === 'function') {
        container.scrollTo({ left: Math.max(0, target), behavior: 'smooth' })
      } else {
        container.scrollLeft = Math.max(0, target)
      }
    },
  },
  watch: {
    activeTabId(id) {
      this.$nextTick(() => this.scrollActiveIntoView(id))
    },
  },
}
</script>

<style scoped>
.file-detail-tab-bar {
  position: relative;
  display: flex;
  align-items: center;
  height: 44px;
  min-height: 44px;
  background: #f4f4f5;
  border-bottom: 1px solid #e8e8ec;
  flex-shrink: 0;
}
.tab-scroll {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 2px;
  overflow-x: auto;
  overflow-y: hidden;
  padding: 0 4px;
  scrollbar-width: none;
}
.tab-scroll::-webkit-scrollbar {
  display: none;
}
.tab-bar-actions {
  display: flex;
  align-items: center;
  gap: 2px;
  padding: 0 4px;
  flex-shrink: 0;
}
.tab-action-btn {
  width: 28px;
  height: 28px;
  border: none;
  border-radius: 6px;
  background: transparent;
  color: #555;
  cursor: pointer;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}
.tab-action-btn:hover {
  background: rgba(0, 0, 0, 0.08);
}
.overflow-wrap {
  position: relative;
}
.overflow-panel {
  position: absolute;
  top: calc(100% + 4px);
  right: 0;
  z-index: 100;
  width: 180px;
  max-height: 300px;
  overflow-y: auto;
  background: #fff;
  border: 1px solid #e5e5ea;
  border-radius: 8px;
  box-shadow: 0 4px 16px rgba(0, 0, 0, 0.12);
  padding: 4px;
}
.overflow-item {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 6px 8px;
  border-radius: 6px;
  cursor: pointer;
  font-size: 12px;
}
.overflow-item:hover {
  background: rgba(0, 0, 0, 0.05);
}
.overflow-title {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: #333;
}
.overflow-close {
  width: 16px;
  height: 16px;
  padding: 0;
  border: none;
  background: transparent;
  color: #888;
  cursor: pointer;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: 4px;
  flex-shrink: 0;
}
.overflow-close:hover {
  background: rgba(0, 0, 0, 0.08);
}
.tab-context-menu {
  position: fixed;
  z-index: 2000;
  min-width: 160px;
  background: #fff;
  border: 1px solid #e5e5ea;
  border-radius: 8px;
  box-shadow: 0 4px 16px rgba(0, 0, 0, 0.12);
  padding: 4px;
}
.ctx-item {
  display: block;
  width: 100%;
  padding: 8px 12px;
  border: none;
  background: transparent;
  text-align: left;
  font-size: 13px;
  color: #333;
  cursor: pointer;
  border-radius: 4px;
}
.ctx-item:hover:not(:disabled) {
  background: #f5f5f7;
}
.ctx-item:disabled {
  color: #bbb;
  cursor: not-allowed;
}
</style>
