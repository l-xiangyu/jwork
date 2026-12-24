<template>
  <!-- 1:1 对齐原版 SelectedSkillBadge.tsx (prefixedBadge variant) -->
  <div class="selected-scene-badge">
    <span class="in-use-label">使用中</span>
    <div
      class="badge-capsule"
      :style="{
        borderColor: themeColor,
        backgroundColor: lighterBg,
      }"
    >
      <span class="badge-icon" :style="{ color: themeColor }">
        <img
          v-if="isImageIcon(scene.icon)"
          :src="scene.icon"
          :alt="scene.name"
          width="16"
          height="16"
          class="badge-icon-img"
        />
        <span v-else class="badge-icon-emoji">{{ scene.icon || '✨' }}</span>
      </span>
      <span class="badge-name" :style="{ color: themeColor }">{{ scene.name }}</span>
      <button
        type="button"
        class="badge-close"
        aria-label="取消选中技能"
        :style="{ color: themeColor }"
        @click.stop="$emit('close')"
      >
        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2">
          <path d="M18 6L6 18M6 6l12 12"/>
        </svg>
      </button>
    </div>
  </div>
</template>

<script>
export default {
  name: 'SelectedSceneBadge',
  props: {
    scene: { type: Object, required: true },
  },
  computed: {
    themeColor() {
      return (this.scene && this.scene.theme_color) || '#7c5cfc'
    },
    lighterBg() {
      return `color-mix(in srgb, ${this.themeColor} 10%, white)`
    },
  },
  methods: {
    isImageIcon(icon) {
      return icon && (icon.startsWith('http') || icon.startsWith('/'))
    },
  },
}
</script>

<style scoped>
.selected-scene-badge {
  display: flex;
  width: 100%;
  align-items: center;
  gap: 8px;
  padding: 0 6px;
}
.in-use-label {
  font-size: 14px;
  font-weight: 400;
  line-height: 20px;
  color: #1a1a1a;
  white-space: nowrap;
}
.badge-capsule {
  display: flex;
  height: 24px;
  align-items: center;
  gap: 8px;
  padding: 0 8px;
  border: 1px solid;
  border-radius: 6px;
}
.badge-icon {
  display: inline-flex;
  width: 16px;
  height: 16px;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.badge-icon-img {
  width: 16px;
  height: 16px;
  border-radius: 2px;
}
.badge-icon-emoji {
  font-size: 12px;
  line-height: 1;
}
.badge-name {
  font-size: 14px;
  line-height: 20px;
  white-space: nowrap;
}
.badge-close {
  display: inline-flex;
  width: 16px;
  height: 16px;
  align-items: center;
  justify-content: center;
  padding: 0;
  border: none;
  background: transparent;
  cursor: pointer;
  flex-shrink: 0;
  transition: opacity 0.15s;
}
.badge-close:hover {
  opacity: 0.7;
}
</style>
