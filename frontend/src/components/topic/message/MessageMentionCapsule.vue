<template>
  <button
    type="button"
    class="mention-capsule"
    data-testid="message-mention-capsule"
    :title="name"
    @click="$emit('click', mention)"
  >
    <span v-if="iconChar" class="mention-icon" aria-hidden="true">{{ iconChar }}</span>
    <span class="mention-name">{{ name }}</span>
  </button>
</template>

<script>
import { getMentionDisplayName, getMentionType, MENTION_ITEM_TYPES } from '@/utils/userMessage'

export default {
  name: 'MessageMentionCapsule',
  props: {
    mention: { type: Object, required: true },
  },
  computed: {
    name() {
      return getMentionDisplayName(this.mention)
    },
    iconChar() {
      const type = getMentionType(this.mention)
      if (type === MENTION_ITEM_TYPES.PROJECT_FILE) return '📁'
      if (type === MENTION_ITEM_TYPES.UPLOAD_FILE) return '📎'
      // 技能/MCP 名称本身已带 @，不再重复图标
      if (type === 'skill' || type === 'mcp') return ''
      return '@'
    },
  },
}
</script>

<style scoped>
.mention-capsule {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  max-width: 100%;
  padding: 2px 8px;
  border: 1px solid #e5e7eb;
  border-radius: 999px;
  background: #f9fafb;
  color: #374151;
  font-size: 12px;
  line-height: 18px;
  cursor: pointer;
}
.mention-capsule:hover { background: #f3f4f6; }
.mention-icon { flex-shrink: 0; font-size: 12px; }
.mention-name {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
