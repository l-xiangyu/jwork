<template>
  <collapsible-panel
    :title="panelTitle"
    :expandable="config.expandable"
    :default-expanded="config.default_expanded !== false"
  >
    <filter-capsule-row
      v-for="item in fieldItems"
      :key="item.data_key"
      :label="resolveLocaleText(item.label)"
      :options="getFlatOptions(item)"
      :current-value="getFieldValue(item.data_key)"
      @change="onFieldChange(item.data_key, $event)"
    />
  </collapsible-panel>
</template>

<script>
import CollapsiblePanel from './CollapsiblePanel.vue'
import FilterCapsuleRow from './FilterCapsuleRow.vue'
import { resolveLocaleText, isOptionGroup } from '@/utils/localeText'

export default {
  name: 'FieldConfigPanel',
  components: { CollapsiblePanel, FilterCapsuleRow },
  props: {
    config: { type: Object, required: true },
    fieldValues: { type: Object, default: () => ({}) },
    readOnly: { type: Boolean, default: false },
  },
  computed: {
    panelTitle() {
      return resolveLocaleText(this.config.title)
    },
    fieldItems() {
      return (this.config.field && this.config.field.items) || []
    },
  },
  methods: {
    resolveLocaleText,
    getFieldValue(dataKey) {
      if (this.fieldValues[dataKey] != null) return this.fieldValues[dataKey]
      const item = this.fieldItems.find(f => f.data_key === dataKey)
      return item ? (item.current_value || item.default_value || '') : ''
    },
    getFlatOptions(item) {
      const flat = []
      for (const opt of item.options || []) {
        if (isOptionGroup(opt)) {
          for (const child of opt.children || []) {
            flat.push({
              value: String(child.value),
              label: resolveLocaleText(child.label) || String(child.value),
            })
          }
        } else {
          flat.push({
            value: String(opt.value),
            label: resolveLocaleText(opt.label) || String(opt.value),
          })
        }
      }
      return flat
    },
    onFieldChange(dataKey, value) {
      if (this.readOnly) return
      this.$emit('field-change', { dataKey, value })
    },
  },
}
</script>
