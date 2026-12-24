<template>
  <div
    ref="container"
    class="topic-desktop-panels"
    :class="{ 'detail-fullscreen': detailFullscreen }"
    data-testid="main-workspace-container"
  >
    <div class="panels-row">
      <!-- ===== 左侧栏 ===== -->
      <aside
        class="panel panel-sidebar"
        data-testid="workspace-sidebar-wrapper"
        :style="{ width: sidebarWidth + 'px' }"
      >
        <slot name="sidebar" />
      </aside>

      <!-- ===== 分隔手柄 ①：sidebar ↔ middle ===== -->
      <topic-resize-handle
        v-if="showProjectResizeHandle"
        :dragging="draggingSidebar"
        @start-drag="onStartDragSidebar"
      />

      <!-- ===== 中间容器（detail + handle + message） ===== -->
      <div
        class="middle-container"
        data-testid="topic-desktop-main-content"
        :style="middleContainerStyle"
      >
        <!-- ===== 详情面板 ===== -->
        <div
          v-if="showDetail"
          class="panel panel-detail"
          data-testid="topic-detail-panel-slot"
          :class="{ fullscreen: detailFullscreen }"
          :style="computedDetailPanelStyle"
        >
          <div
            class="detail-inner"
            data-testid="detail-panel-wrapper"
            :class="{ entering: detailOpening, closing: detailClosing }"
          >
            <slot name="detail" />
          </div>
        </div>

        <!-- ===== 分隔手柄 ②：detail ↔ message ===== -->
        <div
          v-if="showDetail"
          class="message-handle-slot"
          data-testid="topic-detail-resize-handle-slot"
          :style="{ width: resizeHandleWidth + 'px', minWidth: resizeHandleWidth + 'px' }"
        >
          <topic-resize-handle
            :dragging="draggingMessage"
            :disabled="messageCollapsed || !showDetail"
            @start-drag="onStartDragMessage"
          />
        </div>

        <!-- ===== 对话消息面板 ===== -->
        <aside
          class="panel panel-message"
          data-testid="topic-conversation-panel-slot"
          :class="{ collapsed: messageCollapsed }"
          :style="computedMessagePanelStyle"
        >
          <!-- 折叠态：24px 窄条，竖向排列 -->
          <div v-if="messageCollapsed" class="collapsed-bar" data-testid="collapsed-message-bar">
            <button
              class="collapsed-btn"
              title="展开对话"
              @click="expandMessagePanel"
            >
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor"
                   stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                <path d="m9 18 6-6-6-6"/>
              </svg>
            </button>
          </div>

          <!-- 展开态：正常内容 -->
          <div v-else class="message-content">
            <slot
              name="chat"
              :collapsed="messageCollapsed"
              :toggle-collapse="toggleMessageCollapse"
            />
          </div>
        </aside>

        <!-- ===== 话题历史面板（三种显示模式） ===== -->

        <!-- 模式 ① full-right：内联渲染，作为右侧列 -->
        <div
          v-if="historyMode === 'full-right'"
          class="panel panel-history"
          data-testid="topic-history-panel-fixed"
          :style="{ width: TOPIC_HISTORY_PANEL_WIDTH + 'px', flexShrink: 0 }"
        >
          <slot name="history" :mode="historyMode" />
        </div>

        <!-- 模式 ② fixed：固定右侧 + spacer 占位 -->
        <template v-if="historyMode === 'fixed'">
          <!-- spacer 占位，推开中间区域 -->
          <div
            class="history-spacer"
            :style="{ width: (TOPIC_HISTORY_PANEL_WIDTH - 8) + 'px', flexShrink: 0 }"
            aria-hidden="true"
          />
          <!-- position:fixed 固定在视口右侧 -->
          <div class="history-fixed-shell" data-testid="topic-history-panel-fixed">
            <div class="panel panel-history panel-history--fixed">
              <slot name="history" :mode="historyMode" />
            </div>
          </div>
        </template>

        <!-- 模式 ③ drawer：position:fixed 覆盖 + 遮罩 + 滑入动画 -->
        <div v-if="historyMode === 'drawer'" class="history-drawer-shell" data-testid="topic-history-drawer-shell">
          <!-- 半透明遮罩，点击关闭 -->
          <div
            class="history-drawer-backdrop"
            data-testid="topic-history-panel-dismiss-area"
            @click="$emit('toggle-history')"
          />
          <!-- 抽屉内容，从右侧滑入 -->
          <div
            class="history-drawer-content"
            data-testid="topic-history-panel-drawer"
            role="dialog"
          >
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
 * 话题/项目页桌面四栏布局
 * 1:1 对齐原版 TopicPage/components/TopicDesktopPanels.tsx
 *
 * 布局结构：
 *   [Sidebar (320/240-600)] | [Handle 8px] | [Detail (elastic) | Handle 8px | Message (420/360-600)] | [History (256)]
 *
 *   - 只读模式（isReadOnly=true）：Sidebar + Detail 弹性占满，隐藏 Message / History
 *   - 正常模式：全部四栏 + 两个拖拽手柄
 *   - 消息面板可折叠为 24px 窄条（竖向：展开→分割线→新建→历史）
 *   - 拖拽消息面板到最小宽度后继续拖拽一段距离 → 自动折叠
 *   - 面板宽度持久化到 localStorage
 *   - ResizeObserver 跟踪容器宽度变化
 */
