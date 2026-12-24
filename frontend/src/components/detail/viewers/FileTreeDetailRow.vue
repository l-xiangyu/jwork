<template>
  <div class="file-tree-detail-row">
    <div
      class="tree-row"
      :class="{ clickable: node.is_directory && hasChildren }"
      @click="onRowClick"
    >
      <div class="col-name" :style="{ paddingLeft: (12 + level * 20) + 'px' }">
        <button
          v-if="hasChildren"
          type="button"
          class="expand-btn"
          @click.stop="$emit('toggle', node.relative_file_path)"
        >
          {{ isExpanded ? '▾' : '▸' }}
        </button>
        <span v-else class="expand-placeholder" />
        <span class="node-icon">{{ node.is_directory ? '📁' : '📄' }}</span>
        <span class="node-name" :title="node.file_name">{{ node.file_name }}</span>
      </div>
      <div class="col-time">{{ formatTime(node.updated_at) }}</div>
      <div class="col-size">{{ formatSize(node) }}</div>
    </div>
    <template v-if="isExpanded && hasChildren">
      <file-tree-detail-row
        v-for="child in node.children"
        :key="child.relative_file_path"
        :node="child"
        :level="level + 1"
        :expanded-paths="expandedPaths"
        @toggle="$emit('toggle', $event)"
      />
    </template>
  </div>
</template>

<script>
import { formatFileSize } from '@/utils/specialFilePreview'

export default {
  name: 'FileTreeDetailRow',
  components: {
    FileTreeDetailRow: () => import('./FileTreeDetailRow.vue'),
  },
  props: {
    node: { type: Object, required: true },
    level: { type: Number, default: 0 },
    expandedPaths: { type: Array, default: () => [] },
  },
  computed: {
    hasChildren() {
      return !!(this.node.children && this.node.children.length)
    },
    isExpanded() {
      return this.expandedPaths.includes(this.node.relative_file_path)
    },
  },
  methods: {
    onRowClick() {
      if (this.node.is_directory && this.hasChildren) {
        this.$emit('toggle', this.node.relative_file_path)
      }
    },
    formatTime(value) {
      if (!value) return '-'
      return String(value).slice(0, 16)
    },
    formatSize(node) {
      if (node.is_directory) {
        const total = this.sumDirSize(node)
        return total > 0 ? formatFileSize(total) : '-'
      }
      return node.file_size ? formatFileSize(node.file_size) : '-'
    },
    sumDirSize(node) {
      if (!node.is_directory) return Number(node.file_size) || 0
      if (!node.children) return 0
      return node.children.reduce((sum, child) => sum + this.sumDirSize(child), 0)
    },
  },
}
</script>

<style scoped>
.tree-row {
  display: grid;
  grid-template-columns: 1fr 160px 100px;
  gap: 8px;
  padding: 6px 16px 6px 0;
  font-size: 13px;
  color: #374151;
  align-items: center;
}
.tree-row:hover {
  background: #f9fafb;
}
.tree-row.clickable {
  cursor: pointer;
}
.col-name {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}
.expand-btn,
.expand-placeholder {
  width: 16px;
  flex-shrink: 0;
  border: none;
  background: none;
  padding: 0;
  cursor: pointer;
  color: #6b7280;
  font-size: 12px;
}
.node-icon {
  flex-shrink: 0;
}
.node-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.col-time,
.col-size {
  font-size: 12px;
  color: #6b7280;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
