<template>
  <nav class="assistant-breadcrumb" data-testid="assistant-breadcrumb" aria-label="页面导航">
    <button
      type="button"
      class="breadcrumb-link"
      data-testid="assistant-breadcrumb-workspace"
      @click="$emit('workspace-home')"
    >
      <svg
        class="workspace-icon"
        viewBox="0 0 24 24"
        width="16"
        height="16"
        fill="none"
        stroke="currentColor"
        stroke-width="2"
        aria-hidden="true"
      >
        <path d="M12 2L2 7l10 5 10-5-10-5z" />
        <path d="M2 17l10 5 10-5" />
        <path d="M2 12l10 5 10-5" />
      </svg>
      <span class="breadcrumb-workspace-text">工作台</span>
    </button>
    <span class="breadcrumb-separator" aria-hidden="true">/</span>
    <span class="breadcrumb-current" data-testid="assistant-breadcrumb-current">AI 聊天</span>
  </nav>
</template>

<script>
/**
 * AI 助手对话页面包屑
 * 对齐原版 superMagic/pages/Assistant/components/Header/index.tsx
 */
export default {
  name: 'AssistantBreadcrumb',
}
</script>

<style scoped>
.assistant-breadcrumb {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 0 6px;
  min-height: 48px;
  flex-shrink: 0;
}

.breadcrumb-link {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 6px;
  border: none;
  background: transparent;
  color: var(--color-text-secondary, #666);
  font-size: 14px;
  font-weight: 400;
  line-height: 20px;
  cursor: pointer;
  border-radius: 6px;
  transition: background 0.15s ease;
}

.breadcrumb-link:hover {
  background: var(--color-bg-secondary, #f5f5f7);
  color: var(--color-text, #1a1a2e);
}

.workspace-icon {
  flex-shrink: 0;
  color: var(--color-text-secondary, #666);
}

.breadcrumb-workspace-text {
  text-overflow: ellipsis;
  overflow: hidden;
  white-space: nowrap;
}

.breadcrumb-separator {
  color: var(--color-text-tertiary, #999);
  font-size: 14px;
  font-weight: 400;
  line-height: 20px;
  user-select: none;
}

.breadcrumb-current {
  padding: 6px;
  color: var(--color-text-secondary, #666);
  font-size: 14px;
  font-weight: 400;
  line-height: 20px;
  cursor: default;
  user-select: none;
}
</style>
