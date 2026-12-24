<template>
  <div class="code-file-viewer" data-testid="code-file-viewer">
    <textarea
      v-if="isEditMode"
      ref="editTextarea"
      class="edit-textarea"
      :value="editContent"
      data-testid="code-edit-textarea"
      @input="onEditInput"
    />
    <div v-else class="code-view" data-testid="code-highlight-view">
      <pre class="hljs"><code v-html="highlightedCode" /></pre>
    </div>
  </div>
</template>

<script>
import { highlightCode } from '@/utils/codeHighlight'

export default {
  name: 'CodeFileViewer',
  props: {
    content: { type: String, default: '' },
    editContent: { type: String, default: '' },
    language: { type: String, default: 'plaintext' },
    isEditMode: { type: Boolean, default: false },
  },
  computed: {
    highlightedCode() {
      return highlightCode(this.content, this.language)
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
.code-file-viewer {
  height: 100%;
  overflow: hidden;
}
.edit-textarea {
  width: 100%;
  height: 100%;
  margin: 0;
  padding: 16px;
  border: none;
  resize: none;
  outline: none;
  font-family: Consolas, Monaco, 'Courier New', monospace;
  font-size: 14px;
  line-height: 22px;
  color: #1a1a2e;
  background: #fff;
  box-sizing: border-box;
  tab-size: 2;
}
.code-view {
  height: 100%;
  overflow: auto;
  background: #fafafa;
}
.code-view pre {
  margin: 0;
  padding: 16px;
  font-family: Consolas, Monaco, 'Courier New', monospace;
  font-size: 14px;
  line-height: 22px;
  min-height: 100%;
  box-sizing: border-box;
}
</style>
