<template>
  <div class="revoked-editable-user-message" data-testid="revoked-editable-user-message">
    <topic-user-message-card
      :message="message"
      @mention-click="$emit('mention-click', $event)"
      @attachment-click="$emit('attachment-click', $event)"
    />
    <div v-if="enableReedit" class="reedit-row">
      <button type="button" class="reedit-btn" data-testid="revoked-reedit-btn" @click="onReedit">
        重新编辑
      </button>
    </div>
  </div>
</template>

<script>
import TopicUserMessageCard from '@/components/topic/message/TopicUserMessageCard'
import { getUserMessageBodyContent } from '@/utils/userMessage'

export default {
  name: 'RevokedEditableUserMessage',
  components: { TopicUserMessageCard },
  props: {
    message: { type: Object, required: true },
    enableReedit: { type: Boolean, default: true },
  },
  methods: {
    onReedit() {
      const content = getUserMessageBodyContent(this.message)
      this.$emit('reedit', { message: this.message, content })
    },
  },
}
</script>

<style scoped>
.revoked-editable-user-message {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.reedit-row {
  display: flex;
  justify-content: flex-end;
}
.reedit-btn {
  height: 24px;
  padding: 0 10px;
  border: 1px solid #e5e7eb;
  border-radius: 6px;
  background: #fff;
  font-size: 12px;
  color: #374151;
  cursor: pointer;
}
</style>
