<template>
  <div class="text-file-viewer" data-testid="text-file-viewer">
    <textarea
      v-if="isEditMode"
      ref="editTextarea"
      class="edit-textarea"
      :value="editContent"
      data-testid="text-edit-textarea"
      @input="onEditInput"
    />
    <div
      v-else
      class="text-view"
      data-testid="text-plain-view"
    >{{ content }}</div>
  </div>
</template>

<script>
export default {
  name: 'TextFileViewer',
  props: {
    content: { type: String, default: '' },
    editContent: { type: String, default: '' },
    isEditMode: { type: Boolean, default: false },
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
.text-file-viewer {
  height: 100%;
  overflow: hidden;
}
.edit-textarea {
  width: 100%;
  height: 100%;
  margin: 0;
  padding: 12px;
  border: none;
  resize: none;
  outline: none;
  font-size: 14px;
  line-height: 20px;
  color: #1a1a2e;
  background: #fff;
  box-sizing: border-box;
}
.text-view {
  height: 100%;
  padding: 12px;
  overflow: auto;
  white-space: pre-wrap;
  word-break: break-word;
  font-size: 14px;
  line-height: 20px;
  color: #1a1a2e;
  background: #fff;
}
</style>
