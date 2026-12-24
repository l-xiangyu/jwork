<template>
  <div
    class="topic-user-message"
    data-testid="topic-user-message-card"
  >
    <div class="message-header">
      <message-source-tag :message="message" />
      <span class="message-timestamp" data-testid="user-message-timestamp">{{ timestamp }}</span>
    </div>

    <div class="message-card">
      <message-mention-list
        v-if="mentions.length"
        :mentions="mentions"
        @mention-click="$emit('mention-click', $event)"
      />
      <message-attachment-list
        v-if="attachments.length"
        :attachments="attachments"
      />
      <user-message-collapsible-text
        v-if="bodyContent"
        :content="bodyContent"
      />
    </div>

    <div
      v-if="showActionRow"
      class="message-actions-row"
    >
      <div class="message-actions-right">
        <user-message-undo-button
          v-if="showUndo"
          :loading="undoLoading"
          @click="$emit('undo-click')"
        />
        <button
          v-if="allowUserMessageCopy"
          type="button"
          class="user-message-copy-btn"
          data-testid="user-message-copy-btn"
          @click="$emit('copy-click')"
        >
          <svg
            class="copy-icon"
            viewBox="0 0 24 24"
            width="14"
            height="14"
            fill="none"
            stroke="currentColor"
            stroke-width="2"
            stroke-linecap="round"
            stroke-linejoin="round"
            aria-hidden="true"
          >
            <rect x="9" y="9" width="13" height="13" rx="2" />
            <path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1" />
          </svg>
          <span>复制</span>
        </button>
      </div>
    </div>
  </div>
</template>

<script>
import MessageSourceTag from '@/components/topic/message/MessageSourceTag'
import MessageMentionList from '@/components/topic/message/MessageMentionList'
import MessageAttachmentList from '@/components/topic/message/MessageAttachmentList'
import UserMessageCollapsibleText from '@/components/topic/message/UserMessageCollapsibleText'
import UserMessageUndoButton from '@/components/topic/message/UserMessageUndoButton'
import {
  getMessageAttachments,
  getMessageMentions,
  getMessageTimestampLabel,
  getUserMessageBodyContent,
} from '@/utils/userMessage'

export default {
  name: 'TopicUserMessageCard',
  components: {
    MessageSourceTag,
    MessageMentionList,
    MessageAttachmentList,
    UserMessageCollapsibleText,
    UserMessageUndoButton,
  },
  props: {
    message: { type: Object, required: true },
    showUndo: { type: Boolean, default: false },
    undoLoading: { type: Boolean, default: false },
    allowUserMessageCopy: { type: Boolean, default: true },
  },
  computed: {
    timestamp() {
      return getMessageTimestampLabel(this.message)
    },
    mentions() {
      return getMessageMentions(this.message)
    },
    attachments() {
      return getMessageAttachments(this.message)
    },
    bodyContent() {
      return getUserMessageBodyContent(this.message)
    },
    showActionRow() {
      return this.showUndo || this.allowUserMessageCopy
    },
  },
}
</script>

<style scoped>
.topic-user-message {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 6px;
  width: 100%;
  margin-bottom: 12px;
}
.message-header {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 10px;
  width: 100%;
  min-height: 20px;
}
.message-timestamp {
  font-size: 12px;
  line-height: 16px;
  color: #9ca3af;
}
.message-card {
  width: 100%;
  margin-left: auto;
  padding: 10px;
  border: 1px solid #e5e7eb;
  border-radius: 12px;
  background: #fff;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.05);
  color: #111827;
  text-align: left;
}
.message-actions-row {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 4px;
  width: 100%;
  margin-top: 4px;
}
.message-actions-right {
  display: flex;
  align-items: center;
  gap: 4px;
  margin-left: auto;
}
.user-message-copy-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 24px;
  padding: 0 8px;
  border: 1px solid #e5e7eb;
  border-radius: 6px;
  background: #fff;
  color: #111827;
  font-size: 12px;
  line-height: 16px;
  cursor: pointer;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.05);
}
.copy-icon {
  flex-shrink: 0;
}
</style>
