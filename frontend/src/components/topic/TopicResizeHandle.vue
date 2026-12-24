<template>
  <div
    class="topic-resize-handle"
    :class="{ dragging: isDragging, disabled: disabled }"
    data-slot="resizable-handle"
    @mousedown.prevent="onMouseDown"
  >
    <div class="handle-grip">
      <span class="grip-line" />
      <span class="grip-line" />
    </div>

    <!-- 全屏透明遮罩层：拖拽时覆盖视口捕获鼠标事件（position:fixed 方案，替代 portal） -->
    <div
      v-if="isDragging"
      class="drag-overlay"
      @mouseup="onOverlayMouseUp"
    />
  </div>
</template>

<script>
/**
 * 面板分隔手柄 — 1:1 对齐原版 TopicPage/components/TopicResizeHandle.tsx
 *
 * 视觉规格：
 * - 手柄总宽 8px（css 宽度），点击区域 4px（after 伪元素）
 * - 2 条竖线抓握指示（1px 粗，灰色，hover/拖拽时变蓝）
 * - 悬停/拖拽时蓝色渐变背景（纵向，50% 处最亮）
 * - 拖拽中通过 teleport 到 body 覆盖全屏透明遮罩捕获鼠标释放
 */
export default {
  name: 'TopicResizeHandle',
  props: {
    /**
     * v-model 或 :dragging 可外部控制拖拽态（兼容旧版用法）
     * 新增 internal state 作为主要拖拽源
     */
    dragging: { type: Boolean, default: false },
    disabled: { type: Boolean, default: false },
  },
  emits: ['start-drag', 'end-drag', 'update:dragging'],
  data() {
    return {
      internalDragging: false,
    }
  },
  computed: {
    isDragging() {
      // 优先使用内部状态，兼容旧的 prop 用法
      return this.internalDragging || this.dragging
    },
  },
  methods: {
    onMouseDown(e) {
      if (this.disabled) return
      this.internalDragging = true
      this.$emit('update:dragging', true)
      this.$emit('start-drag', e)
    },
    onOverlayMouseUp() {
      this.internalDragging = false
      this.$emit('update:dragging', false)
      this.$emit('end-drag')
    },
  },
}
</script>

<style scoped>
.topic-resize-handle {
  position: relative;
  /* 原版: !w-2 = 8px */
  width: 8px;
  /* 必须撑满父槽高度；嵌套在 message-handle-slot 内时不会像直属 flex 子项那样自动拉伸 */
  height: 100%;
  align-self: stretch;
  flex-shrink: 0;
  cursor: col-resize;
  display: flex;
  align-items: center;
  justify-content: center;
  background: transparent;
  overflow: hidden;

  /* 扩展点击区域到 16px（各方向 4px） */
}
.topic-resize-handle::after {
  content: '';
  position: absolute;
  inset: -4px 0;
  z-index: 0;
}

/* 蓝色渐变背景：纵向居中，悬停/拖拽时显示 */
.topic-resize-handle::before {
  content: '';
  position: absolute;
  inset: 0;
  z-index: 0;
  pointer-events: none;
  background: linear-gradient(
    180deg,
    rgba(239, 246, 255, 0) 0%,
    rgba(210, 230, 255, 1) 50%,
    rgba(239, 246, 255, 0) 100%
  );
  opacity: 0;
  transition: opacity 0.2s ease;
}
.topic-resize-handle:hover::before,
.topic-resize-handle.dragging::before {
  opacity: 1;
}

/* 分隔线（1px 灰色） */
.handle-grip {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 2px;
  height: 20px;
}
.grip-line {
  width: 1px;
  height: 100%;
  border-radius: 1px;
  background: #9ca3af;
  transition: background 0.2s ease;
}
.topic-resize-handle:hover .grip-line,
.topic-resize-handle.dragging .grip-line {
  background: var(--color-primary, #3b82f6);
}

/* 禁用态 */
.topic-resize-handle.disabled {
  pointer-events: none;
  opacity: 0;
}

/* portal 遮罩层 */
.drag-overlay {
  position: fixed;
  inset: 0;
  z-index: 9999;
  cursor: col-resize;
  background: transparent;
  user-select: none;
}
</style>
