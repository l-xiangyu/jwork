<template>
  <div class="search-file-viewer" data-testid="search-file-viewer">
    <div v-if="!groups.length" class="viewer-empty" data-testid="search-empty">
      暂无搜索结果
    </div>

    <template v-else>
      <div v-if="groups.length > 1" class="keyword-tabs" data-testid="search-keyword-tabs">
        <button
          v-for="group in visibleGroups"
          :key="group.keyword"
          type="button"
          class="keyword-tab"
          :class="{ active: group.keyword === selectedKeyword }"
          :title="group.keyword"
          @click="selectedKeyword = group.keyword"
        >
          {{ truncate(group.keyword) }}
        </button>
      </div>

      <div class="search-summary" data-testid="search-summary">
        搜索「{{ selectedKeyword }}」共 {{ currentResults.length }} 条结果
      </div>

      <div class="search-results">
        <article
          v-for="(item, index) in currentResults"
          :key="item.url + '-' + index"
          class="search-card"
          data-testid="search-result-card"
        >
          <div class="card-title-row">
            <span class="card-icon">🔍</span>
            <a
              :href="item.url"
              target="_blank"
              rel="noopener noreferrer"
              class="card-title"
              :title="item.title"
            >{{ item.title }}</a>
          </div>
          <p class="card-snippet" :title="item.snippet">{{ item.snippet }}</p>
          <a
            :href="item.url"
            target="_blank"
            rel="noopener noreferrer"
            class="card-link"
          >{{ item.url }}</a>
        </article>
      </div>
    </template>
  </div>
</template>

<script>
export default {
  name: 'SearchFileViewer',
  props: {
    data: { type: Object, default: () => ({ groups: [] }) },
  },
  data() {
    return {
      selectedKeyword: '',
    }
  },
  computed: {
    groups() {
      return (this.data && Array.isArray(this.data.groups)) ? this.data.groups : []
    },
    visibleGroups() {
      return this.groups.slice(0, 5)
    },
    currentGroup() {
      if (!this.groups.length) return null
      return this.groups.find((g) => g.keyword === this.selectedKeyword) || this.groups[0]
    },
    currentResults() {
      return (this.currentGroup && this.currentGroup.results) || []
    },
  },
  watch: {
    groups: {
      immediate: true,
      handler(list) {
        if (list.length && !this.selectedKeyword) {
          this.selectedKeyword = list[0].keyword
        }
      },
    },
  },
  methods: {
    truncate(text, max = 24) {
      if (!text) return ''
      return text.length > max ? text.slice(0, max) + '…' : text
    },
  },
}
</script>

<style scoped>
.search-file-viewer {
  height: 100%;
  overflow: auto;
  padding: 12px;
  background: #f9fafb;
}
.keyword-tabs {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: 10px;
}
.keyword-tab {
  border: 1px solid #e5e7eb;
  background: #fff;
  border-radius: 999px;
  padding: 4px 10px;
  font-size: 12px;
  cursor: pointer;
  color: #6b7280;
  max-width: 160px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.keyword-tab.active {
  border-color: #7c5cfc;
  color: #7c5cfc;
  font-weight: 600;
}
.search-summary {
  font-size: 12px;
  color: #6b7280;
  margin-bottom: 10px;
}
.search-results {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.search-card {
  background: #fff;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  padding: 12px;
}
.card-title-row {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  margin-bottom: 6px;
}
.card-icon { flex-shrink: 0; font-size: 14px; }
.card-title {
  font-size: 14px;
  font-weight: 600;
  color: #111827;
  text-decoration: none;
  line-height: 1.4;
}
.card-title:hover { color: #7c5cfc; }
.card-snippet {
  margin: 0 0 6px;
  font-size: 12px;
  color: #6b7280;
  line-height: 1.5;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.card-link {
  font-size: 11px;
  color: #7c5cfc;
  text-decoration: none;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  display: block;
}
.viewer-empty {
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #9ca3af;
  font-size: 14px;
}
</style>
