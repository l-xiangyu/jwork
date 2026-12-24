<template>
  <div
    class="attachment-card"
    data-testid="message-attachment-card"
    :title="name"
  >
    <span class="attachment-icon" aria-hidden="true">{{ iconChar }}</span>
    <span class="attachment-meta">
      <span class="attachment-name">{{ name }}</span>
      <span v-if="sizeLabel" class="attachment-size">{{ sizeLabel }}</span>
    </span>
  </div>
</template>

<script>
import {
  formatAttachmentSize,
  getAttachmentDisplayName,
  getAttachmentExtension,
} from '@/utils/userMessage'
import { resolveFileTreeIconType } from '@/utils/fileTreeIcons'

const ICON_CHARS = {
  folder: '📁', code: '💻', image: '🖼', video: '🎬', audio: '🎵',
  pdf: '📕', ppt: '📊', excel: '📗', markdown: '📝', text: '📄',
  html: '🌐', file: '📄',
}

export default {
  name: 'MessageAttachmentCard',
  props: {
    attachment: { type: Object, required: true },
  },
  computed: {
    name() {
      return getAttachmentDisplayName(this.attachment)
    },
    sizeLabel() {
      const bytes = this.attachment.contentLength || this.attachment.size || this.attachment.file_size
      return formatAttachmentSize(bytes)
    },
    iconChar() {
      const ext = getAttachmentExtension(this.attachment)
      const type = resolveFileTreeIconType({ name: `file.${ext}` })
      return ICON_CHARS[type] || ICON_CHARS.file
    },
  },
}
</script>

<style scoped>
.attachment-card {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  padding: 10px;
  border: none;
  border-radius: 12px;
  background: #f3f4f6;
  text-align: left;
  cursor: default;
  user-select: none;
}
.attachment-icon { flex-shrink: 0; font-size: 18px; }
.attachment-meta {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.attachment-name {
  font-size: 13px;
  color: #111827;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.attachment-size {
  font-size: 12px;
  color: #6b7280;
}
</style>
