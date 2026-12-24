<template>
  <span
    v-if="showTag"
    class="topic-mode-tag"
    :style="{ backgroundColor: tagColor }"
    :title="tagLabel"
    data-testid="topic-mode-tag"
  >
    {{ tagIcon }}
  </span>
</template>

<script>
/**
 * 话题模式标签 — 简化对齐原版 ModeTag
 */
const MODE_META = {
  general: { icon: '💬', label: '通用', color: '#6366f1' },
  magic: { icon: '✨', label: 'JAI', color: '#7c5cfc' },
  design: { icon: '🎨', label: '设计', color: '#8b5cf6' },
  slider: { icon: '📊', label: '幻灯片', color: '#f59e0b' },
  'data-analyst': { icon: '📈', label: '数据分析', color: '#10b981' },
  custom_agent: { icon: '🤖', label: '自定义', color: '#3b82f6' },
}

export default {
  name: 'TopicModeTag',
  props: {
    mode: { type: String, default: 'general' },
    agentCode: { type: String, default: '' },
    hidden: { type: Boolean, default: false },
  },
  computed: {
    showTag() {
      return !this.hidden && !!this.mode
    },
    meta() {
      const key = (this.mode || 'general').toLowerCase()
      return MODE_META[key] || MODE_META.general
    },
    tagIcon() {
      return this.meta.icon
    },
    tagLabel() {
      if (this.agentCode) return this.agentCode
      return this.meta.label
    },
    tagColor() {
      return this.meta.color + '22'
    },
  },
}
</script>

<style scoped>
.topic-mode-tag {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 18px;
  height: 18px;
  border-radius: 4px;
  font-size: 11px;
  flex-shrink: 0;
}
</style>
