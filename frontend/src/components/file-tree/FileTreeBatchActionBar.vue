<template>
  <div class="batch-action-bar" data-testid="file-tree-batch-action-bar">
    <div class="batch-dropdown" ref="root">
      <button
        type="button"
        class="batch-trigger"
        data-testid="file-batch-trigger"
        :disabled="disabled"
        @click.stop="toggle"
      >
        批量操作
        <svg viewBox="0 0 24 24" width="12" height="12" fill="none" stroke="currentColor" stroke-width="2">
          <polyline points="6 9 12 15 18 9" />
        </svg>
      </button>
      <div v-if="open" class="menu-backdrop" @click="close" />
      <div v-if="open" class="menu-panel" role="menu" data-testid="file-batch-menu">
        <button
          v-for="item in actions"
          :key="item.key"
          type="button"
          class="menu-item"
          role="menuitem"
          :data-testid="'file-batch-action-' + item.key"
          @click.stop="onAction(item.key)"
        >
          {{ item.label }}
        </button>
      </div>
    </div>
  </div>
</template>

<script>
import { FILE_BATCH_ACTIONS } from '@/constants/fileBatchActions'

export default {
  name: 'FileTreeBatchActionBar',
  props: {
    disabled: {
      type: Boolean,
      default: false,
    },
  },
  data() {
    return {
      open: false,
    }
  },
  computed: {
    actions() {
      return FILE_BATCH_ACTIONS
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
      if (this.disabled) return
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
    onAction(key) {
      this.$emit('action', key)
      this.close()
    },
  },
}
</script>

<style scoped>
.batch-action-bar {
  flex-shrink: 0;
  padding: 8px 12px;
  border-top: 1px solid #e8e8ec;
  background: #fff;
}

.batch-dropdown {
  position: relative;
}

.batch-trigger {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  border: 1px solid #e4e4e7;
  border-radius: 8px;
  background: #fff;
  padding: 6px 12px;
  font-size: 13px;
  line-height: 20px;
  color: #18181b;
  cursor: pointer;
}

.batch-trigger:hover:not(:disabled) {
  border-color: #d4d4d8;
  background: #fafafa;
}

.batch-trigger:disabled {
  opacity: 0.5;
  cursor: default;
}

.menu-backdrop {
  position: fixed;
  inset: 0;
  z-index: 40;
}

.menu-panel {
  position: absolute;
  bottom: calc(100% + 4px);
  left: 0;
  z-index: 50;
  min-width: 160px;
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
</style>
