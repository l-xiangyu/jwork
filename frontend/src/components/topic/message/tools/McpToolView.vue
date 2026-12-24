<template>
  <topic-tool-card
    :name="toolData.name"
    :action="toolData.action || 'MCP 工具'"
    :remark="toolData.remark"
    :status="toolData.status"
    :loading="loading"
    variant="mcp"
  />
</template>

<script>
import TopicToolCard from '@/components/topic/message/tools/TopicToolCard'
import { buildToolData, isToolLoading } from '@/utils/topicToolMessage'

export default {
  name: 'McpToolView',
  components: { TopicToolCard },
  props: {
    toolCall: { type: Object, default: null },
    toolResponse: { type: Object, default: null },
  },
  computed: {
    toolData() { return buildToolData(this.toolCall, this.toolResponse) },
    loading() { return isToolLoading(this.toolData) },
  },
}
</script>
