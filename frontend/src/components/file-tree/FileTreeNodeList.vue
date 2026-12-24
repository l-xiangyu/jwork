<template>
  <ul class="tree-list" :class="{ nested: level > 0 }">
    <template v-for="node in nodes">
      <li
        v-if="node.dir"
        :key="'dir-' + node.path"
        class="tree-folder"
      >
        <div
          class="tree-item folder-row"
          :class="rowClasses(node)"
          :style="{ paddingLeft: indent + 'px' }"
          :data-testid="'folder-row-' + sanitizeTestId(node.path)"
          :draggable="isDraggable(node)"
          @mousedown.left="onPointerDragStart(node, $event)"
          @mouseenter="onPointerDragEnterTarget(node, $event)"
          @click="onRowClick(node, $event)"
          @contextmenu.prevent="onContextMenu(node, $event)"
          @dragstart="onDragStart(node, $event)"
          @dragend="onDragEnd"
          @dragenter.prevent="onDragEnterTarget(node, $event)"
          @dragleave="onDragLeaveTarget(node, $event)"
          @dragover.prevent="onDragOverTarget(node, $event)"
          @drop.prevent="onDropTarget(node, $event)"
        >
          <file-tree-checkbox
            v-if="selectMode"
            :checked="checkState(node).checked"
            :indeterminate="checkState(node).indeterminate"
            :test-id="'file-checkbox-' + sanitizeTestId(node.path)"
            @change="onCheckboxChange(node, $event)"
          />
          <button
            type="button"
            class="expand-btn"
            :aria-expanded="isExpanded(node.path)"
            @click.stop="toggleFolder(node)"
          >
            <svg
              viewBox="0 0 24 24"
              width="12"
              height="12"
              fill="none"
              stroke="currentColor"
              stroke-width="2"
              :class="{ expanded: isExpanded(node.path) }"
            >
              <polyline points="9 18 15 12 9 6" />
            </svg>
          </button>
          <file-tree-type-icon :node="node" />
          <file-tree-inline-name-input
            v-if="isEditingNode(node)"
            :value="inlineEditValue"
            :error-message="inlineEditError"
            :disabled="inlineEditLoading"
            data-testid="file-tree-inline-rename"
            @input="$emit('inline-edit-input', $event)"
            @submit="$emit('inline-edit-submit')"
            @cancel="$emit('inline-edit-cancel')"
          />
          <span v-else class="file-name" :title="node.name">
            <template v-if="searchQuery">
              <span
                v-for="(part, i) in highlightParts(node.name)"
                :key="i"
                :class="{ highlight: part.match }"
              >{{ part.text }}</span>
            </template>
            <template v-else>{{ node.name }}</template>
          </span>
          <button
            v-if="showMoreActions && !selectMode && !isEditingNode(node)"
            type="button"
            class="more-btn"
            title="更多操作"
            :data-testid="'file-more-' + sanitizeTestId(node.path)"
            aria-label="更多操作"
            @click.stop="onMoreAction(node, $event)"
          >
            <svg viewBox="0 0 16 16" width="16" height="16" fill="currentColor">
              <circle cx="3" cy="8" r="1.2" />
              <circle cx="8" cy="8" r="1.2" />
              <circle cx="13" cy="8" r="1.2" />
            </svg>
          </button>
        </div>
        <file-tree-node-list
          v-if="isExpanded(node.path) && node.children && node.children.length"
          :nodes="node.children"
          :level="level + 1"
          :selected-path="selectedPath"
          :search-query="searchQuery"
          :expanded-paths="expandedPaths"
          :force-expanded-paths="forceExpandedPaths"
          :select-mode="selectMode"
          :selected-paths-map="selectedPathsMap"
          :show-more-actions="showMoreActions"
          :locate-path="locatePath"
          :editing-path="editingPath"
          :inline-edit-value="inlineEditValue"
          :inline-edit-error="inlineEditError"
          :inline-edit-loading="inlineEditLoading"
          :drag-enabled="dragEnabled"
          :dragging-paths="draggingPaths"
          :drop-target-path="dropTargetPath"
          :root-dir="rootDir"
          @select-file="$emit('select-file', $event)"
          @toggle-folder="$emit('toggle-folder', $event)"
          @toggle-selection="$emit('toggle-selection', $event)"
          @more-action="$emit('more-action', $event)"
          @context-menu="$emit('context-menu', $event)"
          @inline-edit-input="$emit('inline-edit-input', $event)"
          @inline-edit-submit="$emit('inline-edit-submit')"
          @inline-edit-cancel="$emit('inline-edit-cancel')"
          @drag-start="$emit('drag-start', $event)"
          @drag-end="$emit('drag-end', $event)"
          @drag-enter-target="$emit('drag-enter-target', $event)"
          @drag-leave-target="$emit('drag-leave-target', $event)"
          @drag-over-target="$emit('drag-over-target', $event)"
          @drop-target="$emit('drop-target', $event)"
          @pointer-drag-start="$emit('pointer-drag-start', $event)"
          @pointer-drag-enter-target="$emit('pointer-drag-enter-target', $event)"
        />
      </li>
      <li
        v-else
        :key="'file-' + node.path"
        class="tree-item file-row"
        :class="rowClasses(node)"
        :style="{ paddingLeft: indent + 'px' }"
        :data-testid="'file-row-' + sanitizeTestId(node.path)"
        :draggable="isDraggable(node)"
        @mousedown.left="onPointerDragStart(node, $event)"
        @mouseenter="onPointerDragEnterTarget(node, $event)"
        @click="onRowClick(node, $event)"
        @contextmenu.prevent="onContextMenu(node, $event)"
        @dragstart="onDragStart(node, $event)"
        @dragend="onDragEnd"
        @dragenter.prevent="onDragEnterTarget(node, $event)"
        @dragleave="onDragLeaveTarget(node, $event)"
        @dragover.prevent="onDragOverTarget(node, $event)"
        @drop.prevent="onDropTarget(node, $event)"
      >
        <file-tree-checkbox
          v-if="selectMode"
          :checked="checkState(node).checked"
          :indeterminate="checkState(node).indeterminate"
          :test-id="'file-checkbox-' + sanitizeTestId(node.path)"
          @change="onCheckboxChange(node, $event)"
        />
        <span v-if="!selectMode" class="expand-placeholder" />
        <file-tree-type-icon :node="node" />
        <file-tree-inline-name-input
          v-if="isEditingNode(node)"
          :value="inlineEditValue"
          :error-message="inlineEditError"
          :disabled="inlineEditLoading"
          data-testid="file-tree-inline-rename"
          @input="$emit('inline-edit-input', $event)"
          @submit="$emit('inline-edit-submit')"
          @cancel="$emit('inline-edit-cancel')"
        />
        <span v-else class="file-name" :title="node.name">
          <template v-if="searchQuery">
            <span
              v-for="(part, i) in highlightParts(node.name)"
              :key="i"
              :class="{ highlight: part.match }"
            >{{ part.text }}</span>
          </template>
          <template v-else>{{ node.name }}</template>
        </span>
        <button
          v-if="showMoreActions && !selectMode && !isEditingNode(node)"
          type="button"
          class="more-btn"
          title="更多操作"
          :data-testid="'file-more-' + sanitizeTestId(node.path)"
          aria-label="更多操作"
          @click.stop="onMoreAction(node, $event)"
        >
          <svg viewBox="0 0 16 16" width="16" height="16" fill="currentColor">
            <circle cx="3" cy="8" r="1.2" />
            <circle cx="8" cy="8" r="1.2" />
            <circle cx="13" cy="8" r="1.2" />
          </svg>
        </button>
      </li>
    </template>
  </ul>
