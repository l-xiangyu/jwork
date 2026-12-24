<template>
  <div
    ref="container"
    class="topic-assembled-panels"
    :class="{ 'detail-fullscreen': detailFullscreen }"
    data-testid="topic-assembled-panels"
  >
    <div class="panels-row">
      <!-- 左侧：项目文件 -->
      <aside
        class="panel panel-sidebar"
        data-testid="assembled-sidebar"
        :style="{ width: sidebarWidth + 'px' }"
      >
        <slot name="sidebar" />
      </aside>

      <topic-resize-handle
        v-if="showProjectResizeHandle"
        :dragging="draggingSidebar"
        @start-drag="onStartDragSidebar"
      />

      <!-- 右侧工作区：预览 + 对话 -->
      <div class="workspace-main" data-testid="assembled-workspace">
        <!-- 中间：文件预览（有点文件时才出现） -->
        <div
          v-if="showDetail"
          class="panel panel-detail"
          data-testid="assembled-detail"
          :class="{ fullscreen: detailFullscreen }"
          :style="detailPanelStyle"
        >
          <div
            class="detail-inner"
            :class="{ entering: detailOpening, closing: detailClosing }"
          >
            <slot name="detail" />
          </div>
        </div>

        <div
          v-if="showDetail && !detailFullscreen"
          class="message-handle-slot"
          :style="handleSlotStyle"
        >
          <topic-resize-handle
            :dragging="draggingMessage"
            :disabled="messageCollapsed"
            @start-drag="onStartDragMessage"
          />
        </div>

        <!-- 对话列：无预览时拉满，有预览时固定宽度 -->
        <aside
          class="panel panel-chat"
          data-testid="assembled-chat"
          :class="{
            collapsed: messageCollapsed && showDetail,
            expanded: !showDetail,
          }"
          :style="chatPanelStyle"
        >
          <div v-if="messageCollapsed && showDetail" class="collapsed-bar">
            <button class="collapsed-btn" title="展开对话" @click="expandMessagePanel">
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor"
                   stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                <path d="m9 18 6-6-6-6"/>
              </svg>
            </button>
          </div>
          <div v-else class="chat-content">
            <slot
              name="chat"
              :collapsed="messageCollapsed && showDetail"
              :toggle-collapse="toggleMessageCollapse"
            />
          </div>
        </aside>

        <!-- 话题历史 -->
        <div
          v-if="historyMode === 'full-right'"
          class="panel panel-history"
          data-testid="assembled-history-inline"
          :style="{ width: TOPIC_HISTORY_PANEL_WIDTH + 'px', flexShrink: 0 }"
        >
          <slot name="history" :mode="historyMode" />
        </div>

        <template v-if="historyMode === 'fixed'">
          <div
            class="history-spacer"
            :style="{ width: (TOPIC_HISTORY_PANEL_WIDTH - 8) + 'px', flexShrink: 0 }"
            aria-hidden="true"
          />
          <div class="history-fixed-shell">
            <div class="panel panel-history panel-history--fixed">
              <slot name="history" :mode="historyMode" />
            </div>
          </div>
        </template>

        <div v-if="historyMode === 'drawer'" class="history-drawer-shell">
          <div class="history-drawer-backdrop" @click="$emit('toggle-history')" />
          <div class="history-drawer-content" role="dialog">
            <div class="panel panel-history panel-history--drawer">
              <slot name="history" :mode="historyMode" />
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script>
/**
 * 话题页组装布局
 * - 无文件预览：左文件树 + 右对话（对话拉满）
 * - 有文件预览：左文件树 + 中预览 + 右对话（固定宽度）
 */
import TopicResizeHandle from '@/components/topic/TopicResizeHandle.vue'
import {
  loadTopicLayout,
  saveTopicLayout,
  clampProjectWidth,
  clampMessageWidth,
  shouldAutoCollapseByDragDistance,
  calcTopicHistoryMode,
  calcMiddleContainerWidth,
  TOPIC_LAYOUT,
  TOPIC_HISTORY_PANEL_WIDTH,
  FIXED_TOPIC_HISTORY_REQUIRED_WIDTH,
} from '@/utils/topicDesktopLayout'

