/**
 * 话题/项目页桌面布局常量与持久化
 * 1:1 对齐原版：
 *   - constants/resizablePanel.ts
 *   - TopicLayoutStore.ts（MobX → 这里提供纯函数版本）
 */

/* ===== localStorage keys ===== */
const STORAGE_KEY_PROJECT_SIDER = 'MAGIC:supermagic-project-sider-width'
const STORAGE_KEY_MESSAGE_PANEL = 'MAGIC:supermagic-message-panel-width'
const STORAGE_KEY_CONVERSATION_PANEL = 'supermagic-topic-conversation-panel'

/* ===== 布局常量（1:1 对齐原版） ===== */
export const TOPIC_LAYOUT = {
  defaultSidebarWidth: 320,
  defaultMessageWidth: 420,
  minSidebarWidth: 240,
  maxSidebarWidth: 600,
  minMessageWidth: 360,
  maxMessageWidth: 600,
  collapsedMessageWidth: 24,
  resizeHandleWidth: 8,

  /** 自动折叠触发阈值：距最小值多少像素内开始计数拖拽距离 */
  collapseTriggerSizeEpsilon: 0.2,
  /** 自动折叠拖拽距离比：继续拖拽超过面板当前宽度 × 此值即自动折叠 */
  collapseTriggerDragDistanceRatio: 1,
}

export const TOPIC_HISTORY_PANEL_WIDTH = 256
export const MIN_DETAIL_PANEL_WIDTH_FOR_FIXED_TOPIC_HISTORY = 688

/** 固定话题历史所需的中间容器最小宽度 */
export const FIXED_TOPIC_HISTORY_REQUIRED_WIDTH =
  MIN_DETAIL_PANEL_WIDTH_FOR_FIXED_TOPIC_HISTORY +
  TOPIC_LAYOUT.minMessageWidth +
  TOPIC_HISTORY_PANEL_WIDTH +
  TOPIC_LAYOUT.resizeHandleWidth
// = 688 + 360 + 256 + 8 = 1312

/* ===== 加载 ===== */

export function loadTopicLayout() {
  return {
    sidebarWidth: loadValidPixelWidth({
      storageKey: STORAGE_KEY_PROJECT_SIDER,
      defaultWidth: TOPIC_LAYOUT.defaultSidebarWidth,
      minWidth: TOPIC_LAYOUT.minSidebarWidth,
      maxWidth: TOPIC_LAYOUT.maxSidebarWidth,
    }),
    messageWidth: loadValidPixelWidth({
      storageKey: STORAGE_KEY_MESSAGE_PANEL,
      defaultWidth: TOPIC_LAYOUT.defaultMessageWidth,
      minWidth: TOPIC_LAYOUT.minMessageWidth,
      maxWidth: TOPIC_LAYOUT.maxMessageWidth,
    }),
    messageCollapsed: loadConversationPanelCollapsed(),
    lastExpandedMessageWidth: loadLastExpandedSize(),
  }
}

function loadValidPixelWidth({ storageKey, defaultWidth, minWidth, maxWidth }) {
  try {
    const raw = localStorage.getItem(storageKey)
    if (!raw) return defaultWidth
    const width = Number(raw)
    if (!Number.isFinite(width)) return defaultWidth
    // 拒绝 <= 100 的值（可能是 legacy 百分比）
    if (width < minWidth || width > maxWidth || width <= 100) return defaultWidth
    return width
  } catch (e) {
    return defaultWidth
  }
}

function loadConversationPanelCollapsed() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY_CONVERSATION_PANEL)
    if (!raw) return false
    const parsed = JSON.parse(raw)
    return Boolean(parsed.collapsed)
  } catch (e) {
    return false
  }
}

function loadLastExpandedSize() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY_CONVERSATION_PANEL)
    if (!raw) return null
    const parsed = JSON.parse(raw)
    if (typeof parsed.lastExpandedSize === 'number' && Number.isFinite(parsed.lastExpandedSize)) {
      const clamped = clampMessageWidth(parsed.lastExpandedSize)
      return clamped
    }
    return null
  } catch (e) {
    return null
  }
}

/* ===== 保存 ===== */

export function saveTopicLayout(state) {
  try {
    localStorage.setItem(STORAGE_KEY_PROJECT_SIDER, String(Math.round(state.sidebarWidth)))
    localStorage.setItem(STORAGE_KEY_MESSAGE_PANEL, String(Math.round(state.messageWidth)))
    localStorage.setItem(
      STORAGE_KEY_CONVERSATION_PANEL,
      JSON.stringify({
        collapsed: !!state.messageCollapsed,
        lastExpandedSize:
          typeof state.lastExpandedMessageWidth === 'number'
            ? Math.round(state.lastExpandedMessageWidth)
            : undefined,
      }),
    )
  } catch (e) {
    /* ignore quota errors */
  }
}

/* ===== 宽度约束 ===== */

export function clamp(value, min, max) {
  return Math.min(max, Math.max(min, value))
}

export function clampProjectWidth(width) {
  return clamp(width, TOPIC_LAYOUT.minSidebarWidth, TOPIC_LAYOUT.maxSidebarWidth)
}

export function clampMessageWidth(width) {
  return clamp(width, TOPIC_LAYOUT.minMessageWidth, TOPIC_LAYOUT.maxMessageWidth)
}

/* ===== 自动折叠判断 ===== */

/**
 * 计算触发自动折叠需要的拖拽距离
 * 原版：面板当前宽度 × collapseTriggerDragDistanceRatio
 */
export function getAutoCollapseDragDistance(panelWidthPx) {
  if (!Number.isFinite(panelWidthPx) || panelWidthPx <= 0) return 0
  return panelWidthPx * TOPIC_LAYOUT.collapseTriggerDragDistanceRatio
}

/**
 * 判断是否满足自动折叠条件
 */
export function shouldAutoCollapseByDragDistance(dragDistancePx, panelWidthPx) {
  return dragDistancePx >= getAutoCollapseDragDistance(panelWidthPx)
}

/* ===== 中间容器宽度计算 ===== */

/**
 * 计算中间容器宽度（sidebar 右边到容器边界的距离）
 */
export function calcMiddleContainerWidth({ containerWidthPx, sidebarWidthPx, showProjectResizeHandle }) {
  if (containerWidthPx <= 0) return 0
  const leftHandleWidth = showProjectResizeHandle ? TOPIC_LAYOUT.resizeHandleWidth : 0
  return Math.max(0, containerWidthPx - sidebarWidthPx - leftHandleWidth)
}

/* ===== 话题历史模式 ===== */

/**
 * 计算话题历史面板的显示模式
 * @returns {'hidden' | 'full-right' | 'fixed' | 'drawer'}
 */
export function calcTopicHistoryMode({
  isReadOnly,
  isTopicHistoryPanelOpen,
  shouldShowDetailPanel,
  canShowFixedTopicHistory,
}) {
  if (isReadOnly || !isTopicHistoryPanelOpen) return 'hidden'
  if (!shouldShowDetailPanel) return 'full-right'
  if (!canShowFixedTopicHistory) return 'drawer'
  return 'fixed'
}

/**
 * 获取历史面板预留宽度
 */
export function getReservedTopicHistoryPanelWidth(topicHistoryMode) {
  if (topicHistoryMode === 'fixed' || topicHistoryMode === 'full-right') {
    return TOPIC_HISTORY_PANEL_WIDTH
  }
  return 0
}
