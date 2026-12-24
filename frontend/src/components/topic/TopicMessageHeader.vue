<template>
  <div class="message-header" data-testid="message-header">
    <!-- 折叠按钮：详情面板可见时显示（折叠对话列，非关闭预览） -->
    <button
      v-if="detailPanelVisible"
      class="header-btn header-btn-close"
      data-testid="collapse-conversation-btn"
      :title="isConversationPanelCollapsed ? '展开对话' : '折叠对话'"
      @click="$emit('toggle-conversation')"
    >
      <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor"
           stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
        <rect width="18" height="18" x="3" y="3" rx="2" />
        <path d="M9 3v18" />
        <path d="m16 15-3-3 3-3" />
      </svg>
    </button>

    <!-- 话题信息：状态图标 + 名称 + 内联编辑 -->
    <div class="header-topic-info" data-testid="topic-name-area">
      <topic-status-icon
        :status="topicStatus"
        :size="14"
      />

      <!-- 内联编辑模式 -->
      <inline-rename-input
        v-if="editing"
        class="header-topic-rename"
        :value="editValue"
        :disabled="renameLoading"
        @input="editValue = $event"
        @submit="submitRename"
        @cancel="cancelRename"
      />

      <!-- 正常显示模式 -->
      <span
        v-else
        class="header-topic-name"
        data-testid="topic-name"
        :title="'点击重命名: ' + topicName"
        @click="startRename"
      >
        {{ topicName || '未命名话题' }}
      </span>
    </div>

    <!-- spacer -->
    <div class="header-spacer" />

    <!-- 操作按钮 -->
    <div class="header-actions">
      <!-- 更多菜单 -->
      <div class="header-more-wrapper" data-testid="more-menu-wrapper">
        <button
          class="header-btn"
          data-testid="more-menu-btn"
          title="更多操作"
          @click="menuOpen = !menuOpen"
        >
          <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor"
               stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <circle cx="12" cy="5" r="1" />
            <circle cx="12" cy="12" r="1" />
            <circle cx="12" cy="19" r="1" />
          </svg>
        </button>

        <!-- 下拉菜单 -->
        <div v-if="menuOpen" class="header-more-dropdown" data-testid="more-menu-dropdown">
          <button
            class="dropdown-item"
            data-testid="menu-rename"
            @click="startRenameFromMenu"
          >
            重命名
          </button>
          <button
            class="dropdown-item"
            data-testid="menu-ai-rename"
            @click="onMenuAction('ai-rename')"
          >
            AI 自动重命名
          </button>
        </div>
      </div>
    </div>

    <!-- 点击外部关闭菜单 -->
    <div v-if="menuOpen" class="menu-backdrop" @click="menuOpen = false" />
  </div>
</template>

<script>
/**
 * 话题对话页 — 消息面板头部
 * 1:1 对齐原版 MessageHeader/index.tsx
 *
 * 展开态展示：
 *   左侧：折叠按钮（详情面板可见时）+ 状态图标 + 话题名称（可点击重命名）
 *   右侧：新建话题 + 话题历史 + 分享 + 更多菜单（重命名/AI重命名/删除）
 */
import TopicStatusIcon from './TopicStatusIcon.vue'
import InlineRenameInput from '@/components/project/InlineRenameInput.vue'

export default {
  name: 'TopicMessageHeader',
  components: { TopicStatusIcon, InlineRenameInput },
  props: {
    /** 话题名称 */
    topicName: { type: String, default: '未命名话题' },
    /** 话题状态：waiting / running / waiting_for_user / finished / suspended / error */
    topicStatus: { type: String, default: 'waiting' },
    /** 详情面板是否可见（控制折叠按钮显示） */
    detailPanelVisible: { type: Boolean, default: false },
    /** 对话列是否已折叠（详情可见时） */
    isConversationPanelCollapsed: { type: Boolean, default: false },
    /** 话题历史面板是否打开 */
    historyPanelOpen: { type: Boolean, default: false },
    /** 分享按钮是否禁用 */
    shareDisabled: { type: Boolean, default: true },
    /** 删除按钮是否禁用（不能删最后一个话题） */
    deleteDisabled: { type: Boolean, default: false },
    /** 是否允许重命名 */
    allowRename: { type: Boolean, default: true },
    /** 重命名请求进行中 */
    renameLoading: { type: Boolean, default: false },
  },
  emits: [
    'toggle-conversation',
    'toggle-history',
    'share',
    'rename',
    'ai-rename',
    'delete',
  ],
  data() {
    return {
      editing: false,
      editValue: '',
      menuOpen: false,
    }
  },
  methods: {
    /* ===== 内联重命名 ===== */
    startRename() {
      if (!this.allowRename || this.renameLoading) return
      this.editValue = this.topicName
      this.editing = true
    },
    submitRename() {
      const val = (this.editValue || '').trim()
      if (!val) {
        this.editing = false
        return
      }
      if (val !== this.topicName) {
        this.$emit('rename', val)
      }
      this.editing = false
    },
    cancelRename() {
      this.editing = false
    },
    startRenameFromMenu() {
      this.menuOpen = false
      this.startRename()
    },

    /* ===== 更多菜单 ===== */
    onMenuAction(action) {
      this.menuOpen = false
      if (action === 'delete') {
        this.$emit('delete')
      } else if (action === 'ai-rename') {
        this.$emit('ai-rename')
      }
    },
  },
}
</script>

