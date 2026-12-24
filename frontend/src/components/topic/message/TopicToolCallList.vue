<template>
  <div class="topic-tool-call-list" data-testid="topic-tool-call-list">
    <component
      v-for="toolCall in visibleToolCalls"
      :key="toolCall.id || (toolCall.function && toolCall.function.name)"
      :is="resolveComponent(toolCall)"
      :tool-call="toolCall"
      :tool-response="getResponse(toolCall)"
    />
  </div>
</template>

<script>
import WriteFileToolView from '@/components/topic/message/tools/WriteFileToolView'
import WebSearchToolView from '@/components/topic/message/tools/WebSearchToolView'
import TerminalToolView from '@/components/topic/message/tools/TerminalToolView'
import ThinkingToolView from '@/components/topic/message/tools/ThinkingToolView'
import McpToolView from '@/components/topic/message/tools/McpToolView'
import DefaultToolView from '@/components/topic/message/tools/DefaultToolView'
import { buildToolData, resolveToolDisplayType } from '@/utils/topicToolMessage'
// 方案 2（当前）：组件选用查 registry；注释 write 注册即退回方案 1
import { resolveToolViewComponent } from '@/utils/topicToolStreamRegistry'

export default {
  name: 'TopicToolCallList',
  components: {
    // 本地注册全部候选组件，供 :is 动态挂载（含方案 1/2 切换）
    WriteFileToolView,
    WebSearchToolView,
    TerminalToolView,
    ThinkingToolView,
    McpToolView,
    DefaultToolView,
  },
  props: {
    toolCalls: { type: Array, default: () => [] },
    topicId: { type: String, default: '' },
    toolResponses: { type: Object, default: () => ({}) },
  },
  computed: {
    /** 过滤内部工具，不在时间线展示 */
    visibleToolCalls() {
      return (this.toolCalls || []).filter((toolCall) => {
        const name = toolCall && toolCall.function && toolCall.function.name
        return name !== 'run_sdk_snippet'
      })
    },
  },
  methods: {
    /**
     * 按 toolCall.id 取对应 tool_result 侧数据。
     * @param {Object} toolCall
     * @returns {Object|null}
     */
    getResponse(toolCall) {
      const id = toolCall && toolCall.id
      if (!id || !this.toolResponses) return null
      const topicMap = this.toolResponses[this.topicId]
      return (topicMap && topicMap[id]) || null
    },
    /**
     * 解析应渲染的工具卡片组件名（查方案 2 注册表）。
     * @param {Object} toolCall
     * @returns {string|null} Vue 组件名；内部工具返回 null
     */
    resolveComponent(toolCall) {
      const fn = (toolCall && toolCall.function) || {}
      if (fn.name === 'run_sdk_snippet') return null
      const response = this.getResponse(toolCall)
      const toolData = buildToolData(toolCall, response)
      const displayType = resolveToolDisplayType(toolData.name, toolData.detail)
      // 方案 2：write_file → WriteFileToolView；未注册 → DefaultToolView
      return resolveToolViewComponent(displayType)
    },
  },
}
</script>
