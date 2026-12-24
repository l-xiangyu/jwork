<template>
  <div class="file-menu-dropdown" ref="root">
    <div @click.stop="toggle">
      <slot />
    </div>
    <div v-if="open" class="menu-backdrop" @click="close" />
    <div v-if="open" class="menu-panel" role="menu" data-testid="file-add-menu">
      <template v-for="item in menuItems">
        <div
          v-if="item.divider"
          :key="item.key"
          class="menu-divider"
        />
        <button
          v-else
          :key="item.key"
          type="button"
          class="menu-item"
          role="menuitem"
          :data-testid="'file-add-menu-' + item.key"
          @click.stop="onSelect(item)"
        >
          {{ item.label }}
        </button>
      </template>
    </div>
  </div>
</template>

<script>
import { buildFileMenuItems, resolveFileMenuAction } from '@/utils/fileMenuItems'

export default {
  name: 'FileMenuDropdown',
  props: {
    onAddFile: {
      type: Function,
      default: null,
    },
  },
  data() {
    return {
      open: false,
    }
  },
  computed: {
    menuItems() {
      return buildFileMenuItems({
        onAddFile: this.onAddFile,
      })
    },
  },
  mounted() {
    document.addEventListener('click', this.onDocumentClick)
  },
  beforeDestroy() {
    document.removeEventListener('click', this.onDocumentClick)
  },
  methods: {
    toggle() {
      this.open = !this.open
    },
    close() {
      this.open = false
    },
    onDocumentClick(e) {
      if (!this.open) return
      const root = this.$refs.root
      if (root && !root.contains(e.target)) this.close()
    },
    onSelect(item) {
      resolveFileMenuAction(item, {
        onAddFile: this.onAddFile,
      })
      this.close()
    },
  },
}
</script>

<style scoped>
.file-menu-dropdown {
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
  left: 0;
  z-index: 50;
  min-width: 180px;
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

.menu-divider {
  height: 1px;
  margin: 4px 0;
  background: #e4e4e7;
}
</style>
