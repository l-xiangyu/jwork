<template>
  <div
    class="file-detail-tab-item"
    :class="{ active: isActive }"
    :data-tab-id="tab.id"
    @click="$emit('select', tab.id)"
    @contextmenu.prevent="$emit('contextmenu', $event, tab.id)"
  >
    <file-tree-type-icon :node="tab.file" />
    <span class="tab-title" :title="tab.title">{{ tab.title }}</span>
    <button
      type="button"
      class="tab-close"
      aria-label="关闭标签"
      data-testid="tab-close-button"
      @click.stop="$emit('close', tab.id)"
    >
      <svg viewBox="0 0 12 12" width="12" height="12" fill="none" stroke="currentColor" stroke-width="1.5">
        <path d="M2 2l8 8M10 2L2 10" stroke-linecap="round"/>
      </svg>
    </button>
  </div>
</template>

<script>
import FileTreeTypeIcon from '@/components/file-tree/FileTreeTypeIcon.vue'

export default {
  name: 'FileDetailTabItem',
  components: { FileTreeTypeIcon },
  props: {
    tab: { type: Object, required: true },
    isActive: { type: Boolean, default: false },
  },
}
</script>

<style scoped>
.file-detail-tab-item {
  position: relative;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 28px;
  padding: 0 8px;
  border-radius: 8px;
  cursor: pointer;
  flex-shrink: 0;
  max-width: 220px;
  user-select: none;
  transition: background 0.15s;
}
.file-detail-tab-item:hover {
  background: rgba(0, 0, 0, 0.05);
}
.file-detail-tab-item.active {
  background: #fff;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.1);
}
.tab-title {
  font-size: 12px;
  line-height: 16px;
  color: #1a1a2e;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 140px;
}
.tab-close {
  display: none;
  width: 16px;
  height: 16px;
  padding: 0;
  border: none;
  border-radius: 4px;
  background: transparent;
  color: #666;
  cursor: pointer;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.file-detail-tab-item:hover .tab-close,
.file-detail-tab-item.active .tab-close {
  display: inline-flex;
}
.tab-close:hover {
  background: rgba(0, 0, 0, 0.08);
}
</style>
