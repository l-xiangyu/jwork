<template>
  <div class="recycle-page">
    <div class="page-toolbar">
      <div>
        <h2>回收站</h2>
        <p>已删除的项目与文件可在此恢复或永久删除。</p>
        <p class="page-hint">说明：删除整个项目时，回收站只显示一条「项目」，项目内的文件不会单独列出；点「恢复」会把项目及其文件、消息一并还原。仅当项目仍在、单独删除某个文件时，才会在「文件」中看到该项。</p>
      </div>
      <div class="toolbar-actions">
        <button v-if="selectedIds.length" class="btn-batch-restore" @click="batchRestore">批量恢复 ({{ selectedIds.length }})</button>
        <button class="btn-empty" @click="emptyBin" :disabled="!filteredItems.length">清空回收站</button>
      </div>
    </div>

    <div class="tab-bar">
      <button v-for="t in tabs" :key="t.key" :class="{ active: activeTab === t.key }" @click="activeTab = t.key">
        {{ t.label }} <span class="tab-count">{{ tabCounts[t.key] || 0 }}</span>
      </button>
    </div>

    <div class="search-bar" v-if="items.length > 5">
      <input v-model="searchQuery" placeholder="搜索已删除项目或文件..." />
    </div>

    <div class="recycle-list" v-if="filteredItems.length">
      <div v-for="item in pagedItems" :key="(item.type || 'file') + '-' + (item.id || item.name)" class="recycle-item" :class="{ selected: selectedIds.includes(itemKey(item)) }">
        <input type="checkbox" :checked="selectedIds.includes(itemKey(item))" @change="toggleSelect(item)" class="item-check" />
        <span class="item-type-badge" :class="getTypeClass(item)">{{ getTypeLabel(item) }}</span>
        <div class="item-body">
          <div class="item-name">{{ item.name || item.title || '未命名' }}</div>
          <div class="item-meta">
            <span>删除于 {{ item.deletedAt || item.deleted_time || '-' }}</span>
            <span v-if="getType(item) === 'project'" class="item-hint">· 内含文件与消息将随项目一并恢复</span>
            <span v-if="getType(item) === 'file' && item.projectName" class="item-hint">· 来自项目：{{ item.projectName }}</span>
          </div>
        </div>
        <div class="item-actions">
          <button class="btn-restore" @click="restore(item)">恢复</button>
          <button class="btn-delete" @click="permanentDelete(item)">永久删除</button>
        </div>
      </div>
    </div>
    <div v-else class="empty-state">
      <p>回收站为空</p>
    </div>

    <div v-if="hasMore" class="load-more" @click="page++">加载更多...</div>
  </div>
</template>

<script>
const TYPE_MAP = { project: '项目', file: '文件' }