</template>

<script>
import { splitHighlight } from '@/utils/fileTreeSearch'
import { getNodeCheckState } from '@/utils/fileTreeSelection'
import FileTreeCheckbox from './FileTreeCheckbox.vue'
import FileTreeTypeIcon from './FileTreeTypeIcon.vue'
import FileTreeInlineNameInput from './FileTreeInlineNameInput.vue'

export default {
  name: 'FileTreeNodeList',
  components: { FileTreeCheckbox, FileTreeTypeIcon, FileTreeInlineNameInput },
  props: {
    nodes: { type: Array, default: () => [] },
    level: { type: Number, default: 0 },
    selectedPath: { type: String, default: '' },
    searchQuery: { type: String, default: '' },
    expandedPaths: { type: Object, default: () => ({}) },
    forceExpandedPaths: { type: Array, default: () => [] },
    selectMode: { type: Boolean, default: false },
    selectedPathsMap: { type: Object, default: () => ({}) },
    showMoreActions: { type: Boolean, default: true },
    locatePath: { type: String, default: '' },
    editingPath: { type: String, default: '' },
    inlineEditValue: { type: String, default: '' },
    inlineEditError: { type: String, default: '' },
    inlineEditLoading: { type: Boolean, default: false },
    dragEnabled: { type: Boolean, default: false },
    draggingPaths: { type: Array, default: () => [] },
    dropTargetPath: { type: String, default: '' },
    rootDir: { type: String, default: '' },
  },
  computed: {
    indent() {
      const base = this.selectMode ? 8 : 16
      return base + this.level * 16
    },
  },
  methods: {
    isExpanded(path) {
      if ((this.forceExpandedPaths || []).includes(path)) return true
      return Boolean(this.expandedPaths[path])
    },
    rowClasses(node) {
      return {
        active: !this.selectMode && this.selectedPath === node.path,
        'multi-selected': !this.selectMode && Boolean(this.selectedPathsMap[node.path]),
        'locate-flash': this.locatePath && this.locatePath === node.path,
        'drag-target-folder': this.isDropTarget(node),
        'dragging-item': this.isDraggingNode(node),
      }
    },
    isDraggable(node) {
      return this.dragEnabled && !this.selectMode && !this.isEditingNode(node) && !node.isVirtual
    },
    isDraggingNode(node) {
      return (this.draggingPaths || []).includes(node.path)
    },
    isDropTarget(node) {
      if (!this.dropTargetPath) return false
      if (node.dir) return this.dropTargetPath === node.path
      if (this.rootDir && this.isRootLevelFile(node)) return this.dropTargetPath === '__root__'
      return false
    },
    isRootLevelFile(node) {
      if (!node || node.dir || !node.path || !this.rootDir) return false
      const parent = node.path.slice(0, node.path.lastIndexOf('/'))
      return parent === this.rootDir
    },
    toggleFolder(node) {
      this.$emit('toggle-folder', node.path)
    },
    checkState(node) {
      return getNodeCheckState(node, this.selectedPathsMap)
    },
    onRowClick(node, event) {
      if (this.editingPath) return
      if (this.selectMode) {
        const state = this.checkState(node)
        const select = !state.checked || state.indeterminate
        this.$emit('toggle-selection', { node, select })
        return
      }
      if (node.dir) {
        this.toggleFolder(node)
      } else {
        this.$emit('select-file', { node, event })
      }
    },
    onCheckboxChange(node, event) {
      this.$emit('toggle-selection', { node, select: event.target.checked })
    },
    highlightParts(name) {
      return splitHighlight(name, this.searchQuery)
    },
    sanitizeTestId(path) {
      return String(path).replace(/[^a-zA-Z0-9_-]/g, '_')
    },
    onContextMenu(node, event) {
      if (!this.showMoreActions || this.selectMode) return
      this.$emit('context-menu', { node, event })
    },
    onMoreAction(node, event) {
      this.$emit('more-action', { node, event })
    },
    isEditingNode(node) {
      return Boolean(this.editingPath && node && node.path === this.editingPath)
    },
    onDragStart(node, event) {
      if (!this.isDraggable(node)) {
        event.preventDefault()
        return
      }
      this.$emit('drag-start', { node, event })
    },
    onDragEnd(event) {
      this.$emit('drag-end', { event })
    },
    onDragEnterTarget(node, event) {
      if (!this.canReceiveDrop(node)) return
      this.$emit('drag-enter-target', { node, event })
    },
    onDragLeaveTarget(node, event) {
      if (!this.canReceiveDrop(node)) return
      this.$emit('drag-leave-target', { node, event })
    },
    onDragOverTarget(node, event) {
      if (!this.canReceiveDrop(node)) return
      this.$emit('drag-over-target', { node, event })
    },
    onDropTarget(node, event) {
      if (!this.canReceiveDrop(node)) return
      this.$emit('drop-target', { node, event })
    },
    onPointerDragStart(node, event) {
      if (!this.isDraggable(node)) return
      const target = event.target
      if (target && typeof target.closest === 'function') {
        if (target.closest('button, input, textarea, a, [contenteditable="true"]')) return
      }
      this.$emit('pointer-drag-start', { node, event })
    },
    onPointerDragEnterTarget(node, event) {
      if (!this.canReceiveDrop(node)) return
      this.$emit('pointer-drag-enter-target', { node, event })
    },
    canReceiveDrop(node) {
      if (!this.dragEnabled || this.selectMode) return false
      if (node.dir) return true
      return this.isRootLevelFile(node)
    },
  },
}
</script>

