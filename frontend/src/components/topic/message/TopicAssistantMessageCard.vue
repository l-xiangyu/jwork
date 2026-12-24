<template>
  <div class="topic-assistant-message" data-testid="topic-assistant-message-card">
    <!-- 思考段：小 pill，默认收起，点开看全文 -->
    <div v-if="isReasoningOnly" class="reasoning-pill-block">
      <topic-tool-pill
        tool-name="thinking"
        :action="reasoningPillLabel"
        :remark="''"
        :loading="isReasoningStreaming"
        :clickable="!!reasoningContent"
        :show-suffix="!!reasoningContent && !isReasoningStreaming"
        @click="reasoningOpen = !reasoningOpen"
        @suffix-click="reasoningOpen = !reasoningOpen"
      />
      <div
        v-if="reasoningOpen && reasoningContent"
        ref="reasoningDetail"
        class="reasoning-pill-detail"
      >
        <!-- 思考详情区：max-height + overflow，内容增长时 JS 跟滚 -->
        <pre class="reasoning-pill-text">{{ reasoningContent }}</pre>
      </div>
    </div>

    <!-- 人话进度 / 最终答复正文 -->
    <assistant-markdown-body
      v-if="hasContent"
      ref="answerBody"
      data-answer-body="1"
      :content="displayContent"
      :is-streaming="streaming"
    />

    <topic-tool-call-list
      v-if="toolCalls.length"
      :tool-calls="toolCalls"
      :topic-id="topicId"
      :tool-responses="toolResponses"
    />

    <message-citation-card
      v-if="citations.length"
      :citations="citations"
      :highlighted-index="highlightedCitation"
      @highlight="highlightedCitation = $event"
      @citation-click="$emit('citation-click', $event)"
    />
    <assistant-message-actions
      :show-actions="showFinishedActions"
      :copy-loading="copyLoading"
      :consumption-points="consumptionPoints"
      :models="roundModels"
      :model-label="modelLabel"
      :allow-conversation-copy="allowConversationCopy"
      @copy-topic="$emit('copy-topic', message)"
      @branch-from="$emit('branch-from', message)"
    />
    <assistant-suggest-list
      v-if="showSuggestions"
      :suggestions="suggestions"
      @suggest-click="$emit('suggest-click', $event)"
    />
    <topic-suspended-badge v-if="showSuspendedNotice" />
  </div>
</template>

<script>
import AssistantMarkdownBody from '@/components/topic/message/AssistantMarkdownBody'
import MessageCitationCard from '@/components/topic/message/MessageCitationCard'
import AssistantMessageActions from '@/components/topic/message/AssistantMessageActions'
import AssistantSuggestList from '@/components/topic/message/AssistantSuggestList'
import TopicToolCallList from '@/components/topic/message/TopicToolCallList'
import TopicSuspendedBadge from '@/components/topic/message/TopicSuspendedBadge'
import TopicToolPill from '@/components/topic/message/tools/TopicToolPill'
import {
  getAssistantCitations,
  getAssistantRenderableContent,
  getFollowUpSuggestions,
  getRoundConsumptionPoints,
  getRoundModels,
  getAssistantModelLabel,
  isAssistantFinished,
  isAssistantSuspended,
  isAssistantStreaming,
  getAssistantReasoningContent,
  isReasoningStreaming,
  isReasoningSegmentMessage,
  isNarrationMessage,
  getAssistantToolCalls,
} from '@/utils/assistantMessage'

