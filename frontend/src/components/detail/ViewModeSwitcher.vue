<template>
  <div class="view-mode-switcher" data-testid="detail-header-view-mode-switcher" role="tablist">
    <button
      type="button"
      class="mode-btn"
      :class="{ active: viewMode === 'code' }"
      title="代码模式"
      data-testid="view-mode-code"
      @click="$emit('change', 'code')"
    >
      <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.5">
        <polyline points="16 18 22 12 16 6" />
        <polyline points="8 6 2 12 8 18" />
      </svg>
    </button>
    <button
      type="button"
      class="mode-btn"
      :class="{ active: viewMode === 'desktop' }"
      title="桌面预览"
      data-testid="view-mode-desktop"
      @click="$emit('change', 'desktop')"
    >
      <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.5">
        <rect x="2" y="3" width="20" height="14" rx="2" />
        <line x1="8" y1="21" x2="16" y2="21" />
        <line x1="12" y1="17" x2="12" y2="21" />
      </svg>
    </button>
    <button
      type="button"
      class="mode-btn"
      :class="{ active: viewMode === 'phone' }"
      title="手机预览"
      data-testid="view-mode-phone"
      @click="$emit('change', 'phone')"
    >
      <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.5">
        <rect x="5" y="2" width="14" height="20" rx="2" />
        <line x1="12" y1="18" x2="12.01" y2="18" />
      </svg>
    </button>
  </div>
</template>

<script>
export default {
  name: 'ViewModeSwitcher',
  props: {
    viewMode: { type: String, default: 'desktop' },
  },
}
</script>

<style scoped>
.view-mode-switcher {
  display: inline-flex;
  align-items: center;
  height: 24px;
  padding: 2px;
  border-radius: 6px;
  background: #f3f4f6;
  gap: 0;
}
.mode-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 20px;
  border: none;
  border-radius: 4px;
  background: transparent;
  color: #6b7280;
  cursor: pointer;
}
.mode-btn.active {
  background: #fff;
  color: #111827;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.08);
}
.mode-btn:hover:not(.active) {
  color: #374151;
}
</style>
