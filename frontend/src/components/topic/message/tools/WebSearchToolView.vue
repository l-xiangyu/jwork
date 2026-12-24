<template>
  <div class="web-search-tool-view" data-testid="web-search-tool-view">
    <topic-tool-pill
      tool-name="web_search"
      :action="actionLabel"
      :remark="keywordsText"
      :loading="loading"
      :show-suffix="groups.length > 0"
      @click="expanded = !expanded"
      @suffix-click="expanded = !expanded"
    />
    <div v-if="expanded && groups.length" class="search-detail">
      <div v-for="group in groups" :key="group.keyword" class="search-group">
        <div class="search-keyword">搜索内容: {{ group.keyword }}</div>
        <a
          v-for="(item, i) in (group.results || [])"
          :key="i"
          class="search-link"
          :href="item.url || '#'"
          target="_blank"
          rel="noopener"
        >{{ item.title || item.url }}</a>
      </div>
    </div>
  </div>
</template>

<script>
import TopicToolPill from '@/components/topic/message/tools/TopicToolPill'
import { buildToolData, isToolLoading, parseWebSearchGroups } from '@/utils/topicToolMessage'
import { resolveToolActionLabel } from '@/utils/topicToolIconConfig'

export default {
  name: 'WebSearchToolView',
  components: { TopicToolPill },
  props: {
    toolCall: { type: Object, default: null },
    toolResponse: { type: Object, default: null },
  },
  data() {
    return { expanded: false }
  },
  computed: {
    toolData() { return buildToolData(this.toolCall, this.toolResponse) },
    loading() { return isToolLoading(this.toolData) },
    groups() { return parseWebSearchGroups(this.toolData) },
    actionLabel() {
      return resolveToolActionLabel(this.toolData.name, '互联网搜索')
    },
    keywordsText() {
      if (!this.groups.length) return this.toolData.action || ''
      return this.groups.map((g) => g.keyword).filter(Boolean).join(', ')
    },
  },
}
</script>

<style scoped>
.web-search-tool-view { margin: 4px 0; max-width: 100%; }
.search-detail {
  margin-top: 6px;
  padding: 8px 10px;
  border: 1px solid #ececf0;
  border-radius: 8px;
  background: #f0f7ff;
}
.search-group { margin-bottom: 8px; }
.search-keyword { font-size: 11px; font-weight: 600; margin-bottom: 4px; color: #374151; }
.search-link {
  display: block;
  font-size: 11px;
  color: #3b82f6;
  text-decoration: none;
  margin-bottom: 2px;
}
</style>