export default {
  name: 'TopicAssistantMessageCard',
  components: {
    AssistantMarkdownBody,
    MessageCitationCard,
    AssistantMessageActions,
    AssistantSuggestList,
    TopicToolCallList,
    TopicSuspendedBadge,
    TopicToolPill,
  },
  props: {
    message: { type: Object, required: true },
    previousUserMessage: { type: Object, default: null },
    isLastMessage: { type: Boolean, default: false },
    copyLoading: { type: Boolean, default: false },
    followUpEnabled: { type: Boolean, default: true },
    allowConversationCopy: { type: Boolean, default: true },
    topicId: { type: String, default: '' },
    toolResponses: { type: Object, default: () => ({}) },
  },
  data() {
    return {
      highlightedCitation: null,
      reasoningOpen: false,
    }
  },
  computed: {
    streaming() {
      return isAssistantStreaming(this.message)
    },
    isReasoningStreaming() {
      return isReasoningStreaming(this.message)
    },
    reasoningContent() {
      return getAssistantReasoningContent(this.message)
    },
    reasoningPillLabel() {
      // 收起态只显示状态词；全文仅在展开后的 detail 里看，避免把思考摘抄挂在 pill 上
      return this.isReasoningStreaming ? '思考中…' : '已完成思考'
    },
    isReasoningOnly() {
      return isReasoningSegmentMessage(this.message)
    },
    isNarration() {
      return isNarrationMessage(this.message)
    },
    hasContent() {
      if (this.isReasoningOnly) return false
      return !!(this.displayContent && this.displayContent.trim())
    },
    displayContent() {
      return getAssistantRenderableContent(this.message)
    },
    toolCalls() {
      return getAssistantToolCalls(this.message)
    },
    citations() {
      return getAssistantCitations(this.message)
    },
    showFinishedActions() {
      if (this.isReasoningOnly || this.isNarration) return false
      return isAssistantFinished(this.message)
    },
    consumptionPoints() {
      return getRoundConsumptionPoints(this.message)
    },
    roundModels() {
      return getRoundModels(this.previousUserMessage)
    },
    modelLabel() {
      return getAssistantModelLabel(this.message, this.previousUserMessage)
    },
    suggestions() {
      return getFollowUpSuggestions(this.message)
    },
    showSuggestions() {
      return this.showFinishedActions
        && this.followUpEnabled
        && this.suggestions.length > 0
        && this.isLastMessage
    },
    showSuspendedNotice() {
      return isAssistantSuspended(this.message)
    },
  },
  watch: {
    isReasoningStreaming: {
      immediate: true,
      handler(val) {
        // 思考中展开；结束自动收起
        this.reasoningOpen = !!val
      },
    },
    // 思考正文增长 → 详情区自动滚到底（用户不用手动拖）
    reasoningContent() {
      if (!this.isReasoningStreaming) return
      this.$nextTick(() => this.scrollReasoningToBottom())
    },
    reasoningOpen(val) {
      if (val && this.isReasoningStreaming) {
        this.$nextTick(() => this.scrollReasoningToBottom())
      }
    },
    hasContent(val, oldVal) {
      if (val && !oldVal) {
        this.$nextTick(() => this.emitAnswerVisible())
      }
    },
    showFinishedActions(val) {
      if (val && this.hasContent) {
        this.$nextTick(() => this.emitAnswerVisible())
      }
    },
  },
  methods: {
    /**
     * 思考详情 max-height 区域内跟滚到底。
     * 解决「思考在更新但滚动条停在顶部、要手动拖」的问题。
     */
    scrollReasoningToBottom() {
      const el = this.$refs.reasoningDetail
      if (!el) return
      el.scrollTop = el.scrollHeight // 贴底
    },
    emitAnswerVisible() {
      const comp = this.$refs.answerBody
      const el = (comp && comp.$el) || (this.$el && this.$el.querySelector('[data-answer-body="1"]'))
      if (el) {
        this.$emit('answer-visible', el)
      }
    },
  },
}
</script>

<style scoped>
.topic-assistant-message {
  width: 100%;
  margin-bottom: 12px;
  /* 左缩进交给 .message-turn-row，避免与工具 pill 再叠一层 padding */
  padding-left: 0;
  padding-right: 24px;
  text-align: left;
}
.reasoning-pill-block {
  margin: 4px 0 8px;
}
.reasoning-pill-detail {
  margin-top: 6px;
  padding: 8px 10px;
  border-radius: 8px;
  background: #f5f6f7;
  border: 1px solid rgba(0, 0, 0, 0.06);
  max-height: 240px;
  overflow: auto;
}
.reasoning-pill-text {
  margin: 0;
  font-size: 12px;
  line-height: 1.6;
  color: #6b7280;
  white-space: pre-wrap;
  word-break: break-word;
}
</style>
