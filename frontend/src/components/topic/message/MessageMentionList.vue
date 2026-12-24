<template>
  <div v-if="mentions.length" class="message-mention-list" data-testid="message-mention-list">
    <message-mention-capsule
      v-for="(mention, index) in mentions"
      :key="mentionKey(mention, index)"
      :mention="mention"
      @click="$emit('mention-click', $event)"
    />
  </div>
</template>

<script>
import MessageMentionCapsule from '@/components/topic/message/MessageMentionCapsule'

export default {
  name: 'MessageMentionList',
  components: { MessageMentionCapsule },
  props: {
    mentions: { type: Array, default: () => [] },
  },
  methods: {
    mentionKey(mention, index) {
      const attrs = mention && mention.attrs
      const data = (attrs && attrs.data) || mention.data || {}
      return data.file_id || data.path || data.name || `mention-${index}`
    },
  },
}
</script>

<style scoped>
.message-mention-list {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
  margin-bottom: 6px;
}
</style>
