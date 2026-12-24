<template>
  <div class="collapsible-panel">
    <button
      v-if="expandable"
      type="button"
      class="collapsible-header"
      @click="expanded = !expanded"
    >
      <span class="collapsible-title">{{ title }}</span>
      <span class="collapsible-chevron" :class="{ open: expanded }">▼</span>
    </button>
    <div v-else-if="title" class="collapsible-title-static">{{ title }}</div>
    <div v-show="!expandable || expanded" class="collapsible-body">
      <slot />
    </div>
  </div>
</template>

<script>
export default {
  name: 'CollapsiblePanel',
  props: {
    title: { type: String, default: '' },
    expandable: { type: Boolean, default: false },
    defaultExpanded: { type: Boolean, default: true },
  },
  data() {
    return {
      expanded: this.defaultExpanded,
    }
  },
}
</script>

<style scoped>
.collapsible-panel {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.collapsible-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
  padding: 0;
  border: none;
  background: none;
  cursor: pointer;
  text-align: left;
}
.collapsible-title,
.collapsible-title-static {
  font-size: 14px;
  font-weight: 500;
  color: #1a1a2e;
}
.collapsible-chevron {
  font-size: 10px;
  color: #999;
  transition: transform 0.15s;
}
.collapsible-chevron.open {
  transform: rotate(180deg);
}
.collapsible-body {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
</style>
