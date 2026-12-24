<template>
  <!--
    技能配置面板容器 — 对齐原版 ScenePanelContainer.tsx
  -->
  <div class="scene-config-panel">
    <skill-panel-skeleton v-if="loading" :variant="variant" />
    <template v-else-if="panels && panels.length">
      <component
        :is="panelComponent(panel)"
        v-for="(panel, index) in panels"
        :key="panelKey(panel, index)"
        :config="panel"
        :field-values="fieldValues"
        :selected-template-key="selectedTemplateKey"
        :read-only="readOnly"
        @field-change="onFieldChange"
        @template-select="onTemplateSelect"
        @guide-click="onGuideClick"
      />
    </template>
  </div>
</template>

<script>
import SkillPanelSkeleton from '@/components/SkillPanelSkeleton.vue'
import FieldConfigPanel from '@/components/panels/FieldConfigPanel.vue'
import DemoConfigPanel from '@/components/panels/DemoConfigPanel.vue'
import GuideConfigPanel from '@/components/panels/GuideConfigPanel.vue'
import { SkillPanelType } from '@/constants/skillPanelTypes'
import { resolveLocaleText } from '@/utils/localeText'

export default {
  name: 'SceneConfigPanel',
  components: {
    SkillPanelSkeleton,
    FieldConfigPanel,
    DemoConfigPanel,
    GuideConfigPanel,
  },
  props: {
    panels: { type: Array, default: () => [] },
    loading: { type: Boolean, default: false },
    /** 'home' | 'topic' */
    variant: { type: String, default: 'home' },
    fieldValues: { type: Object, default: () => ({}) },
    selectedTemplateKey: { type: String, default: '' },
    readOnly: { type: Boolean, default: false },
  },
  methods: {
    panelComponent(panel) {
      switch (panel.type) {
        case SkillPanelType.FIELD: return 'FieldConfigPanel'
        case SkillPanelType.DEMO: return 'DemoConfigPanel'
        case SkillPanelType.GUIDE: return 'GuideConfigPanel'
        default: return null
      }
    },
    panelKey(panel, index) {
      return `${panel.type}-${resolveLocaleText(panel.title)}-${index}`
    },
    onFieldChange(payload) {
      this.$emit('field-change', payload)
    },
    onTemplateSelect(template) {
      this.$emit('template-select', template)
    },
    onGuideClick(item) {
      this.$emit('guide-click', item)
    },
  },
}
</script>

<style scoped>
.scene-config-panel {
  display: flex;
  flex-direction: column;
  gap: 16px;
  width: 100%;
}
</style>
