<template>
  <div class="file-tree-detail-viewer" data-testid="file-tree-detail-viewer">
    <div v-if="!tree.length" class="viewer-empty" data-testid="file-tree-empty">
      暂无目录数据
    </div>
    <div v-else class="tree-table">
      <div class="tree-header">
        <div class="col-name">名称</div>
        <div class="col-time">修改时间</div>
        <div class="col-size">大小</div>
      </div>
      <div class="tree-body">
        <file-tree-detail-row
          v-for="node in tree"
          :key="node.relative_file_path"
          :node="node"
          :level="0"
          :expanded-paths="expandedPaths"
          @toggle="toggleExpand"
        />
      </div>
      <div v-if="summaryText" class="tree-summary" data-testid="file-tree-summary">
        {{ summaryText }}
      </div>
    </div>
  </div>
</template>

<script>
import FileTreeDetailRow from './FileTreeDetailRow.vue'

export default {
  name: 'FileTreeDetailViewer',
  components: { FileTreeDetailRow },
  props: {
    data: { type: Object, default: () => ({ tree: [] }) },
  },
  data() {
    return {
      expandedPaths: [],
    }
  },
  computed: {
    tree() {
      return (this.data && this.data.tree) || []
    },
    summaryText() {
      if (!this.data) return ''
      const files = this.data.total_files
      const dirs = this.data.total_dirs
      if (files == null && dirs == null) return ''
      return `共 ${dirs || 0} 个文件夹，${files || 0} 个文件`
    },
  },
  watch: {
    tree: {
      immediate: true,
      handler(nodes) {
        this.expandedPaths = this.collectDirectoryPaths(nodes)
      },
    },
  },
  methods: {
    collectDirectoryPaths(nodes, paths = []) {
      if (!Array.isArray(nodes)) return paths
      for (const node of nodes) {
        if (node.is_directory && node.children && node.children.length) {
          paths.push(node.relative_file_path)
          this.collectDirectoryPaths(node.children, paths)
        }
      }
      return paths
    },
    toggleExpand(path) {
      if (this.expandedPaths.includes(path)) {
        this.expandedPaths = this.expandedPaths.filter((p) => p !== path)
      } else {
        this.expandedPaths = [...this.expandedPaths, path]
      }
    },
  },
}
</script>

<style scoped>
.file-tree-detail-viewer {
  height: 100%;
  overflow: auto;
  background: #fff;
}
.tree-table {
  min-width: 100%;
}
.tree-header {
  display: grid;
  grid-template-columns: 1fr 160px 100px;
  gap: 8px;
  padding: 10px 16px;
  border-bottom: 1px solid #e5e7eb;
  background: #f9fafb;
  font-size: 12px;
  font-weight: 600;
  color: #6b7280;
  position: sticky;
  top: 0;
  z-index: 1;
}
.tree-body {
  padding: 4px 0;
}
.tree-summary {
  padding: 10px 16px;
  font-size: 12px;
  color: #9ca3af;
  border-top: 1px solid #f3f4f6;
}
.viewer-empty {
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #9ca3af;
  font-size: 13px;
}
</style>
