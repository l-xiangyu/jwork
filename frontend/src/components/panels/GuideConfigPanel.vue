<template>
  <collapsible-panel
    :title="panelTitle"
    :expandable="config.expandable"
    :default-expanded="config.default_expanded !== false"
  >
    <div class="guide-grid">
      <button
        v-for="item in guideItems"
        :key="item.key"
        type="button"
        class="guide-item"
        @click="onItemClick(item)"
      >
        <div class="guide-icon-wrap">
          <img
            v-if="isImageIcon(item.icon)"
            :src="item.icon"
            :alt="resolveLocaleText(item.title)"
            class="guide-icon-img"
          />
          <span v-else class="guide-icon-emoji">{{ item.icon }}</span>
        </div>
        <div class="guide-content">
          <p class="guide-title">{{ resolveLocaleText(item.title) }}</p>
          <p class="guide-desc">{{ resolveLocaleText(item.description) }}</p>
        </div>
        <span class="guide-arrow" aria-hidden="true">→</span>
      </button>
    </div>
  </collapsible-panel>
</template>

<script>
import CollapsiblePanel from './CollapsiblePanel.vue'
import { resolveLocaleText } from '@/utils/localeText'

export default {
  name: 'GuideConfigPanel',
  components: { CollapsiblePanel },
  props: {
    config: { type: Object, required: true },
    readOnly: { type: Boolean, default: false },
  },
  computed: {
    panelTitle() {
      return resolveLocaleText(this.config.title)
    },
    guideItems() {
      return (this.config.guide && this.config.guide.items) || []
    },
  },
  methods: {
    resolveLocaleText,
    isImageIcon(icon) {
      return icon && (icon.startsWith('http') || icon.startsWith('/'))
    },
    onItemClick(item) {
      if (this.readOnly) return
      this.$emit('guide-click', item)
    },
  },
}
</script>

<style scoped>
.guide-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(220px, 1fr));
  gap: 8px;
}
.guide-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 14px;
  border: 1px solid #e5e5ea;
  border-radius: 8px;
  background: #fff;
  cursor: pointer;
  text-align: left;
  transition: background 0.15s;
}
.guide-item:hover {
  background: #f8f8fa;
}
.guide-icon-wrap {
  flex-shrink: 0;
  width: 42px;
  height: 42px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 8px;
  background: rgba(124, 92, 252, 0.1);
}
.guide-icon-img {
  width: 28px;
  height: 28px;
  object-fit: contain;
}
.guide-icon-emoji {
  font-size: 22px;
  line-height: 1;
}
.guide-content {
  flex: 1;
  min-width: 0;
}
.guide-title {
  margin: 0;
  font-size: 14px;
  font-weight: 500;
  color: #1a1a2e;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.guide-desc {
  margin: 4px 0 0;
  font-size: 12px;
  color: #888;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.guide-arrow {
  flex-shrink: 0;
  color: #aaa;
  font-size: 14px;
}
</style>
