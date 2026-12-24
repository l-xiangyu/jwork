<template>
  <div
    class="magic-splitter-panel"
    :class="{ dragging: isDragging }"
    :style="panelStyle"
  >
    <slot />
    <div
      v-if="resizable"
      class="splitter-handle"
      @mousedown="startDrag"
    ></div>
  </div>
</template>

<script>
/**
 * MagicSplitterPanel — 可调整大小的面板。
 * 需要作为 MagicSplitter 的直接子组件使用。
 */
export default {
  name: 'MagicSplitterPanel',
  props: {
    min: { type: Number, default: 50 },
    max: { type: Number, default: null },
    defaultSize: { type: Number, default: null },
    size: { type: Number, default: null },
    resizable: { type: Boolean, default: true },
  },
  data() {
    return {
      currentSize: this.defaultSize || this.size || null,
      isDragging: false,
    }
  },
  computed: {
    isFlexible() {
      return this.currentSize === null
    },
    panelStyle() {
      if (this.isFlexible) {
        return { flex: '1 1 0%', minWidth: this.min + 'px', minHeight: this.min + 'px' }
      }
      const parent = this.$parent
      const isVertical = parent && parent.layout === 'vertical'
      if (isVertical) {
        return { height: this.currentSize + 'px', minHeight: this.min + 'px', flexShrink: 0 }
      }
      return { width: this.currentSize + 'px', minWidth: this.min + 'px', flexShrink: 0 }
    },
  },
  methods: {
    startDrag(e) {
      this.isDragging = true
      const startPos = e.clientX
      const startSize = this.currentSize
      const parent = this.$parent
      const isVertical = parent && parent.layout === 'vertical'

      const onMove = (ev) => {
        const delta = ev.clientX - startPos
        const newSize = startSize + delta
        this.currentSize = Math.max(this.min, this.max ? Math.min(this.max, newSize) : newSize)
      }
      const onUp = () => {
        this.isDragging = false
        document.removeEventListener('mousemove', onMove)
        document.removeEventListener('mouseup', onUp)
      }
      document.addEventListener('mousemove', onMove)
      document.addEventListener('mouseup', onUp)
    },
  },
}
</script>

<style scoped>
.magic-splitter-panel {
  position: relative;
  overflow: hidden;
}
.splitter-handle {
  position: absolute;
  top: 0;
  right: -3px;
  width: 6px;
  height: 100%;
  cursor: col-resize;
  z-index: 10;
  opacity: 0;
  transition: opacity var(--duration-fast) var(--ease-out);
}
.splitter-handle:hover,
.dragging .splitter-handle {
  opacity: 1;
  background: var(--color-blue);
}
</style>
