<template>
  <div class="collapsed-tool-status" data-testid="collapsed-tool-status">
    <topic-tool-pill
      :tool-name="toolName"
      :action="actionLabel"
      :loading="loading"
      :clickable="false"
      :show-suffix="false"
    />
  </div>
</template>

<script>
import TopicToolPill from '@/components/topic/message/tools/TopicToolPill'
import { resolveToolActionLabel } from '@/utils/topicToolIconConfig'

export default {
  name: 'InternalRefetchToolGroup',
  components: { TopicToolPill },
  props: {
    toolName: { type: String, default: 'http_request' },
    label: { type: String, default: '' },
    count: { type: Number, default: 1 },
    loading: { type: Boolean, default: false },
  },
  computed: {
    actionLabel() {
      const base = this.label || resolveToolActionLabel(this.toolName, '处理中')
      // 合并后不展示 ×N，避免「正在获取数据 ×9」吓人；一条即可
      return this.loading ? `${base}…` : base
    },
  },
}
</script>

<style scoped>
.collapsed-tool-status {
  margin: 4px 0;
  max-width: 100%;
}
</style>
