<template>
  <div class="thinking-tool-view" data-testid="thinking-tool-view">
    <topic-tool-pill
      tool-name="agent_think"
      :action="actionLabel"
      :remark="previewText"
      :loading="loading"
      :show-suffix="!!previewText"
      @click="expanded = !expanded"
      @suffix-click="expanded = !expanded"
    />
    <div v-if="expanded && previewText" class="thinking-detail">
      <pre class="thinking-text">{{ previewText }}</pre>
    </div>
  </div>
</template>

<script>
import TopicToolPill from '@/components/topic/message/tools/TopicToolPill'
import { buildToolData, isToolLoading } from '@/utils/topicToolMessage'

export default {
  name: 'ThinkingToolView',
  components: { TopicToolPill },
  props: {
    toolCall: { type: Object, default: null },
    toolResponse: { type: Object, default: null },
  },
  data() {
    return { expanded: false }
  },
  computed: {
    toolData() { return buildToolData(this.toolCall, this.toolResponse) },
    loading() { return isToolLoading(this.toolData) },
    actionLabel() {
      return this.loading ? '思考中…' : '已完成思考'
    },
    previewText() {
      const data = this.toolData.detail && this.toolData.detail.data
      if (data && data.content) return String(data.content)
      if (data && data.result) return String(data.result)
      return this.toolData.remark || ''
    },
  },
  watch: {
    loading(val) {
      if (val) this.expanded = true
    },
  },
}
</script>

<style scoped>
.thinking-tool-view { margin: 4px 0; max-width: 100%; }
.thinking-detail {
  margin-top: 6px;
  margin-left: 6px;
  margin-right: 6px;
  padding: 8px 10px;
  border-radius: 8px;
  background: #f5f6f7;
  border: 1px solid rgba(0, 0, 0, 0.06);
  max-height: 240px;
  overflow: auto;
}
.thinking-text {
  margin: 0;
  font-size: 12px;
  line-height: 1.6;
  color: #6b7280;
  white-space: pre-wrap;
  word-break: break-word;
}
</style>
