<template>
  <span class="topic-suspended-badge" data-testid="topic-suspended-badge">
    <svg
      class="badge-icon"
      width="12"
      height="12"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      stroke-width="2"
      stroke-linecap="round"
      stroke-linejoin="round"
      aria-hidden="true"
    >
      <rect x="6" y="4" width="4" height="16" />
      <rect x="14" y="4" width="4" height="16" />
    </svg>
    <span>{{ text }}</span>
  </span>
</template>

<script>
import { TOPIC_INTERRUPT_NOTICE } from '@/utils/topicInterrupt'

export default {
  name: 'TopicSuspendedBadge',
  props: {
    text: { type: String, default: TOPIC_INTERRUPT_NOTICE },
  },
}
</script>

<style scoped>
.topic-suspended-badge {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  margin-top: 8px;
  padding: 4px 8px;
  border-radius: 999px;
  background: #f5f6f7;
  color: #9ca3af;
  font-size: 12px;
  line-height: 1.4;
}
.badge-icon {
  flex-shrink: 0;
}
</style>
