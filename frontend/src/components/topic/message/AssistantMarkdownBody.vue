<template>
  <div
    class="assistant-markdown-body"
    :class="{ streaming: isStreaming }"
    data-testid="assistant-markdown-body"
  >
    <div class="markdown-content" v-html="renderedHtml" />
    <span v-if="isStreaming" class="streaming-cursor" aria-hidden="true">▊</span>
  </div>
</template>

<script>
import { renderMarkdownHtml } from '@/utils/markdownRenderer'

export default {
  name: 'AssistantMarkdownBody',
  props: {
    content: { type: String, default: '' },
    isStreaming: { type: Boolean, default: false },
  },
  computed: {
    renderedHtml() {
      if (!this.content) return ''
      return renderMarkdownHtml(this.content)
    },
  },
}
</script>

<style scoped>
.assistant-markdown-body {
  position: relative;
  width: 100%;
  min-width: 0;
  font-size: 14px;
  line-height: 1.65;
  color: #111827;
  word-break: break-word;
}
.markdown-content >>> pre {
  background: #f5f5f5;
  border: 1px solid #e5e7eb;
  border-radius: 6px;
  padding: 12px;
  overflow-x: auto;
  font-family: 'SF Mono', Menlo, monospace;
  font-size: 12px;
  line-height: 1.5;
  margin: 8px 0;
}
.markdown-content >>> code {
  background: #f5f5f5;
  padding: 2px 6px;
  border-radius: 3px;
  font-family: 'SF Mono', Menlo, monospace;
  font-size: 12px;
}
.markdown-content >>> pre code {
  background: none;
  padding: 0;
}
.markdown-content >>> a {
  color: #3b82f6;
  text-decoration: none;
}
.markdown-content >>> a:hover { text-decoration: underline; }
.markdown-content >>> p { margin: 4px 0; }
.markdown-content >>> ul,
.markdown-content >>> ol { margin: 4px 0; padding-left: 20px; }
.streaming-cursor {
  display: inline-block;
  animation: blink 1s step-end infinite;
  color: #7c5cfc;
  font-weight: 600;
}
@keyframes blink { 50% { opacity: 0; } }
</style>
