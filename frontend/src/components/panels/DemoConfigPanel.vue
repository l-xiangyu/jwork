<template>
  <collapsible-panel
    :title="panelTitle"
    :expandable="config.expandable"
    :default-expanded="config.default_expanded !== false"
  >
    <div v-if="hasMultipleGroups" class="group-tabs">
      <button
        v-for="group in groups"
        :key="group.group_key"
        type="button"
        class="group-tab"
        :class="{ active: group.group_key === currentGroupKey }"
        @click="currentGroupKey = group.group_key"
      >
        {{ resolveLocaleText(group.group_name) }}
      </button>
    </div>
    <div class="template-grid">
      <button
        v-for="tpl in visibleTemplates"
        :key="tpl.value"
        type="button"
        class="template-card"
        :class="{ selected: selectedTemplateKey === tpl.value }"
        @click="onTemplateClick(tpl)"
      >
        <div class="template-thumb" :style="thumbStyle(tpl)">
          <span v-if="!tpl.thumbnail_url" class="template-thumb-placeholder">📄</span>
          <img v-else :src="tpl.thumbnail_url" :alt="resolveLocaleText(tpl.label)" />
        </div>
        <div class="template-info">
          <span class="template-label">{{ resolveLocaleText(tpl.label) || tpl.value }}</span>
          <span v-if="tpl.sub_text" class="template-tag">{{ resolveLocaleText(tpl.sub_text) }}</span>
        </div>
      </button>
    </div>
  </collapsible-panel>
</template>

<script>
import CollapsiblePanel from './CollapsiblePanel.vue'
import { resolveLocaleText } from '@/utils/localeText'

export default {
  name: 'DemoConfigPanel',
  components: { CollapsiblePanel },
  props: {
    config: { type: Object, required: true },
    selectedTemplateKey: { type: String, default: '' },
    readOnly: { type: Boolean, default: false },
  },
  data() {
    const demo = this.config.demo || {}
    return {
      currentGroupKey: demo.default_selected_group_key || (demo.groups && demo.groups[0] && demo.groups[0].group_key) || '',
    }
  },
  computed: {
    panelTitle() {
      return resolveLocaleText(this.config.title)
    },
    groups() {
      return (this.config.demo && this.config.demo.groups) || []
    },
    hasMultipleGroups() {
      return this.groups.length > 1
    },
    visibleTemplates() {
      if (!this.hasMultipleGroups) {
        return this.groups.flatMap(g => g.children || [])
      }
      const group = this.groups.find(g => g.group_key === this.currentGroupKey) || this.groups[0]
      return (group && group.children) || []
    },
  },
  methods: {
    resolveLocaleText,
    thumbStyle(tpl) {
      const ratio = tpl.aspect_ratio || 1.778
      return { paddingBottom: `${(1 / ratio) * 100}%` }
    },
    onTemplateClick(tpl) {
      if (this.readOnly) return
      this.$emit('template-select', tpl)
    },
  },
}
</script>

<style scoped>
.group-tabs {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 4px;
}
.group-tab {
  height: 28px;
  padding: 0 12px;
  border: 1px solid #e5e5ea;
  border-radius: 9999px;
  background: #fff;
  font-size: 12px;
  color: #666;
  cursor: pointer;
}
.group-tab.active {
  border-color: #7c5cfc;
  color: #7c5cfc;
  background: rgba(124, 92, 252, 0.06);
}
.template-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(140px, 1fr));
  gap: 12px;
}
.template-card {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 8px;
  border: 2px solid #e5e5ea;
  border-radius: 12px;
  background: #fff;
  cursor: pointer;
  text-align: left;
  transition: border-color 0.15s, box-shadow 0.15s;
}
.template-card:hover {
  border-color: #c4c4cc;
}
.template-card.selected {
  border-color: #7c5cfc;
  box-shadow: 0 0 0 1px rgba(124, 92, 252, 0.2);
}
.template-thumb {
  position: relative;
  width: 100%;
  border-radius: 8px;
  background: #f3f3f6;
  overflow: hidden;
}
.template-thumb img {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.template-thumb-placeholder {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 28px;
}
.template-info {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}
.template-label {
  font-size: 13px;
  font-weight: 500;
  color: #333;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.template-tag {
  flex-shrink: 0;
  font-size: 10px;
  padding: 2px 6px;
  border-radius: 4px;
  background: rgba(124, 92, 252, 0.1);
  color: #7c5cfc;
}
</style>
