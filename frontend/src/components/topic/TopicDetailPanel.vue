<template>
  <div class="topic-detail-panel">
    <detail-loading-state v-if="textLoading" data-testid="detail-text-loading" />

    <div v-else ref="previewWrap" class="detail-body">
      <div v-if="!file" class="detail-empty">
        <p>点击左侧文件可在中间预览</p>
        <p class="hint">支持 HTML 幻灯片、网页、图片、视频、音频、PDF</p>
      </div>

      <iframe
        v-else-if="preview.type === 'slides'"
        ref="previewFrame"
        :key="preview.url + '-' + viewMode"
        :src="preview.url"
        class="preview-frame"
        :class="{ 'phone-frame': viewMode === 'phone' }"
        frameborder="0"
        sandbox="allow-scripts allow-same-origin allow-forms allow-popups"
        @load="onFrameLoad"
      />

      <html-file-viewer
        v-else-if="preview.type === 'html'"
        :src="preview.url"
        :content="textContent"
        :view-mode="viewMode"
      />

      <browser-file-viewer
        v-else-if="preview.type === 'browser'"
        :data="documentPayload"
        :file-url="preview.url"
      />

      <search-file-viewer
        v-else-if="preview.type === 'search'"
        :data="documentPayload"
      />

      <knowledge-file-viewer
        v-else-if="preview.type === 'knowledge'"
        :data="documentPayload"
      />

      <pdf-file-viewer
        v-else-if="preview.type === 'pdf'"
        :src="preview.url"
      />

      <image-file-viewer
        v-else-if="preview.type === 'image'"
        :key="'img-' + preview.url"
        :src="preview.url"
        :alt="preview.name"
        :on-download="() => triggerDownload()"
      />

      <video-file-viewer
        v-else-if="preview.type === 'video'"
        :key="'vid-' + preview.url"
        :src="preview.url"
      />

      <audio-file-viewer
        v-else-if="preview.type === 'audio'"
        :key="'aud-' + preview.url"
        :src="preview.url"
        :on-download="() => triggerDownload()"
      />

      <markdown-file-viewer
        v-else-if="preview.type === 'markdown'"
        :content="textContent"
        :edit-content="editContent"
        :is-edit-mode="isEditMode"
        :view-mode="viewMode"
        @edit-input="onEditInput"
      />

      <code-file-viewer
        v-else-if="preview.type === 'code'"
        :content="textContent"
        :edit-content="editContent"
        :language="preview.language || 'plaintext'"
        :is-edit-mode="isEditMode"
        @edit-input="onEditInput"
      />

      <text-file-viewer
        v-else-if="preview.type === 'text'"
        :content="textContent"
        :edit-content="editContent"
        :is-edit-mode="isEditMode"
        @edit-input="onEditInput"
      />

      <terminal-file-viewer
        v-else-if="preview.type === 'terminal'"
        :data="specialPayload"
      />

      <file-tree-detail-viewer
        v-else-if="preview.type === 'fileTree'"
        :data="specialPayload"
      />

      <design-file-viewer
        v-else-if="preview.type === 'design'"
        :data="specialPayload"
        :file="file"
        :loading="specialLoading"
      />

      <self-media-file-viewer
        v-else-if="preview.type === 'selfMedia'"
        :data="specialPayload"
        :loading="specialLoading"
      />

      <deleted-file-viewer
        v-else-if="preview.type === 'deleted'"
        :file-name="preview.name"
      />

      <not-support-file-viewer
        v-else-if="preview.type === 'notSupport'"
        :file-name="preview.name"
        :file-extension="preview.file_extension"
        :file-size="preview.file_size"
        :download-url="downloadUrl"
      />

      <div v-else class="detail-empty">
        <p>此文件类型暂不支持内嵌预览</p>
      </div>
    </div>
  </div>
</template>

<script>
import DetailLoadingState from '@/components/detail/DetailLoadingState.vue'
import { resolveFilePreview } from '@/utils/filePreview'
import { workspaceFileUrl } from '@/services/file/WorkspaceFileApi'
import { exportProjectToPptx } from '@/services/slidePptxExport'
import MarkdownFileViewer from '@/components/detail/viewers/MarkdownFileViewer.vue'
import CodeFileViewer from '@/components/detail/viewers/CodeFileViewer.vue'
import TextFileViewer from '@/components/detail/viewers/TextFileViewer.vue'
import ImageFileViewer from '@/components/detail/viewers/ImageFileViewer.vue'
import VideoFileViewer from '@/components/detail/viewers/VideoFileViewer.vue'
import AudioFileViewer from '@/components/detail/viewers/AudioFileViewer.vue'
import HtmlFileViewer from '@/components/detail/viewers/HtmlFileViewer.vue'
import BrowserFileViewer from '@/components/detail/viewers/BrowserFileViewer.vue'
import SearchFileViewer from '@/components/detail/viewers/SearchFileViewer.vue'
import KnowledgeFileViewer from '@/components/detail/viewers/KnowledgeFileViewer.vue'
import PdfFileViewer from '@/components/detail/viewers/PdfFileViewer.vue'
import TerminalFileViewer from '@/components/detail/viewers/TerminalFileViewer.vue'
import FileTreeDetailViewer from '@/components/detail/viewers/FileTreeDetailViewer.vue'
import DesignFileViewer from '@/components/detail/viewers/DesignFileViewer.vue'
import SelfMediaFileViewer from '@/components/detail/viewers/SelfMediaFileViewer.vue'
import DeletedFileViewer from '@/components/detail/viewers/DeletedFileViewer.vue'
import NotSupportFileViewer from '@/components/detail/viewers/NotSupportFileViewer.vue'
import { resolveDocumentPreviewPayload } from '@/utils/documentFilePreview'
import { resolveSpecialPreviewPayload } from '@/utils/specialFilePreview'
import 'highlight.js/styles/github.css'

