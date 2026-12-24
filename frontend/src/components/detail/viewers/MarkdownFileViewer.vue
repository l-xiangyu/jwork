<template>
  <div class="markdown-file-viewer" data-testid="markdown-file-viewer">
    <textarea
      v-if="isEditMode"
      ref="editTextarea"
      class="edit-textarea"
      :value="editContent"
      data-testid="markdown-edit-textarea"
      @input="onEditInput"
    />
    <div
      v-else-if="viewMode === 'code'"
      class="source-view"
      data-testid="markdown-source-view"
    >
      <pre class="hljs"><code v-html="highlightedSource" /></pre>
    </div>
    <div
      v-else
      class="markdown-body"
      :class="{ 'phone-frame': viewMode === 'phone' }"
      data-testid="markdown-rendered-view"
      v-html="renderedHtml"
    />
  </div>
</template>

<script>
import { renderMarkdownHtml } from '@/utils/markdownRenderer'
import { highlightCode } from '@/utils/codeHighlight'

export default {
  name: 'MarkdownFileViewer',
  props: {
    content: { type: String, default: '' },
    editContent: { type: String, default: '' },
    isEditMode: { type: Boolean, default: false },
    viewMode: { type: String, default: 'desktop' },
  },
  computed: {
    renderedHtml() {
      return renderMarkdownHtml(this.content)
    },
    highlightedSource() {
      return highlightCode(this.content, 'markdown')
    },
  },
  watch: {
    isEditMode(val) {
      if (val) {
        this.$nextTick(() => {
          const el = this.$refs.editTextarea
          if (el) el.focus()
        })
      }
    },
  },
  methods: {
    onEditInput(e) {
      this.$emit('edit-input', e.target.value)
    },
  },
}
</script>

<style scoped>
.markdown-file-viewer {
  height: 100%;
  overflow: hidden;
  display: flex;
  flex-direction: column;
}
.edit-textarea {
  width: 100%;
  height: 100%;
  margin: 0;
  padding: 16px;
  border: none;
  resize: none;
  outline: none;
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 13px;
  line-height: 1.6;
  box-sizing: border-box;
}
.source-view {
  height: 100%;
  overflow: auto;
  background: #fafafa;
}
.source-view pre {
  margin: 0;
  padding: 16px;
  font-size: 13px;
  line-height: 1.6;
  min-height: 100%;
  box-sizing: border-box;
}
.markdown-body {
  height: 100%;
  padding: 16px 24px;
  overflow: auto;
  font-size: 14px;
  line-height: 1.7;
  color: #1a1a2e;
  background: #fff;
}
.markdown-body.phone-frame {
  max-width: 416px;
  margin: 20px auto;
  height: calc(100% - 40px);
  border-radius: 8px;
  border: 1px solid #e5e7eb;
  box-shadow: 0 4px 14px rgba(0, 0, 0, 0.1);
}
</style>

<style>
/* Markdown 排版 — 对齐原版富文本预览 */
.markdown-body >>> h1,
.markdown-body >>> h2,
.markdown-body >>> h3 {
  margin: 1em 0 0.5em;
  font-weight: 600;
  line-height: 1.3;
}
.markdown-body >>> h1 { font-size: 1.75em; }
.markdown-body >>> h2 { font-size: 1.4em; }
.markdown-body >>> h3 { font-size: 1.15em; }
.markdown-body >>> p { margin: 0.5em 0; }
.markdown-body >>> ul,
.markdown-body >>> ol { margin: 0.5em 0; padding-left: 1.5em; }
.markdown-body >>> blockquote {
  margin: 0.5em 0;
  padding-left: 12px;
  border-left: 3px solid #d1d5db;
  color: #6b7280;
}
.markdown-body >>> pre {
  margin: 0.75em 0;
  padding: 12px;
  border-radius: 6px;
  background: #f3f4f6;
  overflow-x: auto;
  font-size: 12px;
}
.markdown-body >>> code {
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 0.9em;
}
.markdown-body >>> p code,
.markdown-body >>> li code {
  padding: 2px 4px;
  border-radius: 3px;
  background: #f3f4f6;
}
.markdown-body >>> table {
  border-collapse: collapse;
  margin: 0.75em 0;
  width: 100%;
}
.markdown-body >>> th,
.markdown-body >>> td {
  border: 1px solid #e5e7eb;
  padding: 6px 10px;
  text-align: left;
}
.markdown-body >>> th {
  background: #f9fafb;
  font-weight: 600;
}
.markdown-body >>> a {
  color: #7c5cfc;
  text-decoration: none;
}
.markdown-body >>> a:hover {
  text-decoration: underline;
}
</style>
