<template>
  <button
    type="button"
    class="upload-btn"
    :class="className"
    :title="'上传文件'"
    @click="triggerUpload"
  >
    <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2">
      <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/>
      <polyline points="17 8 12 3 7 8"/>
      <line x1="12" y1="3" x2="12" y2="15"/>
    </svg>
    <span v-if="showLabel" class="btn-label">文件</span>
    <input
      ref="fileInput"
      type="file"
      :multiple="multiple"
      :accept="accept"
      class="file-input-hidden"
      @change="handleChange"
    />
  </button>
</template>

<script>
export default {
  name: 'UploadButton',
  props: {
    className: { type: String, default: '' },
    showLabel: { type: Boolean, default: true },
    multiple: { type: Boolean, default: true },
    accept: { type: String, default: '' },
  },
  emits: ['file-change'],
  methods: {
    triggerUpload: function () {
      var input = this.$refs.fileInput
      if (input) input.click()
    },
    handleChange(e) {
      const files = e.target.files
      if (files && files.length > 0) {
        this.$emit('file-change', files)
      }
      // Reset input so same file can be re-selected
      e.target.value = ''
    },
  },
}
</script>

<style scoped>
.upload-btn {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  border: none;
  background: transparent;
  color: #888;
  cursor: pointer;
  padding: 6px 8px;
  border-radius: 6px;
  transition: all 0.15s;
  font-size: 13px;
  position: relative;
}
.upload-btn:hover { background: #f5f5f5; color: #555; }
.btn-label { font-size: 12px; }
.file-input-hidden {
  position: absolute;
  opacity: 0;
  width: 0;
  height: 0;
  pointer-events: none;
}
</style>
