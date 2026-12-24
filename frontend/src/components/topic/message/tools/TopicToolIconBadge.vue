<template>
  <span
    class="topic-tool-icon-badge"
    :style="{ backgroundColor: config.bg }"
    data-testid="topic-tool-icon-badge"
  >
    <span class="glyph" aria-hidden="true">{{ config.glyph }}</span>
  </span>
</template>

<script>
import { getToolIconConfig } from '@/utils/topicToolIconConfig'

export default {
  name: 'TopicToolIconBadge',
  props: {
    toolName: { type: String, default: '' },
  },
  computed: {
    config() {
      return getToolIconConfig(this.toolName)
    },
  },
}
</script>

<style scoped>
.topic-tool-icon-badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 16px;
  height: 16px;
  border-radius: 3px;
  flex-shrink: 0;
}
.glyph {
  font-size: 10px;
  line-height: 1;
}
</style>
