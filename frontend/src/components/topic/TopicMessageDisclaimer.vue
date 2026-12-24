<template>
  <div v-if="visible" class="topic-message-disclaimer" data-testid="topic-message-disclaimer">
    AI 生成内容，仅供参考
  </div>
</template>

<script>
export default {
  name: 'TopicMessageDisclaimer',
  props: {
    visible: { type: Boolean, default: false },
  },
}
</script>

<style scoped>
.topic-message-disclaimer {
  margin: 10px auto 0;
  text-align: center;
  font-size: 12px;
  line-height: 16px;
  color: #9ca3af;
}
</style>
