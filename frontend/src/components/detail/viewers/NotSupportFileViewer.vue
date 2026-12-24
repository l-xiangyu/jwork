<template>
  <div class="not-support-file-viewer" data-testid="not-support-file-viewer">
    <div class="unsupported-body">
      <div class="file-card">
        <div class="file-icon-lg">{{ fileIcon }}</div>
        <div class="file-name">{{ fileName }}</div>
        <div v-if="fileSizeText" class="file-size">{{ fileSizeText }}</div>
      </div>
      <p class="tip-text">
        此文件格式暂不支持内嵌预览<br>
        请下载后使用本地应用查看
      </p>
      <a
        v-if="downloadUrl"
        :href="downloadUrl"
        download
        class="download-btn"
        data-testid="not-support-download"
      >
        下载文件
      </a>
    </div>
  </div>
</template>

<script>
import { formatFileSize } from '@/utils/specialFilePreview'

export default {
  name: 'NotSupportFileViewer',
  props: {
    fileName: { type: String, default: '未知文件' },
    fileExtension: { type: String, default: '' },
    fileSize: { type: [Number, String], default: null },
    downloadUrl: { type: String, default: '' },
  },
  computed: {
    fileSizeText() {
      if (this.fileSize == null) return ''
      return formatFileSize(this.fileSize)
    },
    fileIcon() {
      const ext = (this.fileExtension || '').toLowerCase()
      if (['zip', 'rar', '7z', 'tar', 'gz'].includes(ext)) return '📦'
      if (['exe', 'dmg', 'app'].includes(ext)) return '⚙️'
      return '📄'
    },
  },
}
</script>

<style scoped>
.not-support-file-viewer {
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #fff;
  padding: 24px;
}
.unsupported-body {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 16px;
  max-width: 280px;
  text-align: center;
}
.file-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 24px 40px;
  border-radius: 12px;
  background: #f9fafb;
}
.file-icon-lg { font-size: 48px; }
.file-name {
  font-size: 15px;
  font-weight: 600;
  color: #374151;
  word-break: break-all;
}
.file-size {
  font-size: 12px;
  color: #9ca3af;
}
.tip-text {
  margin: 0;
  font-size: 12px;
  line-height: 1.6;
  color: #9ca3af;
}
.download-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 8px 20px;
  border-radius: 8px;
  background: #7c5cfc;
  color: #fff;
  font-size: 13px;
  text-decoration: none;
}
.download-btn:hover {
  background: #6d4ce0;
}
</style>
