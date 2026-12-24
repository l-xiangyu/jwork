<template>
  <!--
    技能配置加载骨架 — 对齐原版 SkillPanelSkeleton.tsx
    首页：居中旋转加载器 20px；话题页：3 个圆角骨架胶囊 100px 宽
  -->
  <div class="skill-panel-skeleton" :class="variantClass">
    <template v-if="isTopicVariant">
      <div class="skeleton-capsule" />
      <div class="skeleton-capsule" />
      <div class="skeleton-capsule" />
    </template>
    <template v-else>
      <div class="skeleton-spinner" aria-label="加载中" />
    </template>
  </div>
</template>

<script>
export default {
  name: 'SkillPanelSkeleton',
  props: {
    /** 'home' | 'topic' */
    variant: { type: String, default: 'home' },
  },
  computed: {
    isTopicVariant() {
      return this.variant === 'topic'
    },
    variantClass() {
      return `skill-panel-skeleton--${this.variant}`
    },
  },
}
</script>

<style scoped>
.skill-panel-skeleton {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  min-height: 48px;
}
.skill-panel-skeleton--topic {
  justify-content: flex-start;
  gap: 10px;
}
.skeleton-spinner {
  width: 20px;
  height: 20px;
  border: 2px solid #e5e5ea;
  border-top-color: #7c5cfc;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}
.skeleton-capsule {
  width: 100px;
  height: 32px;
  border-radius: 9999px;
  background: linear-gradient(90deg, #f0f0f3 25%, #e8e8ec 50%, #f0f0f3 75%);
  background-size: 200% 100%;
  animation: shimmer 1.2s ease-in-out infinite;
}
@keyframes spin {
  to { transform: rotate(360deg); }
}
@keyframes shimmer {
  0% { background-position: 200% 0; }
  100% { background-position: -200% 0; }
}
</style>
