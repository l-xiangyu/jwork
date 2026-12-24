<template>
  <div v-if="open" class="project-actions-menu" data-testid="project-actions-menu">
    <div class="menu-backdrop" data-testid="project-actions-backdrop" @click="$emit('close')" />
    <div class="menu-panel" role="menu">
      <button
        v-for="item in menuItems"
        :key="item.key"
        type="button"
        class="menu-item"
        :class="{ danger: item.danger }"
        role="menuitem"
        :data-testid="item.testId"
        @click.stop="onSelect(item.key)"
      >
        {{ item.label }}
      </button>
    </div>
  </div>
</template>

<script>
import { buildProjectActionMenuItems } from '@/utils/projectActionMenu'

export default {
  name: 'ProjectActionsMenu',
  props: {
    open: {
      type: Boolean,
      default: false,
    },
    project: {
      type: Object,
      default: null,
    },
  },
  computed: {
    menuItems() {
      return buildProjectActionMenuItems(this.project)
    },
  },
  methods: {
    onSelect(key) {
      this.$emit('select', key)
      this.$emit('close')
    },
  },
}
</script>

<style scoped>
.project-actions-menu {
  position: relative;
}

.menu-backdrop {
  position: fixed;
  inset: 0;
  z-index: 40;
}

.menu-panel {
  position: absolute;
  top: calc(100% + 4px);
  right: 0;
  z-index: 50;
  min-width: 200px;
  padding: 4px;
  border: 1px solid #e4e4e7;
  border-radius: 8px;
  background: #fff;
  box-shadow: 0 10px 30px rgba(0, 0, 0, 0.12);
}

.menu-item {
  display: block;
  width: 100%;
  padding: 8px 10px;
  border: none;
  border-radius: 6px;
  background: transparent;
  text-align: left;
  font-size: 13px;
  line-height: 20px;
  color: #18181b;
  cursor: pointer;
}

.menu-item:hover {
  background: #f4f4f5;
}

.menu-item.danger {
  color: #ef4444;
}

.menu-item.danger:hover {
  background: #fef2f2;
}
</style>
