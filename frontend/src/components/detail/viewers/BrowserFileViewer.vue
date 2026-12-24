<template>
  <div class="browser-file-viewer" data-testid="browser-file-viewer">
    <div v-if="loading" class="viewer-state" data-testid="browser-loading">
      <span class="loading-spinner" />
      <span>加载中…</span>
    </div>

    <template v-else>
      <div v-if="url" class="browser-toolbar" data-testid="browser-toolbar">
        <span class="browser-url" :title="url">{{ url }}</span>
        <button type="button" class="open-btn" data-testid="browser-open-url" @click="openUrl">
          打开网页
        </button>
      </div>

      <div class="browser-content">
        <img
          v-if="screenshotSrc"
          :src="screenshotSrc"
          :alt="title || '网页截图'"
          class="browser-screenshot"
          data-testid="browser-screenshot"
          @error="onImageError"
        />
        <iframe
          v-else-if="url"
          :src="url"
          class="browser-iframe"
          frameborder="0"
          sandbox="allow-scripts allow-same-origin allow-forms allow-popups"
          data-testid="browser-iframe"
        />
        <div v-else class="viewer-state" data-testid="browser-empty">
          <p>暂无网页预览</p>
        </div>
      </div>
    </template>
  </div>
</template>

<script>
export default {
  name: 'BrowserFileViewer',
  props: {
    data: { type: Object, default: () => ({}) },
    fileUrl: { type: String, default: '' },
  },
  data() {
    return {
      loading: false,
      imageError: false,
    }
  },
  computed: {
    url() {
      return (this.data && this.data.url) || ''
    },
    title() {
      return (this.data && this.data.title) || ''
    },
    screenshotSrc() {
      if (this.imageError) return ''
      const shot = (this.data && this.data.screenshot) || ''
      if (!shot) return ''
      if (/^https?:\/\//i.test(shot) || shot.startsWith('data:') || shot.startsWith('blob:')) {
        return shot
      }
      if (this.fileUrl && shot === this.fileUrl) return this.fileUrl
      return shot
    },
  },
  watch: {
    data: {
      immediate: true,
      handler() {
        this.imageError = false
        this.loading = false
      },
    },
  },
  methods: {
    openUrl() {
      if (this.url) window.open(this.url, '_blank', 'noopener')
    },
    onImageError() {
      this.imageError = true
    },
  },
}
</script>

<style scoped>
.browser-file-viewer {
  height: 100%;
  display: flex;
  flex-direction: column;
  min-height: 0;
  background: #f3f4f6;
}
.browser-toolbar {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 12px;
  border-bottom: 1px solid #e5e7eb;
  background: #fff;
}
.browser-url {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 12px;
  color: #6b7280;
}
.open-btn {
  flex-shrink: 0;
  border: 1px solid #e5e7eb;
  background: #fff;
  border-radius: 6px;
  padding: 4px 10px;
  font-size: 12px;
  cursor: pointer;
  color: #374151;
}
.open-btn:hover { border-color: #7c5cfc; color: #7c5cfc; }
.browser-content {
  flex: 1;
  min-height: 0;
  overflow: auto;
  display: flex;
  align-items: flex-start;
  justify-content: center;
  padding: 16px;
}
.browser-screenshot {
  max-width: 100%;
  height: auto;
  border-radius: 8px;
  box-shadow: 0 4px 16px rgba(0, 0, 0, 0.08);
}
.browser-iframe {
  width: 100%;
  height: 100%;
  min-height: 400px;
  border: none;
  background: #fff;
  border-radius: 8px;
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
</style>
