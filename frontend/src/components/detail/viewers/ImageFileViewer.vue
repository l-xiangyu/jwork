<template>
  <div
    class="image-file-viewer"
    data-testid="image-file-viewer"
    @wheel.prevent="onWheel"
    @mousedown="onMouseDown"
    @mousemove="onMouseMove"
    @mouseup="onMouseUp"
    @mouseleave="onMouseUp"
  >
    <!-- Loading -->
    <div v-if="loading" class="viewer-state" data-testid="image-loading">
      <span class="loading-spinner" />
      <span>加载中…</span>
    </div>

    <!-- Error -->
    <div v-else-if="loadError" class="viewer-state" data-testid="image-error">
      <p>图片加载失败</p>
      <p class="hint">{{ loadError }}</p>
    </div>

    <!-- Normal -->
    <div v-else class="viewer-main">
      <!-- Toolbar overlay -->
      <div class="viewer-toolbar" data-testid="image-toolbar">
        <button
          class="tool-btn"
          title="缩小"
          :disabled="scale <= 0.2"
          data-testid="zoom-out-btn"
          @click="zoomOut"
        >−</button>
        <input
          class="zoom-slider"
          type="range"
          title="缩放"
          :min="10"
          :max="500"
          :value="Math.round(scale * 100)"
          data-testid="zoom-slider"
          @input="onZoomSlider"
        />
        <span class="zoom-label" data-testid="zoom-label">{{ Math.round(scale * 100) }}%</span>
        <button
          class="tool-btn"
          title="放大"
          :disabled="scale >= 5"
          data-testid="zoom-in-btn"
          @click="zoomIn"
        >+</button>
        <button
          class="tool-btn"
          title="1:1"
          data-testid="reset-btn"
          @click="resetView"
        >1:1</button>
        <button
          class="tool-btn"
          title="旋转"
          data-testid="rotate-btn"
          @click="rotate"
        >↻</button>
        <button
          v-if="onDownload"
          class="tool-btn"
          title="下载"
          data-testid="download-btn"
          @click="onDownload()"
        >⬇</button>
      </div>

      <!-- Image container -->
      <div class="viewer-canvas" data-testid="image-canvas">
        <img
          ref="imageEl"
          :src="src"
          :alt="alt"
          :style="imageStyle"
          class="viewer-image"
          draggable="false"
          data-testid="preview-img"
          @load="onImageLoad"
          @error="onImageError"
        />
      </div>

      <!-- Navigation arrows -->
      <button
        v-if="canPrev"
        class="nav-arrow nav-prev"
        title="上一张"
        data-testid="nav-prev-btn"
        @click="$emit('prev')"
      >〈</button>
      <button
        v-if="canNext"
        class="nav-arrow nav-next"
        title="下一张"
        data-testid="nav-next-btn"
        @click="$emit('next')"
      >〉</button>
    </div>
  </div>
</template>

<script>
/**
 * 图片查看器 — 对齐原版 MagicImagePreview 核心交互
 * 支持：鼠标滚轮缩放 / 拖拽平移 / 90°旋转 / 1:1重置 / 滑块缩放
 */
const STEP = 0.1
const MIN_SCALE = 0.1
const MAX_SCALE = 5

