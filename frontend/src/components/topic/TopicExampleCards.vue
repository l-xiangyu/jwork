<template>
  <div class="topic-example-cards" data-testid="topic-example-cards">
    <div v-if="loading" class="example-loading">
      <span class="example-spinner" aria-hidden="true" />
    </div>
    <template v-else-if="examples.length">
      <button
        v-for="(example, index) in examples"
        :key="example.id + '-' + index"
        type="button"
        class="example-card"
        :style="cardStyle(index)"
        data-testid="topic-example-card"
        @click="onCardClick(example)"
      >
        <span class="example-title">{{ example.title.zh_CN }}</span>
        <span class="example-arrow" :style="{ color: theme(index).arrow }">
          <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2">
            <path d="M12 19V5"/><path d="M5 12l7-7 7 7"/>
          </svg>
        </span>
      </button>
      <button type="button" class="example-refresh" data-testid="topic-example-refresh" @click="$emit('refresh')">
        <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2">
          <path d="M21 12a9 9 0 1 1-3-6.7"/><path d="M21 3v6h-6"/>
        </svg>
        <span>换一批</span>
      </button>
    </template>
  </div>
</template>

<script>
import { TOPIC_EXAMPLE_CARD_THEMES } from '@/constants/topicExamples'

export default {
  name: 'TopicExampleCards',
  props: {
    examples: { type: Array, default: () => [] },
    loading: { type: Boolean, default: false },
  },
  methods: {
    theme(index) {
      return TOPIC_EXAMPLE_CARD_THEMES[index % TOPIC_EXAMPLE_CARD_THEMES.length]
    },
    cardStyle(index) {
      const t = this.theme(index)
      return {
        backgroundColor: t.bg,
        '--example-hover-bg': t.hover,
      }
    },
    onCardClick(example) {
      const content = example.content && example.content.zh_CN
      this.$emit('card-click', content)
    },
  },
}
</script>

<style scoped>
.topic-example-cards {
  display: flex;
  flex-direction: column;
  gap: 8px;
  width: 100%;
}
.example-loading {
  display: flex;
  justify-content: center;
  padding: 16px 0;
}
.example-spinner {
  width: 16px;
  height: 16px;
  border: 2px solid #e5e7eb;
  border-top-color: #7c5cfc;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}
.example-card {
  display: flex;
  align-items: center;
  gap: 4px;
  width: 100%;
  padding: 8px 10px;
  border: none;
  border-radius: 8px;
  cursor: pointer;
  text-align: left;
  transition: background 0.2s, opacity 0.2s;
}
.example-card:hover { background: var(--example-hover-bg) !important; }
.example-card:active { opacity: 0.85; }
.example-title {
  flex: 1;
  min-width: 0;
  font-size: 14px;
  line-height: 1.4;
  color: #1c1d23;
  white-space: pre-wrap;
}
.example-arrow {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 20px;
  height: 20px;
}
.example-refresh {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 8px 0;
  border: none;
  background: transparent;
  color: rgba(28, 29, 35, 0.6);
  font-size: 13px;
  cursor: pointer;
}
.example-refresh:hover { color: rgba(28, 29, 35, 0.85); }
@keyframes spin { to { transform: rotate(360deg); } }
</style>