export default {
  name: 'TopicAssembledPanels',
  components: { TopicResizeHandle },
  props: {
    showDetail: { type: Boolean, default: false },
    detailFullscreen: { type: Boolean, default: false },
    showProjectResizeHandle: { type: Boolean, default: true },
    historyPanelOpen: { type: Boolean, default: false },
  },
  emits: ['toggle-history'],
  data() {
    const saved = loadTopicLayout()
    return {
      sidebarWidth: saved.sidebarWidth,
      messageWidth: saved.messageWidth,
      messageCollapsed: saved.messageCollapsed,
      lastExpandedMessageWidth: saved.lastExpandedMessageWidth,
      draggingSidebar: false,
      draggingMessage: false,
      dragStartX: 0,
      dragStartSidebarWidth: 0,
      dragStartMessageWidth: 0,
      msgMinSizeReachedX: null,
      msgMinSizeReachedWidth: null,
      containerWidthPx: 0,
      detailOpening: false,
      detailClosing: false,
      resizeHandleWidth: TOPIC_LAYOUT.resizeHandleWidth,
      TOPIC_HISTORY_PANEL_WIDTH,
      _resizeObserver: null,
    }
  },
  computed: {
    handleSlotStyle() {
      return {
        width: this.resizeHandleWidth + 'px',
        minWidth: this.resizeHandleWidth + 'px',
      }
    },
    detailPanelStyle() {
      if (this.detailFullscreen) {
        // 须高于 AppLayout.sidebar(100) / chat-history-float(200)
        return { position: 'absolute', inset: 0, zIndex: 1000 }
      }
      return { flex: '1 1 0%', minWidth: 0 }
    },
    /** 核心：无预览时对话列拉满 */
    chatPanelStyle() {
      if (this.detailFullscreen) {
        return { width: '0px', minWidth: '0px', overflow: 'hidden' }
      }
      if (this.messageCollapsed && this.showDetail) {
        return {
          width: TOPIC_LAYOUT.collapsedMessageWidth + 'px',
          minWidth: TOPIC_LAYOUT.collapsedMessageWidth + 'px',
          flexShrink: 0,
        }
      }
      if (!this.showDetail) {
        return {
          flex: '1 1 0%',
          minWidth: TOPIC_LAYOUT.minMessageWidth + 'px',
          width: 'auto',
        }
      }
      return {
        width: this.messageWidth + 'px',
        minWidth: TOPIC_LAYOUT.minMessageWidth + 'px',
        flexShrink: 0,
      }
    },
    middleContainerWidth() {
      return calcMiddleContainerWidth({
        containerWidthPx: this.containerWidthPx,
        sidebarWidthPx: this.sidebarWidth,
        showProjectResizeHandle: this.showProjectResizeHandle,
      })
    },
    canShowFixedTopicHistory() {
      if (!this.historyPanelOpen) return false
      if (!this.showDetail) return true
      return this.middleContainerWidth >= FIXED_TOPIC_HISTORY_REQUIRED_WIDTH
    },
    historyMode() {
      return calcTopicHistoryMode({
        isReadOnly: false,
        isTopicHistoryPanelOpen: this.historyPanelOpen,
        shouldShowDetailPanel: this.showDetail,
        canShowFixedTopicHistory: this.canShowFixedTopicHistory,
      })
    },
  },
  watch: {
    showDetail(val, old) {
      if (val && !old && this.messageCollapsed) {
        this.expandMessagePanel()
      }
      if (val !== old) {
        if (val) {
          this.detailOpening = true
          this.detailClosing = false
          this.$nextTick(() => { this.detailOpening = false })
        } else {
          this.detailClosing = true
          this.$nextTick(() => { this.detailClosing = false })
        }
      }
    },
  },
  mounted() {
    this._resizeObserver = new ResizeObserver((entries) => {
      for (const entry of entries) {
        const w = entry.contentRect.width
        if (Number.isFinite(w) && w > 0) {
          this.containerWidthPx = w
        }
      }
    })
    if (this.$refs.container) {
      this._resizeObserver.observe(this.$refs.container)
    }
    this.$nextTick(() => {
      if (this.$refs.container) {
        this.containerWidthPx = this.$refs.container.clientWidth
      }
    })
    document.addEventListener('mousemove', this.onMouseMove)
    document.addEventListener('mouseup', this.onMouseUp)
    document.addEventListener('keydown', this.onKeyDown)
  },
  beforeDestroy() {
    if (this._resizeObserver) {
      this._resizeObserver.disconnect()
      this._resizeObserver = null
    }
    document.removeEventListener('mousemove', this.onMouseMove)
    document.removeEventListener('mouseup', this.onMouseUp)
    document.removeEventListener('keydown', this.onKeyDown)
  },
  methods: {
    onKeyDown(e) {
      if (e.key === 'Escape' && this.historyMode === 'drawer') {
        e.preventDefault()
        this.$emit('toggle-history')
      }
    },
    persistLayout() {
      saveTopicLayout({
        sidebarWidth: this.sidebarWidth,
        messageWidth: this.messageWidth,
        messageCollapsed: this.messageCollapsed,
        lastExpandedMessageWidth: this.lastExpandedMessageWidth,
      })
    },
    expandMessagePanel() {
      if (!this.messageCollapsed) return
      const target = clampMessageWidth(
        this.lastExpandedMessageWidth != null ? this.lastExpandedMessageWidth : this.messageWidth,
      )
      this.messageWidth = target
      this.messageCollapsed = false
      this.persistLayout()
    },
    collapseMessagePanel() {
      if (this.messageCollapsed) return
      if (this.messageWidth > TOPIC_LAYOUT.minMessageWidth + TOPIC_LAYOUT.collapseTriggerSizeEpsilon) {
        this.lastExpandedMessageWidth = this.messageWidth
      }
      this.messageCollapsed = true
      this.persistLayout()
    },
    toggleMessageCollapse() {
      if (this.messageCollapsed) {
        this.expandMessagePanel()
      } else {
        this.collapseMessagePanel()
      }
    },
    onStartDragSidebar(e) {
      this.draggingSidebar = true
      this.dragStartX = e.clientX
      this.dragStartSidebarWidth = this.sidebarWidth
    },
    onStartDragMessage(e) {
      if (this.messageCollapsed || !this.showDetail) return
      this.draggingMessage = true
      this.dragStartX = e.clientX
      this.dragStartMessageWidth = this.messageWidth
      this.msgMinSizeReachedX = null
      this.msgMinSizeReachedWidth = null
    },
    onMouseMove(e) {
      if (this.draggingSidebar) {
        const delta = e.clientX - this.dragStartX
        this.sidebarWidth = clampProjectWidth(this.dragStartSidebarWidth + delta)
        return
      }
      if (!this.draggingMessage || this.messageCollapsed) return
      const delta = this.dragStartX - e.clientX
      const nextWidth = clampMessageWidth(this.dragStartMessageWidth + delta)
      this.messageWidth = nextWidth
      const minW = TOPIC_LAYOUT.minMessageWidth
      if (nextWidth <= minW + TOPIC_LAYOUT.collapseTriggerSizeEpsilon) {
        if (this.msgMinSizeReachedX === null) {
          this.msgMinSizeReachedX = e.clientX
          this.msgMinSizeReachedWidth = nextWidth
          return
        }
        if (
          this.msgMinSizeReachedX !== null &&
          this.msgMinSizeReachedWidth !== null &&
          shouldAutoCollapseByDragDistance(
            e.clientX - this.msgMinSizeReachedX,
            this.msgMinSizeReachedWidth,
          )
        ) {
          this.collapseMessagePanel()
          this.clearDragState()
        }
        return
      }
      this.msgMinSizeReachedX = null
      this.msgMinSizeReachedWidth = null
      this.lastExpandedMessageWidth = nextWidth
    },
    onMouseUp() {
      if (this.draggingSidebar || this.draggingMessage) {
        this.clearDragState()
        this.persistLayout()
      }
    },
    clearDragState() {
      this.draggingSidebar = false
      this.draggingMessage = false
      this.msgMinSizeReachedX = null
      this.msgMinSizeReachedWidth = null
    },
  },
}
</script>