import TopicResizeHandle from './TopicResizeHandle.vue'
import {
  loadTopicLayout,
  saveTopicLayout,
  clamp,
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
  name: 'TopicDesktopPanels',
  components: { TopicResizeHandle },
  props: {
    isReadOnly: { type: Boolean, default: false },
    showDetail: { type: Boolean, default: true },
    detailFullscreen: { type: Boolean, default: false },
    showProjectResizeHandle: { type: Boolean, default: true },
    /** 话题历史面板是否打开 */
    historyPanelOpen: { type: Boolean, default: false },
  },
  emits: ['toggle-history'],
  data() {
    const saved = loadTopicLayout()
    return {
      /* 面板宽度 */
      sidebarWidth: saved.sidebarWidth,
      messageWidth: saved.messageWidth,
      messageCollapsed: saved.messageCollapsed,
      /** 上次展开时的消息面板宽度（折叠后恢复用） */
      lastExpandedMessageWidth: saved.lastExpandedMessageWidth,

      /* 拖拽状态 */
      draggingSidebar: false,
      draggingMessage: false,
      dragStartX: 0,
      dragStartSidebarWidth: 0,
      dragStartMessageWidth: 0,
      /** 消息面板拖拽到达最小宽度时的指针位置 */
      msgMinSizeReachedX: null,
      /** 消息面板拖拽到达最小宽度时的宽度 */
      msgMinSizeReachedWidth: null,

      /* 容器宽度 */
      containerWidthPx: 0,

      /* 详情面板动画 */
      detailOpening: false,
      detailClosing: false,

      /* 常量 */
      resizeHandleWidth: TOPIC_LAYOUT.resizeHandleWidth,
      TOPIC_HISTORY_PANEL_WIDTH,
      TOPIC_LAYOUT,

      /* ResizeObserver */
      _resizeObserver: null,
    }
  },
  computed: {
    /* ===== 中间容器弹性样式 ===== */
    middleContainerStyle() {
      return {
        flex: '1 1 0%',
        minWidth: 0,
        display: 'flex',
        height: '100%',
        overflow: 'hidden',
        position: 'relative',
      }
    },

    /* ===== 消息面板样式 ===== */
    computedMessagePanelStyle() {
      if (this.detailFullscreen) {
        return { width: '0px', minWidth: '0px', overflow: 'hidden' }
      }
      if (this.messageCollapsed) {
        return {
          width: TOPIC_LAYOUT.collapsedMessageWidth + 'px',
          minWidth: TOPIC_LAYOUT.collapsedMessageWidth + 'px',
          flexShrink: 0,
        }
      }
      return {
        width: this.messageWidth + 'px',
        minWidth: TOPIC_LAYOUT.minMessageWidth + 'px',
        flexShrink: 0,
      }
    },

    /* ===== 详情面板样式 ===== */
    computedDetailPanelStyle() {
      if (this.detailFullscreen) {
        // 须高于 AppLayout.sidebar(100) / chat-history-float(200)，
        // 否则 FileDetailViewer 的 position:fixed 会被困在本层 stacking context 下盖不住左侧导航
        return {
          position: 'absolute',
          inset: 0,
          zIndex: 1000,
        }
      }
      if (!this.showDetail) {
        return {
          width: 0,
          minWidth: 0,
          opacity: 0,
          overflow: 'hidden',
        }
      }
      // 详情面板弹性填充剩余空间
      return {
        flex: '1 1 0%',
        minWidth: 0,
      }
    },

    /* ===== 话题历史模式 ===== */

    /** 中间容器宽度（sidebar 右侧到容器边界） */
    middleContainerWidth() {
      return calcMiddleContainerWidth({
        containerWidthPx: this.containerWidthPx,
        sidebarWidthPx: this.sidebarWidth,
        showProjectResizeHandle: this.showProjectResizeHandle,
      })
    },

    /** 是否满足固定话题历史所需的最小中间容器宽度 */
    canShowFixedTopicHistory() {
      if (this.isReadOnly || !this.historyPanelOpen) return false
      if (!this.showDetail) return true
      return this.middleContainerWidth >= FIXED_TOPIC_HISTORY_REQUIRED_WIDTH
    },

    /**
     * 当前话题历史面板的显示模式
     * @returns {'hidden' | 'full-right' | 'fixed' | 'drawer'}
     */
    historyMode() {
      return calcTopicHistoryMode({
        isReadOnly: this.isReadOnly,
        isTopicHistoryPanelOpen: this.historyPanelOpen,
        shouldShowDetailPanel: this.showDetail,
        canShowFixedTopicHistory: this.canShowFixedTopicHistory,
      })
    },
  },
  watch: {
    showDetail(val, old) {
      // 详情面板打开时自动展开消息面板
      if (val && !old && this.messageCollapsed && !this.isReadOnly) {
        this.expandMessagePanel()
      }
      // 动画触发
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
    // ResizeObserver 监听容器宽度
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
    // 初始测量
    this.$nextTick(() => {
      if (this.$refs.container) {
        this.containerWidthPx = this.$refs.container.clientWidth
      }
    })

    document.addEventListener('mousemove', this.onMouseMove)
    document.addEventListener('mouseup', this.onMouseUp)
    // Esc 键关闭 drawer 模式历史面板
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
    /* ===== 键盘事件 ===== */
    onKeyDown(e) {
      // Esc 关闭 drawer 模式历史面板
      if (e.key === 'Escape' && this.historyMode === 'drawer') {
        e.preventDefault()
        this.$emit('toggle-history')
      }
    },

    /* ===== 持久化 ===== */
    persistLayout() {
      saveTopicLayout({
        sidebarWidth: this.sidebarWidth,
        messageWidth: this.messageWidth,
        messageCollapsed: this.messageCollapsed,
        lastExpandedMessageWidth: this.lastExpandedMessageWidth,
      })
    },

    /* ===== 折叠/展开 ===== */
    toggleMessageCollapse() {
      if (this.messageCollapsed) {
        this.expandMessagePanel()
      } else {
        this.collapseMessagePanel()
      }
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
      // 记录当前宽度以便恢复
      if (this.messageWidth > TOPIC_LAYOUT.minMessageWidth + TOPIC_LAYOUT.collapseTriggerSizeEpsilon) {
        this.lastExpandedMessageWidth = this.messageWidth
      }
      this.messageCollapsed = true
      this.persistLayout()
    },

    /* ===== 拖拽：侧边栏 ===== */
    onStartDragSidebar(e) {
      this.draggingSidebar = true
      this.dragStartX = e.clientX
      this.dragStartSidebarWidth = this.sidebarWidth
    },

    /* ===== 拖拽：消息面板 ===== */
    onStartDragMessage(e) {
      if (this.messageCollapsed || !this.showDetail || this.isReadOnly) return
      this.draggingMessage = true
      this.dragStartX = e.clientX
      this.dragStartMessageWidth = this.messageWidth
      this.msgMinSizeReachedX = null
      this.msgMinSizeReachedWidth = null
    },

    /* ===== 拖拽：鼠标移动（requestAnimationFrame 节流） ===== */
    onMouseMove(e) {
      if (this.draggingSidebar) {
        const delta = e.clientX - this.dragStartX
        this.sidebarWidth = clampProjectWidth(this.dragStartSidebarWidth + delta)
        return
      }

      if (!this.draggingMessage) return
      if (this.messageCollapsed) return

      // 消息面板拖拽：向左拖变小（delta = startX - clientX）
      const delta = this.dragStartX - e.clientX
      const nextWidth = clampMessageWidth(this.dragStartMessageWidth + delta)
      this.messageWidth = nextWidth

      // 自动折叠检测
      const minW = TOPIC_LAYOUT.minMessageWidth
      if (nextWidth <= minW + TOPIC_LAYOUT.collapseTriggerSizeEpsilon) {
        if (this.msgMinSizeReachedX === null) {
          // 初次到达最小宽度区域，记录位置
          this.msgMinSizeReachedX = e.clientX
          this.msgMinSizeReachedWidth = nextWidth
          return
        }
        // 已到达最小宽度区，检查是否需要自动折叠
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

      // 离开最小宽度区域
      this.msgMinSizeReachedX = null
      this.msgMinSizeReachedWidth = null
      // 拖拽过程中更新 lastExpanded 记录
      this.lastExpandedMessageWidth = nextWidth
    },

    /* ===== 拖拽：鼠标释放 ===== */
    onMouseUp() {
      if (this.draggingSidebar || this.draggingMessage) {
        this.clearDragState()
        this.persistLayout()
      }
    },

    /* ===== 清理拖拽状态 ===== */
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
.topic-desktop-panels {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
  background: #fff;
  overflow: hidden;
}
.topic-desktop-panels.detail-fullscreen {
  position: relative;
}

.panels-row {
  display: flex;
  height: 100%;
  width: 100%;
  min-width: 0;
}

/* ===== 面板通用 ===== */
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

/* ===== 中间容器 ===== */
.middle-container {
  flex: 1 1 0%;
  min-width: 0;
  display: flex;
  height: 100%;
  overflow: hidden;
  position: relative;
}

/* ===== 详情面板 ===== */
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

/* ===== 消息面板 ===== */
.panel-message {
  flex-shrink: 0;
  background: #fff;
  border-left: 1px solid #ececf0;
  transition: width 0.3s cubic-bezier(0.4, 0, 0.2, 1);
  overflow: hidden;
  display: flex;
  flex-direction: column;
}
.panel-message.collapsed {
  transition: width 0.22s cubic-bezier(0.4, 0, 0.2, 1);
}

/* ===== 折叠窄条（24px） ===== */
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
  transition: background 0.15s, color 0.15s;
}
.collapsed-btn:hover {
  background: #e5e7eb;
  color: #111827;
}
.collapsed-divider {
  width: 12px;
  height: 1px;
  background: #d1d5db;
  flex-shrink: 0;
}
.message-content {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

/* ===== 消息面板拖拽手柄槽位 ===== */
.message-handle-slot {
  flex-shrink: 0;
  align-self: stretch;
  height: 100%;
  min-height: 0;
  overflow: hidden;
  display: flex;
  align-items: stretch;
}

/* ===== 话题历史面板（三种显示模式） ===== */

/* 模式 ① full-right / 模式 ② fixed 内的面板 */
.panel-history {
  flex-shrink: 0;
  min-height: 0;
  background: #ffffff;
  border-left: 1px solid #e5e7eb;
  overflow: hidden;
}

/* 模式 ② fixed：portal 固定右侧 */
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
/* spacer 占位元素 */
.history-spacer {
  transition: width 0.2s ease;
}

/* 模式 ③ drawer：覆盖层 + 滑入动画 */
.history-drawer-shell {
  pointer-events: none;
  position: fixed;
  inset: 0;
  z-index: 50;
}
/* 半透明遮罩 */
.history-drawer-backdrop {
  pointer-events: auto;
  position: absolute;
  inset: 0;
  background: rgba(0, 0, 0, 0.2);
  animation: fadeIn 0.2s ease;
}
/* 抽屉内容，从右侧滑入 */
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

/* 状态栏信息（容器宽度 + 面板数据，调试用，生产隐藏） */
.debug-info {
  display: none;
  position: absolute;
  top: 4px;
  right: 4px;
  font-size: 10px;
  color: #9ca3af;
  z-index: 100;
}

/* 全局动画（非 scoped，teleport 到 body 的元素需要） */
@keyframes fadeIn {
  from { opacity: 0; }
  to   { opacity: 1; }
}
@keyframes slideInFromRight {
  from { transform: translateX(100%); }
  to   { transform: translateX(0); }
}
</style>
