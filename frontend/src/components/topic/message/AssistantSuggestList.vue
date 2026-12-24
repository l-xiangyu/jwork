<template>
  <div v-if="suggestions.length" class="assistant-suggest-list" data-testid="assistant-suggest-list">
    <button
      v-for="(item, index) in suggestions"
      :key="`${index}-${item}`"
      type="button"
      class="suggest-item"
      data-testid="assistant-suggest-item"
      @click="$emit('suggest-click', item)"
    >
      <span class="suggest-text">{{ item }}</span>
      <span class="suggest-arrow" aria-hidden="true">→</span>
    </button>
  </div>
</template>

<script>
export default {
  name: 'AssistantSuggestList',
  props: {
    suggestions: { type: Array, default: () => [] },
  },
}
</script>

<style scoped>
.assistant-suggest-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-top: 8px;
}
.suggest-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  width: fit-content;
  max-width: 100%;
  padding: 8px 10px;
  border: none;
  border-radius: 8px;
  background: #f3f4f6;
  color: #374151;
  font-size: 12px;
  line-height: 1.4;
  text-align: left;
  cursor: pointer;
}
.suggest-item:hover { background: #e5e7eb; }
.suggest-text {
  min-width: 0;
  word-break: break-word;
}
.suggest-arrow {
  flex-shrink: 0;
  color: #9ca3af;
}
</style>
