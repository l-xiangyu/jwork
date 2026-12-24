<template>
  <div class="topic-sidebar" data-testid="topic-sidebar">
    <!-- ===== 只有一个可见 Tab：直接渲染内容，不显示 tab 栏 ===== -->
    <div v-if="visibleTabs.length === 1" class="sidebar-content single-tab">
      <slot :name="visibleTabs[0].key" />
    </div>

    <!-- ===== 无可见 Tab ===== -->
    <div v-else-if="visibleTabs.length === 0" class="sidebar-content single-tab">
      <div class="tab-empty">
        <p class="tab-empty-text">暂无可用面板</p>
      </div>
    </div>

    <!-- ===== 多个可见 Tab：左侧内容 + 右侧竖排图标按钮 ===== -->
    <div v-else class="sidebar-tabbed">
      <!-- 内容区 -->
      <div class="sidebar-content">
        <slot :name="activeTabKey" />
      </div>

    </div>
  </div>
</template>

<script>
/**
 * 话题/项目页左侧栏 — 选项卡切换
 * 1:1 对齐原版：
 *   - TopicPage/components/TopicSidebar.tsx
 *   - ProjectSider/index.tsx (SmoothTabs 切换逻辑)
 *
 * 四个选项卡：
 *   1. 项目文件 (Files) — 始终可见
 *   2. 任务 (Timer)    — 只读模式 (isReadOnly) 时隐藏
 *   3. 长期记忆 (Brain) — 始终可见
 *   4. 分享管理 (Gear)  — 始终可见
 *
 * 规则：
 *   - 只有一个可见选项卡时：不显示 tab 栏，内容直接占满
 *   - 多个可见选项卡时：左侧内容区 + 右侧竖排图标按钮
 */

/* ===== 内联 SVG 图标（避免额外依赖） ===== */
const ICON_FILES = '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M14.5 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7.5L14.5 2z"/><polyline points="14 2 14 8 20 8"/></svg>'
const ICON_TIMER = '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><line x1="10" x2="14" y1="2" y2="2"/><line x1="12" x2="15" y1="14" y2="11"/><circle cx="12" cy="14" r="8"/></svg>'
const ICON_BRAIN = '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 5a3 3 0 1 0-5.997.125 4 4 0 0 0-2.526 5.77 4 4 0 0 0 .556 6.588A4 4 0 1 0 12 18Z"/><path d="M12 5a3 3 0 1 1 5.997.125 4 4 0 0 1 2.526 5.77 4 4 0 0 1-.556 6.588A4 4 0 1 1 12 18Z"/><path d="M15 13a4.5 4.5 0 0 1-3-4 4.5 4.5 0 0 1-3 4"/><path d="M17.599 6.5a3 3 0 0 0 .399-1.375"/><path d="M6.003 5.125A3 3 0 0 0 6.401 6.5"/><path d="M3.477 10.896a4 4 0 0 1 .585-.396"/><path d="M19.938 10.5a4 4 0 0 1 .585.396"/><path d="M6 18a4 4 0 0 1-1.967-.516"/><path d="M19.967 17.484A4 4 0 0 1 18 18"/></svg>'
const ICON_SHARE_COG = '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="18" cy="5" r="3"/><circle cx="6" cy="12" r="3"/><circle cx="18" cy="19" r="3"/><line x1="8.59" y1="13.51" x2="15.42" y2="17.49"/><line x1="15.41" y1="6.51" x2="8.59" y2="10.49"/></svg>'

export default {
  name: 'TopicSidebar',
  props: {
    /** 话题 ID */
    topicId: { type: String, default: '' },
    /** 项目 ID */
    projectId: { type: String, default: '' },
    /** 工作区 ID */
    workspaceId: { type: String, default: '' },
    /** 只读模式（隐藏任务 tab） */
    isReadOnly: { type: Boolean, default: false },
  },
  data() {
    return {
      activeTabKey: 'topicFiles',
    }
  },
  computed: {
    /** 所有选项卡定义 */
    allTabs() {
      return [
        {
          key: 'topicFiles',
          title: '项目文件',
          iconSvg: ICON_FILES,
          visible: true,
        },
        {
          key: 'task',
          title: '任务',
          iconSvg: ICON_TIMER,
          visible: !this.isReadOnly,
        },
        {
          key: 'longMemory',
          title: '长期记忆',
          iconSvg: ICON_BRAIN,
          visible: true,
        },
        {
          key: 'share',
          title: '分享管理',
          iconSvg: ICON_SHARE_COG,
          visible: true,
        },
      ]
    },
    /** 过滤后的可见选项卡 */
    visibleTabs() {
      return this.allTabs.filter((t) => t.visible)
    },
  },
  watch: {
    visibleTabs(newTabs) {
      // 确保 activeTabKey 在可见列表中
      if (newTabs.length > 0 && !newTabs.find((t) => t.key === this.activeTabKey)) {
        this.activeTabKey = newTabs[0].key
      }
    },
  },
}
</script>

<style scoped>
.topic-sidebar {
  height: 100%;
  display: flex;
  flex-direction: column;
  min-height: 0;
  overflow: hidden;
}

/* ===== 单 tab 模式 ===== */
.sidebar-content.single-tab {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
}
.tab-empty {
  display: flex;
  align-items: center;
  justify-content: center;
  height: 100%;
  padding: 16px;
}
.tab-empty-text {
  margin: 0;
  font-size: 12px;
  color: #9ca3af;
}

/* ===== 多 tab 模式 ===== */
.sidebar-tabbed {
  display: flex;
  height: 100%;
  min-height: 0;
  overflow: hidden;
}

/* 内容区（左侧） */
.sidebar-content {
  flex: 1;
  min-width: 0;
  min-height: 0;
  overflow-y: auto;
}

/* 竖排 tab 按钮栏（右侧） */
.sidebar-tabs-bar {
  flex-shrink: 0;
  width: 36px;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  padding: 6px 4px;
  border-left: 1px solid var(--color-border, #e5e7eb);
  background: var(--color-bg-subtle, #f9fafb);
}

/* tab 按钮 */
.tab-btn {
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
}
.tab-btn:hover {
  background: var(--color-bg-hover, #f3f4f6);
  color: var(--text-primary, #111827);
}
.tab-btn.active {
  background: var(--color-bg-active, #e5e7eb);
  color: var(--color-primary, #3b82f6);
}

/* 图标容器 */
.tab-btn-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 16px;
  height: 16px;
}
</style>
