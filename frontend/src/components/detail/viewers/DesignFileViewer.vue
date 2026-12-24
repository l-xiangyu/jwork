<template>
  <div class="design-file-viewer" data-testid="design-file-viewer">
    <div v-if="loading" class="viewer-state" data-testid="design-loading">
      <span class="loading-spinner" />
      <span>加载设计项目中…</span>
    </div>
    <template v-else>
      <div class="design-header">
        <span class="design-badge">设计</span>
        <h3 class="design-title">{{ projectName }}</h3>
        <span v-if="elementCount > 0" class="design-meta">{{ elementCount }} 个画布元素</span>
      </div>
      <div class="design-canvas" data-testid="design-canvas">
        <div class="canvas-grid" />
        <div v-if="elements.length" class="canvas-elements">
          <div
            v-for="element in visibleElements"
            :key="element.id"
            class="canvas-element"
            :style="elementStyle(element)"
          >
            <span class="element-label">{{ elementLabel(element) }}</span>
          </div>
        </div>
        <div v-else class="canvas-empty">
          <span class="canvas-icon">🎨</span>
          <p>设计画布预览</p>
          <p class="hint">画布元素将在 AI 生成设计后显示</p>
        </div>
      </div>
      <div v-if="childFiles.length" class="design-assets">
        <div class="assets-title">项目文件</div>
        <div class="assets-list">
          <div
            v-for="child in childFiles"
            :key="child.path || child.name"
            class="asset-item"
          >
            <span>{{ child.dir ? '📁' : '📄' }}</span>
            <span>{{ child.name }}</span>
          </div>
        </div>
      </div>
    </template>
  </div>
</template>

<script>
export default {
  name: 'DesignFileViewer',
  props: {
    data: { type: Object, default: () => ({}) },
    file: { type: Object, default: null },
    loading: { type: Boolean, default: false },
  },
  computed: {
    projectName() {
      return (this.data && this.data.name) || (this.file && this.file.name) || '设计项目'
    },
    elements() {
      return (this.data && this.data.elements) || []
    },
    elementCount() {
      return (this.data && this.data.elementCount) || this.elements.length
    },
    visibleElements() {
      return this.elements.slice(0, 12)
    },
    childFiles() {
      const children = (this.file && this.file.children) || []
      return children.map((child) => ({
        name: child.name || child.file_name || '',
        path: child.path || child.relative_file_path || '',
        dir: !!(child.dir || child.is_directory),
      })).filter((c) => c.name)
    },
  },
  methods: {
    elementLabel(element) {
      return element.name || element.type || element.id || '元素'
    },
    elementStyle(element) {
      const x = Number(element.x) || 0
      const y = Number(element.y) || 0
      const w = Math.max(Number(element.width) || 80, 40)
      const h = Math.max(Number(element.height) || 40, 24)
      return {
        left: `${Math.min(x, 80)}%`,
        top: `${Math.min(y, 70)}%`,
        width: `${Math.min(w, 200)}px`,
        height: `${Math.min(h, 120)}px`,
      }
    },
  },
}
</script>

<style scoped>
.design-file-viewer {
  height: 100%;
  display: flex;
  flex-direction: column;
  min-height: 0;
  background: #f8fafc;
}
.viewer-state {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  color: #6b7280;
  font-size: 13px;
}
.loading-spinner {
  width: 20px;
  height: 20px;
  border: 2px solid #e5e7eb;
  border-top-color: #7c5cfc;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}
@keyframes spin { to { transform: rotate(360deg); } }
.design-header {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 12px 16px;
  border-bottom: 1px solid #e5e7eb;
  background: #fff;
}
.design-badge {
  font-size: 11px;
  padding: 2px 8px;
  border-radius: 999px;
  background: #ede9fe;
  color: #7c3aed;
  font-weight: 600;
}
.design-title {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
  color: #111827;
}
.design-meta {
  font-size: 12px;
  color: #9ca3af;
}
.design-canvas {
  flex: 1;
  position: relative;
  min-height: 240px;
  margin: 16px;
  border-radius: 12px;
  border: 1px solid #e5e7eb;
  background: #fff;
  overflow: hidden;
}
.canvas-grid {
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(#f3f4f6 1px, transparent 1px),
    linear-gradient(90deg, #f3f4f6 1px, transparent 1px);
  background-size: 24px 24px;
}
.canvas-elements {
  position: relative;
  width: 100%;
  height: 100%;
}
.canvas-element {
  position: absolute;
  border: 1px dashed #a78bfa;
  background: rgba(167, 139, 250, 0.12);
  border-radius: 6px;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 4px;
}
.element-label {
  font-size: 11px;
  color: #6d28d9;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  max-width: 100%;
}
.canvas-empty {
  position: relative;
  z-index: 1;
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  color: #9ca3af;
}
.canvas-icon { font-size: 36px; }
.canvas-empty .hint { font-size: 12px; color: #d1d5db; }
.design-assets {
  padding: 0 16px 16px;
}
.assets-title {
  font-size: 12px;
  font-weight: 600;
  color: #6b7280;
  margin-bottom: 8px;
}
.assets-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.asset-item {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 4px 10px;
  border-radius: 8px;
  background: #fff;
  border: 1px solid #e5e7eb;
  font-size: 12px;
  color: #374151;
}
</style>
