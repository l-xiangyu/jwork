<template>
  <div v-if="attachments.length" class="message-attachment-list" data-testid="message-attachment-list">
    <message-attachment-card
      v-for="(item, index) in attachments"
      :key="item.file_id || item.file_name || index"
      :attachment="item"
    />
  </div>
</template>

<script>
import MessageAttachmentCard from '@/components/topic/message/MessageAttachmentCard'

export default {
  name: 'MessageAttachmentList',
  components: { MessageAttachmentCard },
  props: {
    attachments: { type: Array, default: () => [] },
  },
}
</script>

<style scoped>
.message-attachment-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-bottom: 6px;
}
</style>
