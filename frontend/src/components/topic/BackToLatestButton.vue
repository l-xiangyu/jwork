<template>
  <transition name="back-to-latest-fade">
    <div
      v-if="visible"
      class="back-to-latest-anchor"
      data-testid="back-to-latest-button"
    >
      <div class="back-to-latest-inner">
        <button
          type="button"
          class="back-to-latest-btn"
          @click="$emit('click')"
        >
          <svg
            class="back-to-latest-icon"
            viewBox="0 0 24 24"
            width="14"
            height="14"
            fill="none"
            stroke="currentColor"
            stroke-width="2"
            stroke-linecap="round"
            stroke-linejoin="round"
            aria-hidden="true"
          >
            <path d="M12 5v14M12 14l-4-4M12 14l4-4" />
          </svg>
          <span class="back-to-latest-label">回到最新</span>
        </button>
      </div>
    </div>
  </transition>
</template>

<script>
/**
 * 回到最新浮动按钮 — 对齐原版 BackToLatestButton
 * docs/magic-master/.../MessageList/components/BackToLatestButton/index.tsx
 */
export default {
  name: 'BackToLatestButton',
  props: {
    visible: {
      type: Boolean,
      default: false,
    },
  },
}
</script>

<style scoped>
.back-to-latest-anchor {
  pointer-events: none;
  position: absolute;
  left: 0;
  right: 0;
  bottom: 20px;
  z-index: 20;
  display: flex;
  justify-content: center;
  padding: 0 10px;
}

.back-to-latest-inner {
  display: flex;
  width: 100%;
  max-width: 48rem;
  justify-content: flex-end;
}

.back-to-latest-btn {
  pointer-events: auto;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 26px;
  padding: 4px 8px;
  border-radius: 6px;
  border: 1px solid #e5e7eb;
  background: #fff;
  color: #111827;
  font-size: 12px;
  line-height: 16px;
  cursor: pointer;
  box-shadow:
    0 1px 2px 0 rgba(0, 0, 0, 0.05),
    0 4px 14px 0 rgba(0, 0, 0, 0.1);
  transition: background 0.2s ease, box-shadow 0.2s ease;
}

.back-to-latest-btn:hover {
  background: #f3f4f6;
  box-shadow: none;
}

.back-to-latest-icon {
  flex-shrink: 0;
}

.back-to-latest-label {
  font-weight: 400;
}

.back-to-latest-fade-enter-active,
.back-to-latest-fade-leave-active {
  transition: opacity 0.2s ease, transform 0.2s ease;
}

.back-to-latest-fade-enter,
.back-to-latest-fade-leave-to {
  opacity: 0;
  transform: translateY(8px);
}
</style>
