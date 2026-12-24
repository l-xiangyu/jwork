<template>
  <!-- 对齐原版 Detail/components/DetailEmpty/index.tsx -->
  <div class="detail-empty-state" data-testid="detail-empty">
    <div class="empty-header">
      <detail-empty-icon />
      <p class="empty-title">{{ title }}</p>
      <p class="empty-description">{{ description }}</p>
    </div>
  </div>
</template>

<script>
import DetailEmptyIcon from './DetailEmptyIcon.vue'

export default {
  name: 'DetailEmptyState',
  components: {
    DetailEmptyIcon,
  },
  props: {
    title: {
      type: String,
      default: '暂无打开的文件',
    },
    description: {
      type: String,
      default: '你可以从「文件」中打开任意文件',
    },
  },
}
</script>

<style scoped>
.detail-empty-state {
  flex: 1;
  display: flex;
  height: 100%;
  min-height: 0;
  align-items: center;
  justify-content: center;
  padding: 24px;
}

.empty-header {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  text-align: center;
}

.empty-title {
  margin: 8px 0 0;
  font-size: 16px;
  font-weight: 600;
  line-height: 24px;
  color: #18181b;
}

.empty-description {
  margin: 0;
  max-width: 280px;
  font-size: 14px;
  line-height: 20px;
  color: #71717a;
}
</style>
