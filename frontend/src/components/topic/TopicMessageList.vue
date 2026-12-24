<template>
  <div class="topic-message-list" data-testid="topic-message-list">
    <!-- 无消息：直接显示问候空态（加载时仅示例卡片转圈，不挡整页） -->
    <message-list-fallback
      v-if="!messages.length"
      :greeting-text="fallbackGreetingText"
      :description-text="fallbackDescriptionText"
      :examples="examples"
      :examples-loading="examplesLoading || loading"
      @example-click="onExampleClick"
      @refresh-examples="onRefreshExamples"
    />

    <!-- 有消息时 -->
    <div v-else class="message-list-wrapper" data-testid="message-list-content">
      <div
        class="message-list-content"
        ref="scrollContainer"
        @scroll.passive="onScroll"
      >
      <div class="message-list-inner" ref="scrollContent">
        <div
          v-if="loadingMoreHistory"
          class="history-loading-indicator"
          data-testid="history-loading-indicator"
        >
          <span class="history-loading-spinner" />
        </div>
        <template v-for="group in messageTurnGroups">
          <section :key="group.key" class="message-turn-group">
            <template v-for="row in displayItemsForGroup(group)">
              <div
                :key="row.key"
                :class="row.kind === 'platform_refetch_group'
                  ? 'message-turn-row is-tool'
                  : resolveMessageTurnRowClass(row.node)"
              >
                <message-entry-wrapper
                  :message="row.node"
                  :animate="isNewlyInserted(row.node, row.index)"
                  :order="getEntryOrder(row.node, row.index)"
                >
                  <internal-refetch-tool-group
                    v-if="row.kind === 'platform_refetch_group'"
                    :tool-name="row.toolName"
                    :label="row.label"
                    :count="row.count"
                    :loading="row.loading"
                  />
                  <topic-user-message-card
                    v-else-if="isUserMessage(row.node)"
                    :message="row.node"
                    :show-undo="canShowUndo(row.node)"
                    :undo-loading="undoLoadingId === getMessageUndoId(row.node)"
                    :allow-user-message-copy="allowUserMessageCopy"
                    @mention-click="onMentionClick"
                    @attachment-click="onAttachmentClick"
                    @undo-click="onUndoClick(row.node)"
                    @copy-click="onCopyUserMessage(row.node)"
                  />
                  <topic-tool-message-card
                    v-else-if="isToolRoleMessage(row.node)"
                    :message="row.node"
                    :topic-id="topicId"
                    :tool-responses="toolResponses"
                  />
                  <topic-assistant-message-card
                    v-else-if="isAssistantMessage(row.node)"
                    :message="row.node"
                    :topic-id="topicId"
                    :tool-responses="toolResponses"
                    :previous-user-message="findPreviousUserMessage(activeMessages, row.index)"
                    :is-last-message="row.index === activeMessages.length - 1"
                    :copy-loading="copyLoadingMessageId === messageKey(row.node, row.index)"
                    :follow-up-enabled="followUpEnabled"
                    :allow-conversation-copy="allowConversationCopy"
                    @copy-topic="onCopyTopic(row.node)"
                    @branch-from="onBranchFrom(row.node)"
                    @suggest-click="onSuggestClick"
                    @citation-click="onCitationClick"
                    @answer-visible="onAssistantAnswerVisible"
                  />
                </message-entry-wrapper>
              </div>
            </template>
          </section>
        </template>

        <revoked-messages-section
          v-if="revokedMessages.length && !forceHideRevoked"
          :revoked-messages="revokedMessages"
          :topic-id="topicId"
          :enable-reedit="enableRevokedReedit"
          :cancel-loading="cancelUndoLoading"
          @cancel-undo="onCancelUndo"
          @reedit="onReeditRevoked"
          @mention-click="onMentionClick"
          @attachment-click="onAttachmentClick"
        />

        <topic-loading-message
          :visible="showStreamLoading"
          :start-time="loadingStartTime"
          :messages="activeMessages"
          @timeout-restart="$emit('timeout-restart')"
          @timeout-retry="$emit('timeout-retry')"
          @timeout-scroll="scrollToBottom('smooth')"
        />

        <topic-message-disclaimer :visible="showDisclaimer" />
      </div>
      </div>
      <back-to-latest-button
        :visible="showBackToLatest"
        @click="onBackToLatestClick"
      />
    </div>

    <undo-confirm-dialog
      :visible="undoConfirmVisible"
      @cancel="onUndoConfirmCancel"
      @confirm="onUndoConfirm"
    />
  </div>
