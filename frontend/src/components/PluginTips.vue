<template>
  <!-- 1:1 对齐原版 PluginTips.tsx -->
  <button type="button" class="plugin-tips" data-testid="plugin-tips-connect" @click="$emit('connect')">
    <div class="plugin-tips-main">
      <svg class="plugin-icon" viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2">
        <path d="M12 22v-5"/><path d="M9 8V2"/><path d="M15 8V2"/><path d="M18 8v5a4 4 0 0 1-4 4h-4a4 4 0 0 1-4-4V8Z"/>
      </svg>
      <span class="plugin-text">连接工具</span>
    </div>
    <div v-if="displayIcons.length" class="plugin-icon-group">
      <div
        v-for="tool in displayIcons"
        :key="tool.id"
        class="plugin-tool-icon"
        :title="tool.name"
      >
        <img v-if="tool.icon" :src="tool.icon" :alt="tool.name" draggable="false" />
        <span v-else class="plugin-tool-fallback">{{ (tool.name || 'T').charAt(0) }}</span>
      </div>
    </div>
    <svg class="plugin-arrow" viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2">
      <path d="M9 18l6-6-6-6"/>
    </svg>
  </button>
</template>

<script>
const MAX_DISPLAY_ICONS = 5

/** 官方工具占位图标 — 对齐原版 OfficialStrategy MCP 列表展示 */
const DEFAULT_TOOL_ICONS = [
  { id: 'search', name: '搜索', icon: '' },
  { id: 'browser', name: '浏览器', icon: '' },
  { id: 'file', name: '文件', icon: '' },
  { id: 'code', name: '代码', icon: '' },
  { id: 'data', name: '数据', icon: '' },
]

export default {
  name: 'PluginTips',
  props: {
    tools: { type: Array, default: () => [] },
  },
  computed: {
    displayIcons() {
      const withIcon = (this.tools || []).filter(t => t && (t.icon || t.name))
      const source = withIcon.length ? withIcon : DEFAULT_TOOL_ICONS
      return source.slice(0, MAX_DISPLAY_ICONS)
    },
  },
}
</script>

<style scoped>
.plugin-tips {
  display: flex;
  width: 100%;
  align-items: center;
  gap: 12px;
  padding: 4px;
  border: none;
  border-radius: 8px;
  background: transparent;
  cursor: pointer;
  text-align: left;
  transition: background 0.15s;
}
.plugin-tips:hover {
  background: rgba(0, 0, 0, 0.04);
}
.plugin-tips-main {
  display: flex;
  flex: 1;
  align-items: center;
  gap: 8px;
  min-width: 0;
}
.plugin-icon {
  flex-shrink: 0;
  color: #1a1a1a;
}
.plugin-text {
  font-size: 14px;
  font-weight: 500;
  line-height: 20px;
  color: #1a1a1a;
}
.plugin-icon-group {
  display: flex;
  align-items: center;
  padding-right: 6px;
}
.plugin-tool-icon {
  display: flex;
  width: 24px;
  height: 24px;
  margin-right: -6px;
  align-items: center;
  justify-content: center;
  border: 1px solid #e5e5ea;
  border-radius: 50%;
  background: #fff;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.06);
  overflow: hidden;
  flex-shrink: 0;
}
.plugin-tool-icon img {
  width: 14px;
  height: 14px;
  object-fit: contain;
}
.plugin-tool-fallback {
  font-size: 10px;
  font-weight: 600;
  color: #666;
}
.plugin-arrow {
  flex-shrink: 0;
  color: #1a1a1a;
}
</style>
