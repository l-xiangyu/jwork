<template>
  <div class="topic-mode-toggle" data-testid="topic-mode-toggle">
    <button
      type="button"
      class="mode-trigger"
      :class="{ disabled: !allowChangeMode }"
      :disabled="false"
      data-testid="mode-toggle-button"
      @click="onTriggerClick"
    >
      <span class="mode-avatar" :style="{ background: currentMode.color }">
        {{ currentMode.avatar }}
      </span>
      <span class="mode-name">{{ currentMode.name }}</span>
      <svg class="mode-chevron" viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2">
        <path d="M7 15l5-5 5 5"/>
      </svg>
    </button>

    <div v-if="open" class="mode-dropdown" data-testid="mode-dropdown">
      <div class="mode-dropdown-title">选择 AI 员工</div>
      <input
        v-model="searchKeyword"
        type="text"
        class="mode-search"
        placeholder="搜索员工…"
        data-testid="mode-search-input"
      />
      <div class="mode-list">
        <button
          v-for="mode in filteredModes"
          :key="mode.code"
          type="button"
          class="mode-item"
          :class="{ selected: mode.code === value }"
          data-testid="mode-option"
          @click="onSelectMode(mode)"
        >
          <span class="mode-item-avatar" :style="{ background: mode.color }">{{ mode.avatar }}</span>
          <span class="mode-item-name">{{ mode.name }}</span>
          <span v-if="mode.code === value" class="mode-check">✓</span>
        </button>
        <div v-if="!filteredModes.length" class="mode-empty">无匹配员工</div>
      </div>
    </div>

  </div>
</template>

<script>
import { getHiredEmployees } from '@/api/agent'
import { getTopicModeByCode } from '@/constants/topicComposer'
import { toAgentDisplayOption } from '@/utils/employeeDisplay'

export default {
  name: 'TopicModeToggle',
  props: {
    value: { type: String, default: '' },
    allowChangeMode: { type: Boolean, default: true },
    agents: { type: Array, default: () => [] },
  },
  data() {
    return {
      open: false,
      searchKeyword: '',
      loadedAgents: [],
    }
  },
  computed: {
    modeAgents() {
      return this.agents.length ? this.agents : this.loadedAgents
    },
    currentMode() {
      return getTopicModeByCode(this.value, this.modeAgents)
    },
    filteredModes() {
      const kw = this.searchKeyword.trim().toLowerCase()
      if (!kw) return this.modeAgents
      return this.modeAgents.filter((m) => m.name.toLowerCase().includes(kw))
    },
  },
  mounted() {
    document.addEventListener('click', this.onDocumentClick)
    if (!this.agents.length) {
      this.loadAgents()
    }
  },
  beforeDestroy() {
    document.removeEventListener('click', this.onDocumentClick)
  },
  methods: {
    async loadAgents() {
      try {
        // 与「我的员工 → 我雇佣的」同一份
        const list = await getHiredEmployees()
        this.loadedAgents = (list || []).map((item) => toAgentDisplayOption({
          code: item.code,
          name: item.name,
          desc: item.desc,
          status: item.status,
        }))
        this.ensureValueInList()
      } catch (e) {
        this.loadedAgents = []
      }
    },
    /** 当前 value 不在雇佣列表时，回落到列表第一项（不写死 code） */
    ensureValueInList() {
      const agents = this.modeAgents
      if (!agents.length) return
      const codes = agents.map((m) => m.code).filter(Boolean)
      if (!codes.length) return
      if (!this.value || codes.indexOf(this.value) < 0) {
        this.$emit('input', codes[0])
        this.$emit('change', codes[0])
      }
    },
    onDocumentClick(e) {
      if (!this.$el.contains(e.target)) {
        this.open = false
      }
    },
    onTriggerClick() {
      this.open = !this.open
      this.confirmVisible = false
    },
    onSelectMode(mode) {
      if (mode.code === this.value) {
        this.open = false
        return
      }
      this.$emit('input', mode.code)
      this.$emit('change', mode.code)
      this.open = false
    },
  },
  watch: {
    agents: {
      deep: true,
      handler() {
        this.ensureValueInList()
      },
    },
  },
}
</script>

<style scoped>
.topic-mode-toggle {
  position: relative;
  flex-shrink: 0;
}
.mode-trigger {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 24px;
  padding: 4px 6px;
  border: none;
  border-radius: 6px;
  background: transparent;
  cursor: pointer;
  transition: background 0.15s;
}
.mode-trigger:hover { background: rgba(0,0,0,0.04); }
.mode-trigger.disabled { opacity: 0.85; }
.mode-avatar {
  width: 16px;
  height: 16px;
  border-radius: 4px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 10px;
  font-weight: 600;
  color: #fff;
  flex-shrink: 0;
}
.mode-name {
  font-size: 12px;
  font-weight: 500;
  color: var(--text-primary, #111);
  max-width: 120px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.mode-chevron { color: var(--text-secondary, #6b7280); flex-shrink: 0; }
.mode-dropdown {
  position: absolute;
  bottom: calc(100% + 8px);
  left: 0;
  z-index: 400;
  width: 280px;
  padding: 10px;
  border-radius: 10px;
  border: 1px solid var(--border-color, #e5e7eb);
  background: #fff;
  box-shadow: 0 8px 24px rgba(0,0,0,0.12);
}
.mode-dropdown-title {
  font-size: 14px;
  font-weight: 600;
  margin-bottom: 8px;
}
.mode-search {
  width: 100%;
  height: 32px;
  padding: 0 10px;
  border: 1px solid var(--border-color, #e5e7eb);
  border-radius: 6px;
  font-size: 13px;
  margin-bottom: 8px;
  box-sizing: border-box;
}
.mode-list {
  max-height: 240px;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.mode-item {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  padding: 8px;
  border: none;
  border-radius: 6px;
  background: transparent;
  cursor: pointer;
  text-align: left;
}
.mode-item:hover { background: #f5f5f7; }
.mode-item.selected { background: #f0f0ff; }
.mode-item-avatar {
  width: 28px;
  height: 28px;
  border-radius: 6px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  font-weight: 600;
  color: #fff;
  flex-shrink: 0;
}
.mode-item-name { font-size: 13px; flex: 1; }
.mode-check { color: #7c5cfc; font-size: 12px; }
.mode-empty { padding: 16px; text-align: center; font-size: 13px; color: #9ca3af; }
.mode-confirm {
  position: absolute;
  bottom: calc(100% + 8px);
  left: 0;
  z-index: 51;
  width: 200px;
  padding: 12px;
  border-radius: 8px;
  border: 1px solid var(--border-color, #e5e7eb);
  background: #fff;
  box-shadow: 0 8px 24px rgba(0,0,0,0.12);
}
.mode-confirm-text { font-size: 12px; line-height: 1.5; margin: 0 0 10px; }
.mode-confirm-btn {
  width: 100%;
  padding: 6px 10px;
  border: none;
  border-radius: 6px;
  background: #111;
  color: #fff;
  font-size: 12px;
  cursor: pointer;
  margin-bottom: 6px;
}
.mode-confirm-cancel {
  width: 100%;
  padding: 4px;
  border: none;
  background: transparent;
  color: #6b7280;
  font-size: 12px;
  cursor: pointer;
}
</style>