</template>

<script>
import MessageListFallback from '@/components/topic/MessageListFallback'
import TopicUserMessageCard from '@/components/topic/message/TopicUserMessageCard'
import TopicAssistantMessageCard from '@/components/topic/message/TopicAssistantMessageCard'
import TopicToolMessageCard from '@/components/topic/message/TopicToolMessageCard'
import InternalRefetchToolGroup from '@/components/topic/message/InternalRefetchToolGroup'
import TopicLoadingMessage from '@/components/topic/TopicLoadingMessage'
import TopicMessageDisclaimer from '@/components/topic/TopicMessageDisclaimer'
import MessageEntryWrapper from '@/components/topic/MessageEntryWrapper'
import BackToLatestButton from '@/components/topic/BackToLatestButton'
import RevokedMessagesSection from '@/components/topic/RevokedMessagesSection'
import UndoConfirmDialog from '@/components/topic/UndoConfirmDialog'
import { copyUserMessage } from '@/services/chat/UserMessageCopyService'
import {
  requestCancelUndo,
  requestUndoMessage,
} from '@/services/chat/TopicMessageUndoService'
import { checkCanUndoMessage } from '@/api/topicMessageUndo'
import {
  canShowUserMessageUndo,
  getMessageUndoId,
  splitActiveAndRevokedMessages,
} from '@/utils/topicMessageRevoke'
import {
  buildTopicFallbackGreeting,
  TOPIC_FALLBACK_DESCRIPTION,
} from '@/utils/topicMessageFallback'
import {
  GUARD_DURATION_AUTO,
  GUARD_DURATION_SMOOTH,
  isNearBottom,
  scrollContainerToBottom,
  shouldShowBackToLatest,
} from '@/utils/topicMessageAutoScroll'
import { isUserMessage } from '@/utils/userMessage'
import { findPreviousUserMessage, isAssistantMessage } from '@/utils/assistantMessage'
import { isToolRoleMessage } from '@/utils/topicToolMessage'
import { topicStreamState } from '@/utils/topicStreamState'
import { buildEntryAnimationMeta } from '@/utils/topicMessageEntryAnimation'
import {
  buildMessageTurnGroups,
  collapsePlatformRefetchItems,
  filterToolPairedNarrations,
  resolveMessageTurnRowClass,
} from '@/utils/topicMessageTurnGroups'
import { shouldShowTopicStreamLoading } from '@/utils/topicStreamLoadingVisibility'

