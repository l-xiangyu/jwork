<template>
  <div v-if="files && files.length" class="input-files" :class="className">
    <div
      v-for="file in files"
      :key="file.id"
      class="file-item"
      :class="`file-status--${file.status}`"
      :style="{ background: fileBgMap[file.status] || '#f5f5f5' }"
    >
      <span class="file-ext">{{ file.name.split('.').pop() || 'file' }}</span>
      <span class="file-name" :title="file.name">{{ file.name }}</span>
      <span class="file-meta">{{ statusLabel(file) }}</span>
      <span
        v-if="file.status === 'uploading' || file.status === 'init'"
        class="file-progress"
        :style="{ width: Math.max(file.progress || 0, file.status === 'init' ? 4 : 0) + '%' }"
      ></span>
      <button class="file-remove" :title="'移除'" @click.stop="handleRemove(file)">
        <svg viewBox="0 0 12 12" width="10" height="10" fill="none" stroke="currentColor" stroke-width="2.5">
          <path d="M1 1l10 10M11 1L1 11"/>
        </svg>
      </button>
    </div>
  </div>
</template>

<script>
export default {
  name: 'InputFiles',
  props: {
    files: { type: Array, default: () => [] },
    className: { type: String, default: '' },
  },
  data() {
    return {
      fileBgMap: {
        init: '#f5f5f5',
        uploading: '#e8f4fd',
        done: '#e8f5e9',
        error: '#fde8e8',
      },
    }
  },
  methods: {
    handleRemove(file) {
      if (file.cancel) file.cancel()
      this.$emit('update:files', this.files.filter((f) => f.id !== file.id))
    },
    formatSize(bytes) {
      if (!bytes) return '0 B'
      const units = ['B', 'KB', 'MB', 'GB']
      let i = 0
      let size = bytes
      while (size >= 1024 && i < units.length - 1) {
        size /= 1024
        i++
      }
      return size.toFixed(i === 0 ? 0 : 1) + ' ' + units[i]
    },
    statusLabel(file) {
      if (!file) return ''
      if (file.status === 'uploading') {
        const p = Math.round(file.progress || 0)
        return p > 0 ? ('上传中 ' + p + '%') : '上传中…'
      }
      if (file.status === 'init') return '准备上传…'
      if (file.status === 'error') return '失败'
      if (file.status === 'done') return this.formatSize(file.size)
      return this.formatSize(file.size)
    },
  },
}
</script>

<style scoped>
.input-files {
  max-height: 82px;
  overflow-y: auto;
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
  margin-right: -15px;
}

.file-item {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 6px 8px;
  border-radius: 4px;
  border: 1px solid #e0e0e0;
  font-size: 12px;
  line-height: 1.4;
  height: 32px;
  position: relative;
  overflow: hidden;
  max-width: 240px;
}

.file-ext {
  font-weight: 600;
  text-transform: uppercase;
  font-size: 10px;
  color: #666;
  padding: 1px 4px;
  background: rgba(0,0,0,0.06);
  border-radius: 2px;
  flex-shrink: 0;
}

.file-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  max-width: 90px;
  color: #333;
}

.file-meta {
  color: #666;
  font-size: 11px;
  flex-shrink: 0;
  white-space: nowrap;
}

.file-status--uploading .file-meta,
.file-status--init .file-meta {
  color: #3b82f6;
}

.file-status--error .file-meta {
  color: #e74c3c;
}

.file-progress {
  position: absolute;
  bottom: 0;
  left: 0;
  height: 3px;
  background: #7c5cfc;
  transition: width 0.2s;
}

.file-remove {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 18px;
  height: 18px;
  border: none;
  border-radius: 50%;
  background: #e74c3c;
  color: #fff;
  cursor: pointer;
  padding: 0;
  flex-shrink: 0;
  transition: background 0.15s;
}
.file-remove:hover { background: #c0392b; }

.file-status--error {
  border-color: #e74c3c;
  background: #fde8e8 !important;
}

.file-status--done {
  border-color: #a5d6a7;
}
</style>
