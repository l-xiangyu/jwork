<template>
  <div class="message-list-fallback" data-testid="message-list-fallback">
    <div class="greeting-row">
      <span class="greeting-emoji" aria-hidden="true">👋</span>
      <typewriter-text
        :text="resolvedGreetingText"
        class-name="greeting-typewriter"
        :speed="50"
        :punctuation-delay="800"
      />
    </div>
    <p class="greeting-description">{{ descriptionText }}</p>
    <topic-example-cards
      :examples="examples"
      :loading="examplesLoading"
      @card-click="$emit('example-click', $event)"
      @refresh="$emit('refresh-examples')"
    />
  </div>
</template>

<script>
/**
 * 消息列表空状态问候卡片
 * 1:1 对齐原版 MessageListFallback/index.tsx
 */
import TypewriterText from '@/components/topic/TypewriterText'
import TopicExampleCards from '@/components/topic/TopicExampleCards'
import { TOPIC_FALLBACK_DESCRIPTION, buildTopicFallbackGreeting } from '@/utils/topicMessageFallback'

export default {
  name: 'MessageListFallback',
  components: { TypewriterText, TopicExampleCards },
  props: {
    greetingText: { type: String, default: '' },
    descriptionText: { type: String, default: TOPIC_FALLBACK_DESCRIPTION },
    examples: { type: Array, default: () => [] },
    examplesLoading: { type: Boolean, default: false },
  },
  computed: {
    resolvedGreetingText() {
      return this.greetingText || buildTopicFallbackGreeting()
    },
  },
}
</script>

<style scoped>
.message-list-fallback {
  box-sizing: border-box;
  display: flex;
  flex: 1;
  flex-direction: column;
  justify-content: center;
  gap: 10px;
  width: 100%;
  max-width: 768px;
  margin: 0 auto;
  padding: 20px 32px;
}
.greeting-row {
  display: flex;
  align-items: center;
  gap: 10px;
  color: rgba(28, 29, 35, 0.8);
}
.greeting-emoji {
  flex-shrink: 0;
  font-size: 28px;
  line-height: 40px;
  animation: wave-shake 0.5s ease-in-out;
}
.greeting-typewriter {
  font-size: 20px;
  font-weight: 600;
  line-height: 28px;
  color: rgba(28, 29, 35, 0.8);
}
.greeting-description {
  margin: 0;
  width: 100%;
  font-size: 14px;
  font-weight: 400;
  line-height: 20px;
  color: rgba(28, 29, 35, 0.8);
  white-space: pre-wrap;
}
@keyframes wave-shake {
  0% { transform: rotate(-10deg); }
  25% { transform: rotate(10deg); }
  50% { transform: rotate(0deg); }
  75% { transform: rotate(-10deg); }
  100% { transform: rotate(-10deg); }
}
</style>