export default {
  name: 'RecyclePage',
  props: { items: { type: Array, default: () => [] } },
  data() {
    return {
      searchQuery: '',
      activeTab: 'all',
      selectedIds: [],
      page: 1,
      pageSize: 15,
      tabs: [
        { key: 'all', label: '全部' },
        { key: 'project', label: '项目' },
        { key: 'file', label: '文件' }
      ]
    }
  },
  computed: {
    tabCounts() {
      const counts = { all: this.items.length }
      for (const t of this.tabs) if (t.key !== 'all') counts[t.key] = this.items.filter(i => this.getType(i) === t.key).length
      return counts
    },
    filteredItems() {
      let list = this.items
      if (this.activeTab !== 'all') list = list.filter(i => this.getType(i) === this.activeTab)
      const q = this.searchQuery.trim().toLowerCase()
      if (q) list = list.filter(i => (i.name || '').toLowerCase().includes(q) || (i.title || '').toLowerCase().includes(q))
      return list
    },
    pagedItems() { return this.filteredItems.slice(0, this.page * this.pageSize) },
    hasMore() { return this.pagedItems.length < this.filteredItems.length }
  },
  methods: {
    itemKey(item) { return (item.type || 'file') + ':' + (item.id || item.name) },
    getType(item) { return item.type || item.resourceType || item.category || 'file' },
    getTypeLabel(item) { return TYPE_MAP[this.getType(item)] || '文件' },
    getTypeClass(item) { return 'type-' + this.getType(item) },
    toggleSelect(item) {
      const id = this.itemKey(item)
      const i = this.selectedIds.indexOf(id)
      if (i >= 0) this.selectedIds.splice(i, 1)
      else this.selectedIds.push(id)
    },
    restore(item) { this.$emit('restore', item) },
    permanentDelete(item) {
      this.$confirm('永久删除 "' + (item.name || item.title || '此项') + '" 后无法恢复，确定？', '确认', { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' })
        .then(() => this.$emit('permanent-delete', item)).catch(() => {})
    },
    batchRestore() {
      const items = this.items.filter(i => this.selectedIds.includes(this.itemKey(i)))
      this.$emit('batch-restore', items)
      this.selectedIds = []
    },
    emptyBin() {
      this.$confirm('确定清空回收站中的所有项目？此操作不可恢复。', '确认', { type: 'warning' })
        .then(() => { this.$emit('empty-bin'); this.selectedIds = [] }).catch(() => {})
    }
  }
}
</script>

<style scoped>
.recycle-page { height:100%; overflow-y:auto; padding:24px 32px; }
.page-toolbar { display:flex; justify-content:space-between; align-items:flex-start; margin-bottom:20px; flex-wrap:wrap; gap:12px; }
.page-toolbar h2 { font-size:22px; font-weight:700; color:#1a1a2e; margin:0 0 4px; }
.page-toolbar p { color:#888; font-size:13px; margin:0; }
.page-hint { margin-top:8px !important; max-width:640px; line-height:1.5; color:#666 !important; }
.item-hint { color:#7c5cfc; }
.toolbar-actions { display:flex; gap:8px; }
.btn-batch-restore { padding:8px 16px; background:#10b981; color:#fff; border:none; border-radius:8px; cursor:pointer; font-size:13px; }
.btn-empty { padding:8px 16px; background:#fff; color:#ef4444; border:1px solid #ef4444; border-radius:8px; cursor:pointer; font-size:13px; }
.btn-empty:disabled { opacity:.3; cursor:not-allowed; }
.tab-bar { display:inline-flex; background:#f0f0f3; border-radius:10px; padding:4px; margin-bottom:16px; gap:2px; }
.tab-bar button { display:flex; align-items:center; gap:6px; padding:8px 20px; border:none; border-radius:8px; background:transparent; font-size:13px; color:#666; cursor:pointer; }
.tab-bar button.active { background:#fff; color:#1a1a2e; font-weight:500; box-shadow:0 1px 3px rgba(0,0,0,.06); }
.tab-count { font-size:11px; background:#e0e0e0; padding:1px 6px; border-radius:10px; }
.tab-bar button.active .tab-count { background:#7c5cfc; color:#fff; }
.search-bar { margin-bottom:14px; }
.search-bar input { width:100%; padding:10px 16px; border:1px solid #e0e0e0; border-radius:10px; font-size:14px; outline:none; box-sizing:border-box; }
.search-bar input:focus { border-color:#7c5cfc; }
.recycle-list { display:flex; flex-direction:column; gap:6px; }
.recycle-item { display:flex; align-items:center; gap:12px; padding:12px 16px; border:1px solid #e8e8ec; border-radius:10px; transition:all .15s; }
.recycle-item:hover { border-color:#d0d0d8; }
.recycle-item.selected { border-color:#7c5cfc; background:#f8f7ff; }
.item-check { width:18px; height:18px; cursor:pointer; accent-color:#7c5cfc; }
.item-type-badge { font-size:11px; padding:3px 8px; border-radius:4px; font-weight:500; flex-shrink:0; }
.item-type-badge.type-project { background:#dbeafe; color:#2563eb; }
.item-type-badge.type-file { background:#fef3c7; color:#d97706; }
.item-body { flex:1; min-width:0; }
.item-name { font-size:14px; font-weight:500; color:#1a1a2e; }
.item-meta { font-size:12px; color:#999; margin-top:2px; display:flex; gap:6px; flex-wrap:wrap; }
.item-actions { display:flex; gap:6px; flex-shrink:0; }
.btn-restore { padding:6px 14px; border:1px solid #10b981; color:#10b981; border-radius:6px; background:#fff; cursor:pointer; font-size:12px; }
.btn-restore:hover { background:#dcfce7; }
.btn-delete { padding:6px 14px; border:1px solid #ef4444; color:#ef4444; border-radius:6px; background:#fff; cursor:pointer; font-size:12px; }
.btn-delete:hover { background:#fee2e2; }
.empty-state { text-align:center; padding:60px 20px; color:#ccc; }
.load-more { text-align:center; padding:20px; color:#7c5cfc; cursor:pointer; font-size:13px; }
</style>
