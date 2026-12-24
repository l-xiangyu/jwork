<template>
  <div class="html-file-viewer" data-testid="html-file-viewer">
    <div
      v-if="loading && viewMode !== 'code'"
      class="viewer-state viewer-overlay"
      data-testid="html-loading"
    >
      <span class="loading-spinner" />
      <span>加载中…</span>
    </div>

    <div v-if="loadError && viewMode !== 'code'" class="viewer-state" data-testid="html-error">
      <p>网页加载失败</p>
      <p class="hint">{{ loadError }}</p>
    </div>

    <pre
      v-if="viewMode === 'code'"
      class="html-source-view"
      data-testid="html-source-view"
    ><code>{{ content }}</code></pre>

    <iframe
      v-show="viewMode !== 'code' && !loadError"
      :key="iframeKey"
      :src="iframeSrc"
      :srcdoc="iframeSrcdoc"
      class="html-preview-frame"
      :class="{ 'phone-frame': viewMode === 'phone', 'is-loading': loading }"
      frameborder="0"
      sandbox="allow-scripts allow-same-origin allow-forms allow-popups"
      data-testid="html-preview-iframe"
      @load="onLoad"
      @error="onError"
    />
  </div>
</template>

<script>
import { prepareHtmlForPreview } from '@/utils/htmlPreviewPrepare'

export default {
  name: 'HtmlFileViewer',
  props: {
    src: { type: String, default: '' },
    content: { type: String, default: '' },
    viewMode: { type: String, default: 'desktop' },
  },
  data() {
    return {
      loading: true,
      loadError: '',
      loadTimer: null,
    }
  },
  computed: {
    useSrcdoc() {
      const text = (this.content || '').trim()
      if (!text || text === '无法加载文件内容') {
        return false
      }
      // 已 fetch 到内容时用 srcdoc + 本地静态资源重写，预览更稳定
      return true
    },
    iframeSrc() {
      return this.useSrcdoc ? undefined : (this.src || undefined)
    },
    iframeSrcdoc() {
      return this.useSrcdoc ? prepareHtmlForPreview(this.content) : undefined
    },
    iframeKey() {
      if (this.useSrcdoc) return 'srcdoc-' + this.viewMode + '-' + this.content.length
      return (this.src || '') + '-' + this.viewMode
    },
  },
  watch: {
    src: {
      immediate: true,
      handler() {
        this.resetLoadingState()
      },
    },
    content() {
      this.resetLoadingState()
    },
    viewMode(val) {
      if (val === 'code') {
        this.clearLoadTimer()
        this.loading = false
        this.loadError = ''
      } else {
        this.resetLoadingState()
      }
    },
  },
  beforeDestroy() {
    this.clearLoadTimer()
  },
  methods: {
    clearLoadTimer() {
      if (this.loadTimer) {
        clearTimeout(this.loadTimer)
        this.loadTimer = null
      }
    },
    resetLoadingState() {
      this.clearLoadTimer()
      if (this.viewMode === 'code') {
        this.loading = false
        this.loadError = ''
        return
      }
      if (!this.src && !(this.content && this.content.trim())) {
        this.loading = false
        this.loadError = '缺少预览地址'
        return
      }
      // iframe 必须始终挂载，否则 src 模式永远不会触发 load
      this.loading = true
      this.loadError = ''
      if (this.useSrcdoc) {
        this.loading = false
        return
      }
      this.loadTimer = setTimeout(() => {
        if (this.loading) {
          this.loading = false
          this.loadError = '预览加载超时，请尝试刷新'
        }
      }, 12000)
    },
    onLoad() {
      this.clearLoadTimer()
      this.loading = false
      this.loadError = ''
    },
    onError() {
      this.clearLoadTimer()
      this.loading = false
      this.loadError = '无法渲染网页'
    },
  },
}
</script>

<style scoped>
.html-file-viewer {
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
  position: relative;
}
.viewer-overlay {
  position: absolute;
  inset: 0;
  z-index: 2;
  background: rgba(255, 255, 255, 0.85);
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
.viewer-state .hint { font-size: 12px; color: #9ca3af; }
.loading-spinner {
  width: 20px;
  height: 20px;
  border: 2px solid #e5e7eb;
  border-top-color: #7c5cfc;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}
@keyframes spin { to { transform: rotate(360deg); } }
.html-preview-frame {
  flex: 1;
  width: 100%;
  border: none;
  min-height: 0;
}
.html-preview-frame.is-loading {
  visibility: hidden;
}
.html-preview-frame.phone-frame {
  width: 416px;
  max-width: calc(100% - 32px);
  height: calc(100% - 40px);
  margin: 20px auto;
  border-radius: 8px;
  box-shadow: 0 4px 14px rgba(0, 0, 0, 0.1);
}
.html-source-view {
  flex: 1;
  margin: 0;
  padding: 16px;
  overflow: auto;
  background: #f8fafc;
  font-size: 13px;
  line-height: 1.5;
  white-space: pre-wrap;
  word-break: break-word;
}
</style>
