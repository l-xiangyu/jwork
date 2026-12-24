<template>
  <div
    v-if="visible"
    class="history-version-banner"
    data-testid="detail-header-history-version-banner"
  >
    <div class="banner-left">
      <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2">
        <circle cx="12" cy="12" r="10" />
        <polyline points="12 6 12 12 16 14" />
      </svg>
      <span>正在查看历史版本</span>
      <span v-if="versionLabel" class="version-tag">{{ versionLabel }}</span>
    </div>
    <div class="banner-actions">
      <button
        type="button"
        class="banner-btn ghost"
        data-testid="detail-header-history-return-latest"
        @click="$emit('return-latest')"
      >
        返回最新版
      </button>
      <button
        v-if="allowEdit"
        type="button"
        class="banner-btn primary"
        data-testid="detail-header-history-rollback"
        @click="$emit('rollback', fileVersion)"
      >
        回滚到此版本
      </button>
    </div>
  </div>
</template>

<script>
export default {
  name: 'HistoryVersionBanner',
  props: {
    fileVersionsList: { type: Array, default: () => [] },
    fileVersion: { type: [Number, String], default: null },
    isNewestFileVersion: { type: Boolean, default: true },
    allowEdit: { type: Boolean, default: true },
  },
  computed: {
    visible() {
      return !this.isNewestFileVersion && this.fileVersionsList.length > 0
    },
    versionLabel() {
      if (this.fileVersion == null) return ''
      return `v${this.fileVersion}`
    },
  },
}
</script>

<style scoped>
.history-version-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  min-height: 38px;
  padding: 6px 14px;
  border-bottom: 1px solid #e5e7eb;
  background: #eef4ff;
  flex-shrink: 0;
}
.banner-left {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  color: #2563eb;
}
.version-tag {
  font-size: 11px;
  padding: 1px 6px;
  border-radius: 4px;
  background: rgba(37, 99, 235, 0.12);
}
.banner-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}
.banner-btn {
  height: 24px;
  padding: 0 10px;
  border-radius: 6px;
  font-size: 12px;
  cursor: pointer;
  border: none;
}
.banner-btn.ghost {
  background: transparent;
  color: #111827;
}
.banner-btn.ghost:hover {
  background: rgba(0, 0, 0, 0.05);
}
.banner-btn.primary {
  background: #2563eb;
  color: #fff;
}
.banner-btn.primary:hover {
  background: #1d4ed8;
}
</style>
