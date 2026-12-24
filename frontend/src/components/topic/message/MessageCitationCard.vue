<template>
  <div v-if="citations.length" class="message-citation-card" data-testid="message-citation-card">
    <button type="button" class="citation-header" @click="expanded = !expanded">
      <span class="citation-title">引用来源 ({{ citations.length }})</span>
      <span class="citation-chevron" :class="{ collapsed: !expanded }">▼</span>
    </button>
    <ul v-if="expanded" class="citation-list">
      <li
        v-for="source in citations"
        :key="source.index"
        class="citation-item"
        :class="{ highlighted: highlightedIndex === source.index }"
        @mouseenter="$emit('highlight', source.index)"
        @mouseleave="$emit('highlight', null)"
      >
        <button type="button" class="citation-link" @click="onCitationClick(source)">
          <span class="citation-index">[{{ source.index }}]</span>
          <span class="citation-label">{{ source.title }}</span>
          <span v-if="source.type === 'url'" class="citation-external">↗</span>
        </button>
      </li>
    </ul>
  </div>
</template>

<script>
export default {
  name: 'MessageCitationCard',
  props: {
    citations: { type: Array, default: () => [] },
    highlightedIndex: { type: Number, default: null },
  },
  data() {
    return { expanded: true }
  },
  methods: {
    onCitationClick(source) {
      if (source.type === 'url' && source.url) {
        window.open(source.url, '_blank', 'noopener,noreferrer')
        return
      }
      this.$emit('citation-click', source)
    },
  },
}
</script>

<style scoped>
.message-citation-card {
  margin-top: 8px;
  width: 100%;
}
.citation-header {
  display: flex;
  align-items: center;
  gap: 6px;
  width: 100%;
  padding: 0;
  border: none;
  border-top: 1px dashed #e5e7eb;
  background: none;
  cursor: pointer;
  padding-top: 8px;
  margin-bottom: 8px;
}
.citation-title {
  flex: 1;
  text-align: left;
  font-size: 12px;
  color: #6b7280;
}
.citation-chevron {
  font-size: 10px;
  color: #9ca3af;
  transition: transform 0.2s;
}
.citation-chevron.collapsed { transform: rotate(-90deg); }
.citation-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.citation-item.highlighted .citation-link {
  background: #ede9fe;
  border-color: #c4b5fd;
}
.citation-link {
  display: flex;
  align-items: center;
  gap: 6px;
  width: 100%;
  padding: 6px 8px;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  background: #fafafa;
  text-align: left;
  cursor: pointer;
  font-size: 12px;
  color: #374151;
}
.citation-link:hover { background: #f3f4f6; }
.citation-index { color: #7c5cfc; font-weight: 600; flex-shrink: 0; }
.citation-label {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.citation-external { flex-shrink: 0; color: #9ca3af; }
</style>