export default {
  name: 'TopicMessageList',
  components: {
    MessageListFallback,
    TopicUserMessageCard,
    TopicAssistantMessageCard,
    TopicToolMessageCard,
    InternalRefetchToolGroup,
    TopicLoadingMessage,
    TopicMessageDisclaimer,
    MessageEntryWrapper,
    BackToLatestButton,
    RevokedMessagesSection,
    UndoConfirmDialog,
  },
  props: {
    messages: { type: Array, default: () => [] },
    loading: { type: Boolean, default: false },
    topicMode: { type: String, default: '' },
    topicId: { type: String, default: '' },
    projectId: { type: String, default: '' },
    workspaceId: { type: String, default: '' },
    copyLoadingMessageId: { type: String, default: '' },
    followUpEnabled: { type: Boolean, default: true },
    showLoading: { type: Boolean, default: false },
    isStreaming: { type: Boolean, default: false },
    topicStatus: { type: String, default: 'waiting' },
    streamSnapshot: { type: Object, default: () => ({}) },
    hasMoreHistory: { type: Boolean, default: false },
    loadingMoreHistory: { type: Boolean, default: false },
    allowRevoke: { type: Boolean, default: true },
    allowUserMessageCopy: { type: Boolean, default: true },
    allowConversationCopy: { type: Boolean, default: true },
    sourceTopicName: { type: String, default: '' },
    workspaceKey: { type: String, default: 'default' },
    enableRevokedReedit: { type: Boolean, default: true },
  },
  data() {
    return {
      examples: [],
      examplesLoading: true,
      renderedMessageKeys: [],
      canAnimateNewMessages: false,
      showBackToLatest: false,
      autoFollow: true,
      scrollGuardTimer: null,
      resizeScrollTimer: null,
      isResizeScrolling: false,
      undoLoadingId: '',
      undoConfirmVisible: false,
      pendingUndoMessage: null,
      cancelUndoLoading: false,
      forceHideRevoked: false,
    }
  },
  computed: {
    messageKeysList() {
      return (this.activeMessages || []).map((msg, index) => this.messageKey(msg, index))
    },
    entryAnimationMeta() {
      const renderedSet = new Set(this.renderedMessageKeys)
      return buildEntryAnimationMeta(
        this.messageKeysList,
        renderedSet,
        this.canAnimateNewMessages,
      )
    },
    enrichedMessages() {
      return (this.messages || []).map((msg) => topicStreamState.enrichMessage(msg))
    },
    activeMessages() {
      return splitActiveAndRevokedMessages(this.enrichedMessages).active
    },
    messageTurnGroups() {
      return buildMessageTurnGroups(this.activeMessages).messageTurnGroups
    },
    revokedMessages() {
      return splitActiveAndRevokedMessages(this.enrichedMessages).revoked
    },
    toolResponses() {
      return (this.streamSnapshot && this.streamSnapshot.toolResponses) || {}
    },
    showStreamLoading() {
      return shouldShowTopicStreamLoading({
        messages: this.activeMessages,
        showLoading: this.showLoading,
        isStreaming: this.isStreaming,
      })
    },
    showDisclaimer() {
      if (!this.messages.length) return false
      if (this.showLoading || this.isStreaming) return false
      const status = this.topicStatus
      return status !== 'running' && status !== 'processing'
    },
    loadingStartTime() {
      const list = this.activeMessages
      for (let i = list.length - 1; i >= 0; i--) {
        const msg = list[i]
        if (msg && msg.send_time) return msg.send_time * 1000
      }
      return Date.now()
    },
    fallbackGreetingText() {
      return buildTopicFallbackGreeting()
    },
    fallbackDescriptionText() {
      return TOPIC_FALLBACK_DESCRIPTION
    },
  },
  watch: {
    topicId: {
      immediate: true,
      handler() {
        this.canAnimateNewMessages = false
        this.renderedMessageKeys = []
        this.resetScrollState()
        this.forceHideRevoked = false
        this.undoConfirmVisible = false
        this.pendingUndoMessage = null
        this.$nextTick(() => this.resetScrollPosition())
      },
    },
    loading(val, oldVal) {
      if (oldVal && !val) {
        this.renderedMessageKeys = this.messageKeysList.slice()
        this.$nextTick(() => {
          this.canAnimateNewMessages = true
          this.checkMessagesFillViewport()
        })
      }
    },
    messageKeysList: {
      handler(keys) {
        if (!this.canAnimateNewMessages) return
        this.$nextTick(() => {
          this.renderedMessageKeys = keys.slice()
        })
      },
    },
    topicMode: {
      immediate: true,
      handler(mode) {
        this.loadExamples(mode)
      },
    },
    enrichedMessages: {
      handler() {
        this.$nextTick(() => this.followBottomIfNeeded())
      },
      deep: true,
    },
    showLoading(val) {
      if (val) this.$nextTick(() => this.followBottomIfNeeded())
    },
    isStreaming() {
      this.$nextTick(() => this.followBottomIfNeeded())
    },
    messages: {
      handler(val, oldVal) {
        const hadMessages = (oldVal || []).length > 0
        const hasMessages = (val || []).length > 0
        if (!hadMessages && hasMessages) {
          this.canAnimateNewMessages = true
          this.renderedMessageKeys = this.messageKeysList.slice()
          this.$nextTick(() => {
            this.teardownAutoScroll()
            this.setupAutoScroll()
            this.resetScrollPosition()
          })
        }
      },
    },
  },
  mounted() {
    this.setupAutoScroll()
    this.$nextTick(() => this.resetScrollPosition())
  },
  beforeDestroy() {
    this.teardownAutoScroll()
  },
  methods: {
    loadExamples(mode) {
      this.examplesLoading = true
      setTimeout(() => {
        this.examples = getInitialTopicExamples(mode, 3)
        this.examplesLoading = false
      }, 200)
    },
    onRefreshExamples() {
      const currentIds = this.examples.map((e) => e.id)
      this.examples = pickRandomTopicExamples(this.topicMode, 3, currentIds)
    },
    onExampleClick(content) {
      this.$emit('example-click', content)
    },
    isUserMessage,
    isAssistantMessage,
    isToolRoleMessage,
    resolveMessageTurnRowClass,
    findPreviousUserMessage,
    displayItemsForGroup(group) {
      return collapsePlatformRefetchItems(
        filterToolPairedNarrations((group && group.items) || []),
      )
    },
    messageKey(msg, index) {
      return (msg && (msg.id || msg.app_message_id || msg.seq_id)) || `message-${index}`
    },
    isNewlyInserted(msg, index) {
      const key = this.messageKey(msg, index)
      const keys = this.entryAnimationMeta.insertedKeys || []
      return keys.indexOf(key) >= 0
    },
    getEntryOrder(msg, index) {
      const key = this.messageKey(msg, index)
      const order = this.entryAnimationMeta.insertedOrderMap.get(key)
      return order != null ? order : 0
    },
    onMentionClick(mention) {
      this.$emit('mention-click', mention)
    },
    onAttachmentClick(attachment) {
      this.$emit('attachment-click', attachment)
    },
    onCopyTopic(message) {
      this.$emit('copy-topic', message)
    },
    onBranchFrom(message) {
      this.$emit('branch-from', message)
    },
    onSuggestClick(text) {
      this.$emit('suggest-click', text)
    },
    onCitationClick(citation) {
      this.$emit('citation-click', citation)
    },
    async onCopyUserMessage(message) {
      try {
        await copyUserMessage(message, { sourceProjectId: this.projectId })
        this.showToast('复制成功', 'success')
      } catch (error) {
        this.showToast('复制失败', 'error')
      }
    },
    getMessageUndoId,
    canShowUndo(message) {
      return canShowUserMessageUndo(message, this.allowRevoke)
    },
    undoSessionId() {
      return this.projectId || this.topicId || ''
    },
    async onUndoClick(message) {
      if (!this.undoSessionId() || this.undoLoadingId) return
      const messageId = getMessageUndoId(message)
      if (!messageId) return

      this.undoLoadingId = messageId
      try {
        const res = await checkCanUndoMessage(this.undoSessionId(), messageId)
        if (!res || !res.can_rollback) {
          this.showToast('对话撤销仅支持最新 10 轮对话，更早的对话暂不支持此操作。', 'warning')
          return
        }
        this.pendingUndoMessage = message
        this.undoConfirmVisible = true
      } catch (error) {
        this.showToast('撤回检查失败，请稍后重试', 'error')
      } finally {
        this.undoLoadingId = ''
      }
    },
    onUndoConfirmCancel() {
      this.undoConfirmVisible = false
      this.pendingUndoMessage = null
    },
    async onUndoConfirm() {
      const message = this.pendingUndoMessage
      this.undoConfirmVisible = false
      this.pendingUndoMessage = null
      if (!message || !this.undoSessionId()) return

      const messageId = getMessageUndoId(message)
      this.undoLoadingId = messageId
      try {
        const updated = await requestUndoMessage({
          projectId: this.projectId,
          topicId: this.topicId,
          messageId,
          messages: this.messages,
          onInterrupt: () => this.$emit('interrupt-if-needed'),
        })
        this.$emit('messages-change', updated)
        this.showToast('撤销成功', 'success')
      } catch (error) {
        if (error && error.code === 'CANNOT_ROLLBACK') {
          this.showToast('对话撤销仅支持最新 10 轮对话，更早的对话暂不支持此操作。', 'warning')
        } else if (error && error.code === 'REVOKE_APPLY_FAILED') {
          this.showToast('撤回未生效，请刷新后重试', 'error')
        } else {
          this.showToast((error && error.message) || '撤回失败，请稍后重试', 'error')
        }
      } finally {
        this.undoLoadingId = ''
      }
    },
    async onCancelUndo() {
      if (!this.undoSessionId() || this.cancelUndoLoading) return
      this.cancelUndoLoading = true
      try {
        const restored = await requestCancelUndo({
          projectId: this.projectId,
          topicId: this.topicId,
        })
        if (restored) {
          this.$emit('messages-change', restored)
          this.showToast('撤销已取消', 'success')
        }
      } catch (error) {
        this.showToast('恢复失败，请稍后重试', 'error')
      } finally {
        this.cancelUndoLoading = false
      }
    },
    onReeditRevoked(payload) {
      this.$emit('reedit', payload)
    },
    showToast(message, type = 'info') {
      if (this.$message) {
        this.$message({ type, message })
        return
      }
      if (type === 'error') console.error(message)
      else console.log(message)
    },
    getScrollContainer() {
      return this.$refs.scrollContainer || null
    },
    getScrollContent() {
      return this.$refs.scrollContent || null
    },
    clearScrollGuard() {
      if (this.scrollGuardTimer != null) {
        window.clearTimeout(this.scrollGuardTimer)
        this.scrollGuardTimer = null
      }
    },
    startScrollGuard(duration) {
      this.clearScrollGuard()
      this.scrollGuardTimer = window.setTimeout(() => {
        this.scrollGuardTimer = null
      }, duration)
    },
    resetScrollState() {
      this.showBackToLatest = false
      this.autoFollow = true
      this.clearScrollGuard()
      if (this.resizeScrollTimer != null) {
        window.clearTimeout(this.resizeScrollTimer)
        this.resizeScrollTimer = null
      }
      this.isResizeScrolling = false
    },
    resetScrollPosition() {
      this.showBackToLatest = false
      scrollContainerToBottom(this.getScrollContainer(), 'auto')
    },
    updateBackToLatestVisibility() {
      this.showBackToLatest = shouldShowBackToLatest(this.getScrollContainer())
    },
    onScroll() {
      const el = this.getScrollContainer()
      if (!el) return

      this.updateBackToLatestVisibility()

      if (this.scrollGuardTimer == null && !this.isResizeScrolling) {
        this.autoFollow = isNearBottom(el)
      }

      if (
        el.scrollTop <= 50
        && this.hasMoreHistory
        && !this.loadingMoreHistory
        && !this.loading
      ) {
        this.$emit('load-more-history')
      }
    },
    checkMessagesFillViewport() {
      const el = this.getScrollContainer()
      if (!el || !this.hasMoreHistory || this.loadingMoreHistory || this.loading) return
      if (el.scrollHeight <= el.clientHeight) {
        this.$emit('load-more-history')
      }
    },
    onWheel(event) {
      if (!event || event.deltaY >= 0) return
      if (this.scrollGuardTimer != null || this.isResizeScrolling) {
        this.clearScrollGuard()
        if (this.resizeScrollTimer != null) {
          window.clearTimeout(this.resizeScrollTimer)
          this.resizeScrollTimer = null
        }
        this.isResizeScrolling = false
      }
      this.autoFollow = false
    },
    followBottomIfNeeded() {
      if (!this.autoFollow) return
      const el = this.getScrollContainer()
      if (!el) return
      this.isResizeScrolling = true
      if (this.resizeScrollTimer != null) {
        window.clearTimeout(this.resizeScrollTimer)
      }
      scrollContainerToBottom(el, 'auto')
      this.resizeScrollTimer = window.setTimeout(() => {
        this.isResizeScrolling = false
        this.resizeScrollTimer = null
        this.updateBackToLatestVisibility()
      }, 100)
    },
    /**
     * 助手正文出现时滚入视口，避免贴底时只看见工具行而漏掉回答。
     * 不强制关掉思考面板；短暂暂停贴底，避免马上又被拽走。
     * @param {HTMLElement} answerEl
     */
    onAssistantAnswerVisible(answerEl) {
      if (!answerEl || typeof answerEl.scrollIntoView !== 'function') return
      this.autoFollow = false
      const container = this.getScrollContainer()
      this.$nextTick(() => {
        try {
          answerEl.scrollIntoView({ behavior: 'smooth', block: 'nearest' })
        } catch (e) {
          if (container) {
            const top = answerEl.offsetTop - 80
            container.scrollTop = top > 0 ? top : 0
          }
        }
        this.updateBackToLatestVisibility()
        // 片刻后允许再次贴底（下一轮发送会 resetScrollState）
        window.setTimeout(() => {
          if (isNearBottom(this.getScrollContainer())) {
            this.autoFollow = true
          }
        }, 800)
      })
    },
    scrollToBottom(behavior = 'auto') {
      const el = this.getScrollContainer()
      if (!el) return
      this.autoFollow = true
      this.startScrollGuard(behavior === 'smooth' ? GUARD_DURATION_SMOOTH : GUARD_DURATION_AUTO)
      scrollContainerToBottom(el, behavior)
      this.$nextTick(() => {
        this.showBackToLatest = false
      })
    },
    onBackToLatestClick() {
      this.scrollToBottom('smooth')
    },
    setupAutoScroll() {
      const el = this.getScrollContainer()
      if (!el) return
      el.addEventListener('wheel', this.onWheel, { passive: true })

      const content = this.getScrollContent()
      if (content && typeof ResizeObserver !== 'undefined') {
        this.resizeObserver = new ResizeObserver(() => {
          this.followBottomIfNeeded()
        })
        this.resizeObserver.observe(content)
      }
    },
    teardownAutoScroll() {
      const el = this.getScrollContainer()
      if (el) {
        el.removeEventListener('wheel', this.onWheel)
      }
      if (this.resizeObserver) {
        this.resizeObserver.disconnect()
        this.resizeObserver = null
      }
      this.clearScrollGuard()
      if (this.resizeScrollTimer != null) {
        window.clearTimeout(this.resizeScrollTimer)
        this.resizeScrollTimer = null
      }
    },
  },
}
</script>