<style scoped>
.tree-list {
  list-style: none;
  margin: 0;
  padding: 0;
}

.tree-list.nested {
  padding: 0;
}

.tree-item {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 6px 16px 6px 0;
  cursor: pointer;
  font-size: 13px;
  position: relative;
}

.tree-item:hover {
  background: #f0f0f3;
}

.tree-item.active {
  background: #dbeafe;
}

.tree-item.active .file-name {
  font-weight: 600;
  color: #1d4ed8;
}

.tree-item.multi-selected {
  background: #e8f0ff;
}

.tree-item.locate-flash {
  animation: locate-pulse 0.8s ease 2;
}

@keyframes locate-pulse {
  0%, 100% { background: transparent; }
  50% { background: #fef08a; }
}

.expand-btn {
  width: 16px;
  height: 16px;
  border: none;
  background: transparent;
  padding: 0;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #71717a;
  flex-shrink: 0;
}

.expand-btn svg {
  transition: transform 0.15s ease;
}

.expand-btn svg.expanded {
  transform: rotate(90deg);
}

.expand-placeholder {
  width: 16px;
  flex-shrink: 0;
}

.file-name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: #333;
}

.file-name .highlight {
  background: #fef08a;
  color: #18181b;
  border-radius: 2px;
}

.more-btn {
  width: 16px;
  height: 16px;
  border: none;
  border-radius: 4px;
  background: transparent;
  color: #71717a;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 0;
  flex-shrink: 0;
  opacity: 0;
  transition: opacity 0.15s ease;
}

.tree-item:hover .more-btn {
  opacity: 1;
}

.more-btn:hover {
  background: #e4e4e7;
  color: #18181b;
}

.tree-item.drag-target-folder {
  border-radius: 8px;
  border: 1px solid #a9bff7;
  background: #eef3fd;
  position: relative;
  z-index: 1;
  transition: all 0.2s ease;
}

.tree-item.dragging-item {
  opacity: 0.5;
  transform: scale(0.98);
  pointer-events: none;
}
</style>