export default {
  name: 'ImageFileViewer',
  props: {
    src: { type: String, default: '' },
    alt: { type: String, default: '' },
    onDownload: { type: Function, default: null },
    canPrev: { type: Boolean, default: false },
    canNext: { type: Boolean, default: false },
  },
  data() {
    return {
      scale: 1,
      rotateDeg: 0,
      offsetX: 0,
      offsetY: 0,
      dragging: false,
      dragStartX: 0,
      dragStartY: 0,
      dragOffsetStartX: 0,
      dragOffsetStartY: 0,
      loading: true,
      loadError: '',
    }
  },
  computed: {
    imageStyle() {
      return {
        transform: `translate(${this.offsetX}px, ${this.offsetY}px) rotate(${this.rotateDeg}deg) scale(${this.scale})`,
        cursor: this.dragging ? 'grabbing' : 'grab',
      }
    },
  },
  methods: {
    /* ---- zoom ---- */
    zoomIn() {
      const next = this.scale + STEP
      if (next > MAX_SCALE) return
      this.scale = Math.round(next * 100) / 100
    },
    zoomOut() {
      const next = this.scale - STEP
      if (next < MIN_SCALE) return
      this.scale = Math.round(next * 100) / 100
    },
    onWheel(e) {
      const delta = e.deltaY > 0 ? -STEP : STEP
      const next = this.scale + delta
      if (next < MIN_SCALE || next > MAX_SCALE) return
      this.scale = Math.round(next * 100) / 100
    },
    onZoomSlider(e) {
      this.scale = Math.round(Number(e.target.value)) / 100
    },

    /* ---- rotat ---- */
    rotate() {
      this.rotateDeg = (this.rotateDeg + 90) % 360
    },

    /* ---- reset ---- */
    resetView() {
      this.scale = 1
      this.rotateDeg = 0
      this.offsetX = 0
      this.offsetY = 0
    },

    /* ---- pan drag ---- */
    onMouseDown(e) {
      // Only drag with primary button
      if (e.button !== 0) return
      this.dragging = true
      this.dragStartX = e.clientX
      this.dragStartY = e.clientY
      this.dragOffsetStartX = this.offsetX
      this.dragOffsetStartY = this.offsetY
    },
    onMouseMove(e) {
      if (!this.dragging) return
      const dx = e.clientX - this.dragStartX
      const dy = e.clientY - this.dragStartY
      this.offsetX = this.dragOffsetStartX + dx
      this.offsetY = this.dragOffsetStartY + dy
    },
    onMouseUp() {
      this.dragging = false
    },

    /* ---- lifecycle ---- */
    onImageLoad() {
      this.loading = false
      this.loadError = ''
    },
    onImageError() {
      this.loading = false
      this.loadError = '图片无法显示'
    },
  },
}
</script>

<style scoped>
.image-file-viewer {
  width: 100%;
  height: 100%;
  display: flex;
  flex-direction: column;
  background: #1a1a2e;
  position: relative;
  overflow: hidden;
  user-select: none;
}

.viewer-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  height: 100%;
  color: #999;
  font-size: 14px;
  gap: 8px;
}
.viewer-state .hint { font-size: 12px; color: #666; }

.loading-spinner {
  width: 20px;
  height: 20px;
  border: 2px solid rgba(255,255,255,0.15);
  border-top-color: #7c5cfc;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}
@keyframes spin { to { transform: rotate(360deg); } }

/* ---- main ---- */
.viewer-main {
  flex: 1;
  position: relative;
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: center;
}

/* ---- toolbar overlay ---- */
.viewer-toolbar {
  position: absolute;
  bottom: 16px;
  left: 50%;
  transform: translateX(-50%);
  z-index: 10;
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 6px 12px;
  background: rgba(0,0,0,0.65);
  border-radius: 8px;
  backdrop-filter: blur(6px);
}
.tool-btn {
  width: 28px;
  height: 28px;
  border: none;
  background: rgba(255,255,255,0.12);
  color: #fff;
  border-radius: 4px;
  font-size: 14px;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  line-height: 1;
}
.tool-btn:hover { background: rgba(255,255,255,0.25); }
.tool-btn:active { background: rgba(255,255,255,0.35); }
.tool-btn:disabled { opacity: 0.3; cursor: not-allowed; }
.zoom-slider {
  width: 80px;
  height: 4px;
  cursor: pointer;
  accent-color: #7c5cfc;
}
.zoom-label {
  color: #fff;
  font-size: 12px;
  min-width: 36px;
  text-align: center;
}

/* ---- canvas ---- */
.viewer-canvas {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
}
.viewer-image {
  max-width: 90%;
  max-height: 90%;
  object-fit: contain;
  transition: transform 0.1s ease-out;
  transform-origin: center center;
}

/* ---- nav arrows ---- */
.nav-arrow {
  position: absolute;
  top: 50%;
  transform: translateY(-50%);
  z-index: 10;
  width: 40px;
  height: 40px;
  border: none;
  background: rgba(0,0,0,0.5);
  color: #fff;
  font-size: 20px;
  border-radius: 50%;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
}
.nav-arrow:hover { background: rgba(0,0,0,0.75); }
.nav-prev { left: 12px; }
.nav-next { right: 12px; }
</style>

