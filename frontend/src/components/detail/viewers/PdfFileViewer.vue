<template>
  <div class="pdf-file-viewer" data-testid="pdf-file-viewer">
    <div v-if="loading" class="viewer-state" data-testid="pdf-loading">
      <span class="loading-spinner" />
      <span>加载 PDF 中…</span>
    </div>

    <div v-else-if="loadError" class="viewer-state" data-testid="pdf-error">
      <p>PDF 加载失败</p>
      <p class="hint">{{ loadError }}</p>
      <a v-if="src" :href="src" target="_blank" rel="noopener" class="fallback-link">在新窗口打开</a>
    </div>

    <template v-else>
      <div class="pdf-toolbar" data-testid="pdf-toolbar">
        <span class="pdf-label">PDF 阅读器</span>
        <button type="button" class="tool-btn" data-testid="pdf-reload" @click="reload">刷新</button>
        <a
          v-if="src"
          :href="src"
          target="_blank"
          rel="noopener"
          class="tool-btn link"
          data-testid="pdf-open-new"
        >新窗口打开</a>
      </div>
      <iframe
        :key="iframeKey"
        :src="iframeSrc"
        class="pdf-frame"
        frameborder="0"
        data-testid="pdf-iframe"
        @load="onLoad"
      />
    </template>
  </div>
</template>

<script>
export default {
  name: 'PdfFileViewer',
  props: {
    src: { type: String, default: '' },
  },
  data() {
    return {
      loading: true,
      loadError: '',
      iframeKey: 0,
    }
  },
  computed: {
    iframeSrc() {
      if (!this.src) return ''
      return this.src
    },
  },
  watch: {
    src: {
      immediate: true,
      handler(val) {
        this.loading = !!val
        this.loadError = val ? '' : '缺少 PDF 地址'
      },
    },
  },
  methods: {
    onLoad() {
      this.loading = false
      this.loadError = ''
    },
    reload() {
      this.loading = true
      this.iframeKey += 1
    },
  },
}
</script>

<style scoped>
.pdf-file-viewer {
  height: 100%;
  display: flex;
  flex-direction: column;
  min-height: 0;
  background: #525659;
}
.pdf-toolbar {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 6px 12px;
  background: #323639;
  color: #e5e7eb;
  font-size: 12px;
}
.pdf-label { flex: 1; }
.tool-btn {
  border: 1px solid #4b5563;
  background: transparent;
  color: #e5e7eb;
  border-radius: 4px;
  padding: 3px 8px;
  font-size: 12px;
  cursor: pointer;
  text-decoration: none;
}
.tool-btn:hover { border-color: #9ca3af; }
.pdf-frame {
  flex: 1;
  width: 100%;
  border: none;
  min-height: 0;
  background: #525659;
}
.viewer-state {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  color: #d1d5db;
  font-size: 13px;
}
.viewer-state .hint { font-size: 12px; color: #9ca3af; }
.fallback-link { color: #a78bfa; font-size: 12px; }
.loading-spinner {
  width: 20px;
  height: 20px;
  border: 2px solid #4b5563;
  border-top-color: #a78bfa;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}
@keyframes spin { to { transform: rotate(360deg); } }
</style>
