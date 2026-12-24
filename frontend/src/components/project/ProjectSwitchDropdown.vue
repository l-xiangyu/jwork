<template>
  <div v-if="open" class="project-switch-dropdown" data-testid="project-switch-dropdown">
    <div class="dropdown-backdrop" data-testid="project-switch-backdrop" @click="$emit('close')" />
    <div class="dropdown-panel" data-testid="project-card-dropdown-content">
      <div class="dropdown-toolbar">
        <input
          v-model="searchQuery"
          type="search"
          class="search-input"
          placeholder="搜索项目…"
          data-testid="project-switch-search"
          @click.stop
        />
        <div class="filter-row">
          <button
            v-for="item in filterOptions"
            :key="item.value"
            type="button"
            class="filter-chip"
            :class="{ active: activeFilter === item.value }"
            :data-testid="'project-filter-' + item.value"
            @click.stop="activeFilter = item.value"
          >
            {{ item.label }}
          </button>
        </div>
      </div>

      <div class="dropdown-scroll" data-testid="project-card-dropdown-project-view">
        <div v-if="loading" class="dropdown-hint" data-testid="project-switch-loading">加载中…</div>
        <div v-else-if="!filteredProjects.length" class="dropdown-hint" data-testid="project-switch-empty">
          暂无项目
        </div>
        <button
          v-for="project in filteredProjects"
          :key="project.id"
          type="button"
          class="project-switch-item"
          :class="{ selected: project.id === selectedProjectId }"
          :data-testid="'project-switch-item-' + project.id"
          @click.stop="onSelect(project)"
        >
          <span class="item-name">{{ project.project_name }}</span>
          <project-pinned-badge v-if="project.is_pinned" />
          <project-collaboration-badge v-if="project.is_collaboration" />
        </button>
      </div>
    </div>
  </div>
</template>

<script>
import ProjectPinnedBadge from './ProjectPinnedBadge.vue'
import ProjectCollaborationBadge from './ProjectCollaborationBadge.vue'

export function filterProjectList(projects, query, filter) {
  const q = String(query || '').trim().toLowerCase()
  return (projects || []).filter((project) => {
    if (filter === 'pinned' && !project.is_pinned) return false
    if (filter === 'collaboration' && !project.is_collaboration) return false
    if (!q) return true
    return String(project.project_name || '').toLowerCase().includes(q)
  })
}

export default {
  name: 'ProjectSwitchDropdown',
  components: {
    ProjectPinnedBadge,
    ProjectCollaborationBadge,
  },
  props: {
    open: {
      type: Boolean,
      default: false,
    },
    projects: {
      type: Array,
      default: () => [],
    },
    selectedProjectId: {
      type: String,
      default: '',
    },
    loading: {
      type: Boolean,
      default: false,
    },
  },
  data() {
    return {
      searchQuery: '',
      activeFilter: 'all',
      filterOptions: [
        { value: 'all', label: '全部' },
        { value: 'pinned', label: '置顶' },
        { value: 'collaboration', label: '协作' },
      ],
    }
  },
  computed: {
    filteredProjects() {
      return filterProjectList(this.projects, this.searchQuery, this.activeFilter)
    },
  },
  watch: {
    open(value) {
      if (!value) {
        this.searchQuery = ''
        this.activeFilter = 'all'
      }
    },
  },
  methods: {
    onSelect(project) {
      this.$emit('select', project)
      this.$emit('close')
    },
  },
}
</script>

<style scoped>
.project-switch-dropdown {
  position: relative;
}

.dropdown-backdrop {
  position: fixed;
  inset: 0;
  z-index: 40;
}

.dropdown-panel {
  position: absolute;
  left: -1px;
  right: -1px;
  top: calc(100% + 4px);
  z-index: 50;
  display: flex;
  flex-direction: column;
  max-height: min(360px, calc(100vh - 5rem));
  border: 1px solid #e4e4e7;
  border-radius: 8px;
  background: #fff;
  box-shadow: 0 10px 30px rgba(0, 0, 0, 0.12);
  overflow: hidden;
}

.dropdown-toolbar {
  padding: 8px;
  border-bottom: 1px solid #f4f4f5;
}

.search-input {
  width: 100%;
  box-sizing: border-box;
  height: 32px;
  padding: 0 10px;
  border: 1px solid #e4e4e7;
  border-radius: 6px;
  font-size: 13px;
  outline: none;
}

.search-input:focus {
  border-color: #a1a1aa;
}

.filter-row {
  display: flex;
  gap: 6px;
  margin-top: 8px;
}

.filter-chip {
  height: 24px;
  padding: 0 8px;
  border: 1px solid #e4e4e7;
  border-radius: 999px;
  background: #fff;
  font-size: 12px;
  color: #52525b;
  cursor: pointer;
}

.filter-chip.active {
  border-color: #18181b;
  background: #f4f4f5;
  color: #18181b;
}

.dropdown-scroll {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 4px;
}

.dropdown-hint {
  padding: 8px;
  font-size: 13px;
  color: #71717a;
}

.project-switch-item {
  display: flex;
  align-items: center;
  gap: 6px;
  width: 100%;
  min-height: 32px;
  padding: 6px 8px;
  border: none;
  border-radius: 6px;
  background: transparent;
  text-align: left;
  cursor: pointer;
}

.project-switch-item:hover {
  background: #f4f4f5;
}

.project-switch-item.selected {
  background: #eef2ff;
}

.item-name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
  color: #18181b;
}
</style>