<style scoped>
.topic-assembled-panels {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
  background: #fff;
  overflow: hidden;
}
.topic-assembled-panels.detail-fullscreen {
  position: relative;
}
.panels-row {
  display: flex;
  height: 100%;
  width: 100%;
  min-width: 0;
}
.panel {
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.panel-sidebar {
  flex-shrink: 0;
  min-width: 0;
  background: #fafafa;
}
.workspace-main {
  flex: 1 1 0%;
  min-width: 0;
  display: flex;
  height: 100%;
  overflow: hidden;
  position: relative;
}
.panel-detail {
  min-width: 0;
  background: #f5f5f7;
  overflow: hidden;
}
.panel-detail.fullscreen {
  position: absolute;
  left: 0;
  right: 0;
  top: 0;
  bottom: 0;
  /* 高于 AppLayout 左侧栏 z-index:100，避免全屏预览被菜单压住 */
  z-index: 1000;
}
.detail-inner {
  height: 100%;
  overflow: hidden;
  border-radius: 8px;
  background: #fff;
  transition:
    transform 0.38s cubic-bezier(0.16, 1, 0.3, 1),
    opacity 0.28s ease;
}
.detail-inner.entering {
  transform: translateX(-3px);
}
.detail-inner.closing {
  transform: translateX(12px);
  opacity: 0.5;
}
.panel-chat {
  flex-shrink: 0;
  background: #fff;
  border-left: 1px solid #ececf0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.panel-chat.expanded {
  border-left: none;
}
.panel-chat.collapsed {
  transition: width 0.22s cubic-bezier(0.4, 0, 0.2, 1);
}
.chat-content {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.message-handle-slot {
  flex-shrink: 0;
  align-self: stretch;
  height: 100%;
  min-height: 0;
  overflow: hidden;
  display: flex;
  align-items: stretch;
}
.collapsed-bar {
  display: flex;
  flex-direction: column;
  align-items: center;
  height: 100%;
  padding: 8px 4px;
  gap: 6px;
  background: #f9fafb;
  border-left: 1px solid #e5e7eb;
}
.collapsed-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 20px;
  height: 20px;
  padding: 0;
  border: none;
  border-radius: 4px;
  background: transparent;
  color: #6b7280;
  cursor: pointer;
}
.collapsed-btn:hover {
  background: #e5e7eb;
  color: #111827;
}
.collapsed-divider {
  width: 12px;
  height: 1px;
  background: #d1d5db;
}
.panel-history {
  flex-shrink: 0;
  min-height: 0;
  background: #fff;
  border-left: 1px solid #e5e7eb;
  overflow: hidden;
}
.history-fixed-shell {
  pointer-events: none;
  position: fixed;
  inset: 0;
  z-index: 40;
}
.history-fixed-shell > .panel-history--fixed {
  pointer-events: auto;
  position: absolute;
  top: 0;
  bottom: 0;
  right: 0;
}
.history-drawer-shell {
  pointer-events: none;
  position: fixed;
  inset: 0;
  z-index: 50;
}
.history-drawer-backdrop {
  pointer-events: auto;
  position: absolute;
  inset: 0;
  background: rgba(0, 0, 0, 0.2);
  animation: fadeIn 0.2s ease;
}
.history-drawer-content {
  pointer-events: auto;
  position: absolute;
  top: 0;
  bottom: 0;
  right: 0;
  animation: slideInFromRight 0.2s ease;
}
.history-drawer-content > .panel-history--drawer {
  height: 100%;
  box-shadow: -4px 0 24px rgba(0, 0, 0, 0.12);
}
@keyframes fadeIn {
  from { opacity: 0; }
  to { opacity: 1; }
}
@keyframes slideInFromRight {
  from { transform: translateX(100%); }
  to { transform: translateX(0); }
}
</style>
