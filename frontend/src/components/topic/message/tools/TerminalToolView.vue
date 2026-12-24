<template>
  <topic-tool-card
    :name="toolData.name"
    :action="terminal.command || toolData.action || '终端'"
    :status="toolData.status"
    :loading="loading"
    variant="terminal"
    :default-expanded="true"
  >
    <template #detail>
      <div class="terminal-detail">
        <div class="terminal-command">$ {{ terminal.command }}</div>
        <pre class="terminal-output">{{ terminal.output }}</pre>
      </div>
    </template>
  </topic-tool-card>
</template>

<script>
import TopicToolCard from '@/components/topic/message/tools/TopicToolCard'
import { buildToolData, isToolLoading, parseTerminalData } from '@/utils/topicToolMessage'

export default {
  name: 'TerminalToolView',
  components: { TopicToolCard },
  props: {
    toolCall: { type: Object, default: null },
    toolResponse: { type: Object, default: null },
  },
  computed: {
    toolData() { return buildToolData(this.toolCall, this.toolResponse) },
    loading() { return isToolLoading(this.toolData) },
    terminal() { return parseTerminalData(this.toolData) },
  },
}
</script>

<style scoped>
.terminal-command {
  font-family: 'SF Mono', Menlo, monospace; font-size: 11px; color: #374151; margin-bottom: 6px;
}
.terminal-output {
  margin: 0; font-size: 11px; line-height: 1.5; white-space: pre-wrap;
  font-family: 'SF Mono', Menlo, monospace; background: #1e1e1e; color: #d4d4d4; padding: 8px; border-radius: 4px;
}
</style>