const TEXT_PREVIEW_TYPES = new Set(['markdown', 'code', 'text', 'html'])
const DOCUMENT_CONTENT_TYPES = new Set(['browser', 'search', 'knowledge'])
const SPECIAL_CONTENT_TYPES = new Set(['terminal', 'fileTree', 'design', 'selfMedia'])

export default {
  name: 'TopicDetailPanel',
  components: {
    DetailLoadingState,
    MarkdownFileViewer,
    CodeFileViewer,
    TextFileViewer,
    ImageFileViewer,
    VideoFileViewer,
    AudioFileViewer,
    HtmlFileViewer,
    BrowserFileViewer,
    SearchFileViewer,
    KnowledgeFileViewer,
    PdfFileViewer,
    TerminalFileViewer,
    FileTreeDetailViewer,
    DesignFileViewer,
    SelfMediaFileViewer,
    DeletedFileViewer,
    NotSupportFileViewer,
  },
  props: {
    file: { type: Object, default: null },
    viewMode: { type: String, default: 'desktop' },
    isEditMode: { type: Boolean, default: false },
  },
  data() {
    return {
      textContent: '',
      editContent: '',
      originalContent: '',
      documentPayload: null,
      specialPayload: null,
      textLoading: false,
      specialLoading: false,
      exporting: false,
      exportProgress: '',
      resizeObserver: null,
      viewerBgHandler: null,
      // 挂载时生成，配合 refreshKey 重挂载做 URL 防缓存
      previewRev: Date.now(),
    }
  },
  computed: {
    preview() {
      const base = resolveFilePreview(this.file)
      if (!base.url) return base
      const sep = base.url.includes('?') ? '&' : '?'
      return { ...base, url: base.url + sep + '_=' + this.previewRev }
    },
    downloadUrl() {
      if (!this.file) return '#'
      const id = this.file.id || this.file.file_id
      if (id) return workspaceFileUrl(id, { download: true })
      return '#'
    },
    showIframe() {
      return this.preview.type === 'slides'
    },
    isTextPreview() {
      return TEXT_PREVIEW_TYPES.has(this.preview.type)
    },
    needsDocumentContent() {
      return DOCUMENT_CONTENT_TYPES.has(this.preview.type)
    },
    needsSpecialContent() {
      return SPECIAL_CONTENT_TYPES.has(this.preview.type)
    },
  },
  watch: {
    file: {
      immediate: true,
      handler() {
        this.loadTextIfNeeded()
        this.$nextTick(() => {
          this.bindResize()
          this.bindViewerBg()
        })
      },
    },
    viewMode() {
      if (this.isEditMode) {
        this.$emit('cancel-edit')
      }
      this.$nextTick(() => this.bindResize())
    },
    isEditMode(val) {
      if (val) {
        this.editContent = this.textContent || ''
        this.originalContent = this.textContent || ''
      } else {
        this.editContent = ''
        this.originalContent = ''
      }
    },
  },
  beforeDestroy() {
    this.unbindResize()
    this.unbindViewerBg()
  },
  methods: {
    async loadTextIfNeeded() {
      this.textContent = ''
      this.editContent = ''
      this.originalContent = ''
      this.documentPayload = null
      this.specialPayload = null

      if (!this.file) {
        this.textLoading = false
        this.specialLoading = false
        return
      }

      if (this.preview.type === 'deleted' || this.preview.type === 'notSupport') {
        this.textLoading = false
        this.specialLoading = false
        return
      }

      if (this.needsSpecialContent) {
        await this.loadSpecialContent()
        return
      }

      if (this.needsDocumentContent) {
        await this.loadDocumentContent()
        return
      }

      if (!this.isTextPreview) {
        this.textLoading = false
        return
      }
      this.textLoading = true
      try {
        const resp = await fetch(this.preview.url, { cache: 'no-store' })
        this.textContent = await resp.text()
        if (this.isEditMode) {
          this.editContent = this.textContent
          this.originalContent = this.textContent
        }
      } catch (e) {
        this.textContent = '无法加载文件内容'
      } finally {
        this.textLoading = false
      }
    },
    async loadSpecialContent() {
      this.textLoading = true
      this.specialLoading = true
      try {
        let raw = ''
        if (this.file.content) {
          raw = typeof this.file.content === 'string'
            ? this.file.content
            : JSON.stringify(this.file.content)
        } else {
          const resp = await fetch(this.preview.url, { cache: 'no-store' })
          raw = await resp.text()
        }
        this.specialPayload = resolveSpecialPreviewPayload(
          this.preview.type,
          raw,
          this.file,
        )
      } catch (e) {
        this.specialPayload = resolveSpecialPreviewPayload(
          this.preview.type,
          '',
          this.file,
        )
      } finally {
        this.textLoading = false
        this.specialLoading = false
      }
    },
    async loadDocumentContent() {
      this.textLoading = true
      try {
        let raw = ''
        if (this.file.content) {
          raw = typeof this.file.content === 'string'
            ? this.file.content
            : JSON.stringify(this.file.content)
        } else {
          const resp = await fetch(this.preview.url, { cache: 'no-store' })
          raw = await resp.text()
        }
        this.documentPayload = resolveDocumentPreviewPayload(
          this.preview.type,
          raw,
          this.file,
        )
      } catch (e) {
        this.documentPayload = null
      } finally {
        this.textLoading = false
      }
    },
    onEditInput(value) {
      this.editContent = value
      const dirty = this.editContent !== this.originalContent
      this.$emit('content-change', { content: this.editContent, dirty })
    },
    getEditContent() {
      return this.editContent
    },
    isDirty() {
      return this.editContent !== this.originalContent
    },
    markSaved(content) {
      const next = content != null ? content : this.editContent
      this.textContent = next
      this.editContent = next
      this.originalContent = next
      this.$emit('content-change', { content: next, dirty: false })
    },
    async getCopyText() {
      if (this.isTextPreview) {
        if (!this.textContent) await this.loadTextIfNeeded()
        return this.textContent
      }
      return ''
    },
    triggerDownload() {
      if (this.preview.type === 'slides') {
        this.downloadPptx()
        return
      }
      if (this.preview.url) {
        const a = document.createElement('a')
        a.href = this.downloadUrl
        a.download = this.preview.name || ''
        a.target = '_blank'
        a.rel = 'noopener'
        a.click()
      }
    },
    onFrameLoad() {
      this.bindResize()
      this.bindViewerBg()
    },
    bindViewerBg() {
      this.unbindViewerBg()
      if (this.preview.type !== 'slides') return
      this.viewerBgHandler = (event) => {
        if (!event.data || event.data.type !== 'slide-viewer-bg') return
        const wrap = this.$refs.previewWrap
        if (wrap && event.data.color) wrap.style.background = event.data.color
      }
      window.addEventListener('message', this.viewerBgHandler)
    },
    unbindViewerBg() {
      if (this.viewerBgHandler) {
        window.removeEventListener('message', this.viewerBgHandler)
        this.viewerBgHandler = null
      }
    },
    bindResize() {
      this.unbindResize()
      const el = this.$refs.previewWrap
      if (!el || typeof ResizeObserver === 'undefined') return
      this.resizeObserver = new ResizeObserver(() => {
        const iframe = this.$refs.previewFrame
        if (iframe && iframe.contentWindow) {
          try { iframe.contentWindow.dispatchEvent(new Event('resize')) } catch (e) { /* ignore */ }
        }
      })
      this.resizeObserver.observe(el)
    },
    unbindResize() {
      if (this.resizeObserver) {
        this.resizeObserver.disconnect()
        this.resizeObserver = null
      }
    },
    async downloadPptx() {
      if (!this.preview.project || this.exporting) return
      this.exporting = true
      this.exportProgress = '导出中...'
      try {
        await exportProjectToPptx(this.preview.project, {
          onProgress: (current, total) => {
            this.exportProgress = total > 1 ? `导出中 ${current}/${total}` : '导出中...'
          },
        })
        this.$message && this.$message.success('PPTX 已下载')
      } catch (e) {
        console.error('PPTX 导出失败:', e)
        const msg = e && e.message ? e.message : '导出失败'
        if (this.$message) this.$message.error(msg)
      } finally {
        this.exporting = false
        this.exportProgress = ''
      }
    },
  },
}
</script>

<style scoped>
.topic-detail-panel {
  height: 100%;
  display: flex;
  flex-direction: column;
  min-height: 0;
  flex: 1;
}
.detail-body {
  flex: 1;
  min-height: 0;
  position: relative;
  background: #ffffff;
  overflow: hidden;
}
.preview-frame {
  width: 100%;
  height: 100%;
  border: none;
  display: block;
}
.preview-frame.phone-frame {
  width: 416px;
  max-width: calc(100% - 32px);
  height: calc(100% - 40px);
  margin: 20px auto;
  border-radius: 8px;
  box-shadow: 0 4px 14px rgba(0, 0, 0, 0.1);
}
.preview-image {
  max-width: 100%;
  max-height: 100%;
  object-fit: contain;
  display: block;
  margin: 0 auto;
  padding: 16px;
}
.detail-empty {
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  color: #999;
  font-size: 14px;
  gap: 8px;
}
.detail-empty .hint { font-size: 12px; color: #bbb; }
.download-link {
  color: #7c5cfc;
  text-decoration: none;
}
</style>
