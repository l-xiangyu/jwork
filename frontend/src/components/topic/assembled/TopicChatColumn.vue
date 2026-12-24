<template>
  <div class="topic-chat-column" data-testid="topic-chat-column">
    <slot />
  </div>
</template>

<script>
/**
 * 对话列纵向组装容器：头部 + 消息列表(flex:1) + 底部输入(flex-shrink:0)
 */
export default {
  name: 'TopicChatColumn',
}
</script>

<style scoped>
.topic-chat-column {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
  overflow: hidden;
  background: #fff;
}
.topic-chat-column > :first-child,
.topic-chat-column > :last-child {
  flex-shrink: 0;
}
.topic-chat-column > :nth-child(2) {
  flex: 1;
  min-height: 0;
  overflow: hidden;
}
</style>
