<template>
  <section class="revoked-messages-section" data-testid="revoked-messages-section">
    <revoked-editable-user-message
      v-if="firstRevokedUserMessage"
      :message="firstRevokedUserMessage"
      :enable-reedit="enableReedit"
      @reedit="$emit('reedit', $event)"
      @mention-click="$emit('mention-click', $event)"
      @attachment-click="$emit('attachment-click', $event)"
    />

    <div
      v-if="maskedRevokedItems.length && !isPendingReedit"
      class="revoked-masked-block"
      :class="{ expanded: isExpanded }"
      data-testid="revoked-masked-block"
    >
      <div class="revoked-masked-inner">
        <template v-for="item in maskedRevokedItems">
          <topic-user-message-card
            v-if="isUserMessage(item.message)"
            :key="'user-' + messageKey(item.message, item.index)"
            :message="item.message"
            @mention-click="$emit('mention-click', $event)"
            @attachment-click="$emit('attachment-click', $event)"
          />
          <topic-assistant-message-card
            v-else-if="isAssistantMessage(item.message)"
            :key="'assistant-' + messageKey(item.message, item.index)"
            :message="item.message"
            :topic-id="topicId"
            :is-last-message="false"
            :follow-up-enabled="false"
          />
        </template>
      </div>
      <div class="revoked-masked-fade" :class="{ hidden: isExpanded }" />
    </div>

    <div class="revoked-action-bar" data-testid="revoked-action-bar">
      <svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
        <path d="M3 7v6h6" />
        <path d="M21 17a9 9 0 0 0-9-9 9 9 0 0 0-6 2.3L3 13" />
      </svg>
      <div class="revoked-action-content">
        <p class="revoked-tip">上述的内容已被撤销，发送新消息后将不再保留，您也可以选择取消本次撤销的操作。</p>
        <div class="revoked-buttons">
          <button
            v-if="maskedRevokedItems.length"
            type="button"
            class="revoked-btn"
            data-testid="revoked-expand-btn"
            @click="toggleExpanded"
          >
            {{ isExpanded ? '收起内容' : '展开内容' }}
          </button>
          <button
            type="button"
            class="revoked-btn"
            data-testid="revoked-restore-btn"
            :disabled="cancelLoading"
            @click="$emit('cancel-undo')"
          >
            <span v-if="cancelLoading" class="restore-spinner" aria-hidden="true" />
            恢复
          </button>
        </div>
      </div>
    </div>
  </section>
</template>

<script>
import TopicUserMessageCard from '@/components/topic/message/TopicUserMessageCard'
import TopicAssistantMessageCard from '@/components/topic/message/TopicAssistantMessageCard'
import RevokedEditableUserMessage from '@/components/topic/RevokedEditableUserMessage'
import { isUserMessage } from '@/utils/userMessage'
import { isAssistantMessage } from '@/utils/assistantMessage'
import { findFirstRevokedUserMessageIndex } from '@/utils/topicMessageRevoke'

export default {
  name: 'RevokedMessagesSection',
  components: {
    TopicUserMessageCard,
    TopicAssistantMessageCard,
    RevokedEditableUserMessage,
  },
  props: {
    revokedMessages: { type: Array, default: () => [] },
    topicId: { type: String, default: '' },
    enableReedit: { type: Boolean, default: true },
    cancelLoading: { type: Boolean, default: false },
    isPendingReedit: { type: Boolean, default: false },
  },
  data() {
    return {
      isExpanded: false,
    }
  },
  computed: {
    firstRevokedUserMessageIndex() {
      return findFirstRevokedUserMessageIndex(this.revokedMessages)
    },
    firstRevokedUserMessage() {
      if (this.firstRevokedUserMessageIndex < 0) return null
      return this.revokedMessages[this.firstRevokedUserMessageIndex]
    },
    maskedRevokedItems() {
      return this.revokedMessages
        .map((message, index) => ({ message, index }))
        .filter(({ index }) => index !== this.firstRevokedUserMessageIndex)
    },
  },
  methods: {
    isUserMessage,
    isAssistantMessage,
    messageKey(message, index) {
      return (message && (message.id || message.app_message_id || message.seq_id)) || `revoked-${index}`
    },
    toggleExpanded() {
      this.isExpanded = !this.isExpanded
    },
  },
}
</script>

<style scoped>
.revoked-messages-section {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-top: 8px;
}
.revoked-masked-block {
  position: relative;
  max-height: 600px;
  overflow: hidden;
}
.revoked-masked-block.expanded {
  max-height: none;
  overflow: visible;
}
.revoked-masked-inner {
  position: relative;
  padding: 16px;
  border-radius: 8px;
  overflow: hidden;
}
.revoked-masked-inner::after {
  content: '';
  position: absolute;
  inset: 0;
  pointer-events: none;
  background: rgba(255, 255, 255, 0.5);
}
.revoked-masked-block.expanded .revoked-masked-inner::after {
  display: none;
}
.revoked-masked-fade {
  pointer-events: none;
  position: absolute;
  inset: 0;
  background: linear-gradient(to bottom, transparent 0%, transparent 50%, #fafafa 100%);
}
.revoked-masked-fade.hidden {
  display: none;
}
.revoked-action-bar {
  display: flex;
  gap: 8px;
  align-items: flex-start;
  padding: 10px 0;
  background: #fafafa;
  border-radius: 8px;
}
.revoked-action-content {
  display: flex;
  flex-direction: column;
  gap: 10px;
  flex: 1;
}
.revoked-tip {
  margin: 0;
  font-size: 14px;
  line-height: 20px;
  color: #111827;
}
.revoked-buttons {
  display: flex;
  gap: 10px;
}
.revoked-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 24px;
  padding: 0 10px;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  background: #fff;
  font-size: 12px;
  color: #111827;
  cursor: pointer;
}
.revoked-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}
.restore-spinner {
  width: 12px;
  height: 12px;
  border: 2px solid #e5e7eb;
  border-top-color: #7c5cfc;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}
@keyframes spin { to { transform: rotate(360deg); } }
</style>