<style scoped>
.topic-message-list {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.message-list-loading {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
}
.loading-spinner {
  width: 16px;
  height: 16px;
  border: 2px solid #e5e7eb;
  border-top-color: #7c5cfc;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}
.message-list-wrapper {
  position: relative;
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.message-list-content {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 16px 0;
}
.message-list-inner {
  max-width: 48rem;
  margin: 0 auto;
  padding: 0 16px;
}
.message-turn-group {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-bottom: 8px;
}
.message-turn-row.is-user {
  display: flex;
  justify-content: flex-end;
}
.message-turn-row.is-assistant {
  position: relative;
  padding-bottom: 8px;
  padding-left: 24px;
}
.message-turn-row.is-assistant::before {
  content: '';
  position: absolute;
  left: 11px;
  top: 0;
  bottom: 0;
  border-left: 1px dashed #e5e7eb;
  z-index: 0;
}
.message-turn-row.is-tool {
  position: relative;
  max-width: 100%;
  /* 与思考 pill（is-assistant）左缘对齐，避免一左一右错位 */
  padding-left: 24px;
}
.history-loading-indicator {
  display: flex;
  justify-content: center;
  padding: 8px 0 12px;
}
.history-loading-spinner {
  width: 16px;
  height: 16px;
  border: 2px solid #e5e7eb;
  border-top-color: #7c5cfc;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}
@keyframes spin { to { transform: rotate(360deg); } }
</style>