<style scoped>
.message-header {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 8px 12px;
  min-height: 40px;
  border-bottom: 1px solid var(--color-border, #e5e7eb);
  background: var(--color-bg, #ffffff);
  flex-shrink: 0;
  position: relative;
}

/* ===== 按钮通用 ===== */
.header-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  padding: 0;
  border: none;
  border-radius: 6px;
  background: transparent;
  color: var(--text-secondary, #6b7280);
  cursor: pointer;
  transition: background 0.15s, color 0.15s;
  flex-shrink: 0;
}
.header-btn:hover {
  background: var(--color-bg-hover, #f3f4f6);
  color: var(--text-primary, #111827);
}
.header-btn.active {
  background: var(--color-bg-active, #e5e7eb);
  color: var(--color-primary, #3b82f6);
}
.header-btn.disabled {
  opacity: 0.35;
  pointer-events: none;
}
.header-btn-close {
  color: var(--text-tertiary, #9ca3af);
}

/* ===== 话题信息区 ===== */
.header-topic-info {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
  flex: 1;
}

/* 话题名称（可点击） */
.header-topic-name {
  font-size: 13px;
  font-weight: 600;
  color: var(--text-primary, #111827);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  cursor: pointer;
  padding: 2px 4px;
  border-radius: 4px;
  transition: background 0.15s;
}
.header-topic-name:hover {
  background: var(--color-bg-hover, #f3f4f6);
}

/* 内联编辑 */
.header-topic-rename {
  flex: 1;
  min-width: 0;
  max-width: 320px;
}

.header-topic-input {
  font-size: 13px;
  font-weight: 600;
  color: var(--text-primary, #111827);
  border: 1px solid var(--color-primary, #3b82f6);
  border-radius: 4px;
  padding: 2px 6px;
  outline: none;
  width: 100%;
  max-width: 280px;
  background: #fff;
}

/* ===== 操作按钮区 ===== */
.header-spacer {
  flex: 1;
  min-width: 8px;
}
.header-actions {
  display: flex;
  align-items: center;
  gap: 2px;
  flex-shrink: 0;
}

/* ===== 更多菜单 ===== */
.header-more-wrapper {
  position: relative;
}
.header-more-dropdown {
  position: absolute;
  top: 100%;
  right: 0;
  margin-top: 4px;
  min-width: 160px;
  background: #fff;
  border: 1px solid var(--color-border, #e5e7eb);
  border-radius: 8px;
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.08);
  z-index: 30;
  padding: 4px;
  animation: dropdownIn 0.12s ease;
}
.dropdown-item {
  display: block;
  width: 100%;
  padding: 6px 10px;
  border: none;
  border-radius: 4px;
  background: transparent;
  color: var(--text-primary, #111827);
  font-size: 13px;
  text-align: left;
  cursor: pointer;
  transition: background 0.1s;
}
.dropdown-item:hover {
  background: var(--color-bg-hover, #f3f4f6);
}
.dropdown-item:disabled {
  opacity: 0.35;
  pointer-events: none;
}
.dropdown-item--danger {
  color: var(--color-danger, #ef4444);
}
.dropdown-item--danger:hover {
  background: #fef2f2;
}
.dropdown-separator {
  height: 1px;
  background: var(--color-border, #e5e7eb);
  margin: 4px 0;
}

/* 菜单遮罩（点击外部关闭） */
.menu-backdrop {
  position: fixed;
  inset: 0;
  z-index: 29;
}

@keyframes dropdownIn {
  from { opacity: 0; transform: translateY(-4px); }
  to   { opacity: 1; transform: translateY(0); }
}
</style>
