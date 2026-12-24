<template>
  <topic-tool-call-list
    :tool-calls="[toolCallItem]"
    :topic-id="topicId"
    :tool-responses="toolResponses"
  />
</template>

<script>
import TopicToolCallList from '@/components/topic/message/TopicToolCallList'
import { getToolRoleData, normalizeToolShape } from '@/utils/topicToolMessage'

export default {
  name: 'TopicToolMessageCard',
  components: { TopicToolCallList },
  props: {
    message: { type: Object, required: true },
    topicId: { type: String, default: '' },
    toolResponses: { type: Object, default: () => ({}) },
  },
  computed: {
    /** 归一化后的展示数据（含中文 action、detail.data） */
    toolData() {
      return getToolRoleData(this.message)
    },
    /**
     * 交给 TopicToolCallList 的 toolCall 形态。
     * tool 必须先 normalize，否则落库的 args/result 进不了 WriteFile 预览。
     */
    toolCallItem() {
      const normalized = normalizeToolShape(
        (this.message && this.message.tool) || {},
        this.message && this.message.status,
      ) || {}
      return {
        id: normalized.id || (this.message && this.message.app_message_id),
        function: {
          name: normalized.name || (this.toolData && this.toolData.name),
          arguments: (this.toolData && this.toolData.rawArguments) || '',
        },
        tool: normalized,
      }
    },
  },
}
</script>
