<template>
  <!-- 对齐原版 TopicFilesCore refreshLoading 空树加载态 -->
  <div class="file-tree-loading" data-testid="file-tree-loading">
    <svg
      class="spinner"
      viewBox="0 0 24 24"
      width="20"
      height="20"
      fill="none"
      stroke="currentColor"
      stroke-width="2"
      aria-hidden="true"
    >
      <path d="M23 4v6h-6M1 20v-6h6" />
      <path d="M3.51 9a9 9 0 0 1 14.85-3.36L23 10M1 14l4.64 4.36A9 9 0 0 0 20.49 15" />
    </svg>
    <p class="loading-text">加载文件中…</p>
  </div>
</template>

<script>
export default {
  name: 'FileTreeLoadingState',
}
</script>

<style scoped>
.file-tree-loading {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  padding: 24px 20px;
  min-height: 120px;
}

.spinner {
  color: #71717a;
  animation: spin 0.8s linear infinite;
}

.loading-text {
  margin: 0;
  font-size: 14px;
  line-height: 20px;
  color: #71717a;
}

@keyframes spin {
  from { transform: rotate(0deg); }
  to { transform: rotate(360deg); }
}
</style>
