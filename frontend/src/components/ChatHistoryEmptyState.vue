<template>
  <div class="chat-history-empty" data-testid="chat-history-empty">
    <div class="empty-icon" aria-hidden="true">
      <svg viewBox="0 0 64 64" width="56" height="56" fill="none">
        <rect x="8" y="14" width="48" height="34" rx="10" stroke="#d4d4d8" stroke-width="2" />
        <path d="M20 48 L28 40 H48" stroke="#d4d4d8" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" />
        <circle cx="24" cy="31" r="2.5" fill="#c4b5fd" />
        <circle cx="32" cy="31" r="2.5" fill="#c4b5fd" />
        <circle cx="40" cy="31" r="2.5" fill="#c4b5fd" />
      </svg>
    </div>
    <p class="empty-title">暂无对话记录</p>
    <p class="empty-desc">在首页提问后，历史对话会显示在这里</p>
  </div>
</template>

<script>
export default {
  name: 'ChatHistoryEmptyState',
}
</script>

<style scoped>
.chat-history-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 32px 20px 24px;
  text-align: center;
}

.empty-icon {
  margin-bottom: 4px;
  opacity: 0.9;
}

.empty-title {
  margin: 0;
  font-size: 14px;
  font-weight: 600;
  color: #333;
}

.empty-desc {
  margin: 0;
  max-width: 200px;
  font-size: 12px;
  line-height: 1.5;
  color: #999;
}
</style>
