<template>
  <div
    class="magic-input-layout"
    :class="[className, `theme-${theme}`, { 'is-bordered': bordered }]"
    @drop="handleDrop"
    @dragover="handleDragOver"
  >
    <!-- Reply / Edit message reference -->
    <div v-if="$slots.extra" class="input-extra">
      <slot name="extra" />
    </div>

    <!-- Buttons bar (emoji, upload, quick instructions, etc.) -->
    <div class="input-buttons" :class="{ compact: isCompact }">
      <slot name="buttons" />
      <!-- Attached files display -->
      <slot name="files" />
    </div>

    <!-- Main input area — 1:1 对齐原版 messageEditorTextContainerVariants
         flex-1 min-h-0 w-full flex-1 select-text flex-col overflow-hidden -->
    <div
      class="input-main"
      :style="minHeight ? { minHeight: minHeight + 'px' } : {}"
    >
      <slot :className="'input-editor-area'" />
    </div>

    <!-- Footer (send button, tips, instructions) -->
    <div v-if="$slots.footer" class="input-footer">
      <slot name="footer" />
    </div>
  </div>
</template>

<script>
export default {
  name: 'MagicInputLayout',
  props: {
    theme: { type: String, default: 'modern' }, // 'standard' | 'modern'
    className: { type: String, default: '' },
    // 1:1 对齐原版 messageEditorContainerVariants 的 min-h:
    //   default: 172px (≈170 原文要求), small: 122px, mobile: 132px
    minHeight: { type: Number, default: 0 },
    // 是否显示边框 — 当包裹在外层卡片（如 composer-panel）中时设为 false，
    // 1:1 对齐原版：外层 rounded-2xl border p-2，内层不带边框
    bordered: { type: Boolean, default: true },
  },
  computed: {
    isCompact() {
      return String(this.className || '').includes('topic-composer-editor')
    },
  },
  methods: {
    handleDrop(e) {
      this.$emit('drop', e)
    },
    handleDragOver(e) {
      this.$emit('drag-over', e)
    },
  },
}
</script>

<style scoped>
/* ── 基础卡片容器
   1:1 对齐原版 messageEditorContainerVariants:
     "relative flex w-full flex-col gap-2 rounded-xl border border-transparent bg-background"
     默认: min-h-[172px] max-h-[50vh] overflow-hidden rounded-xl p-2.5
     聚焦: border-primary
     mobile: border-none
   ── */
.magic-input-layout {
  position: relative;
  display: flex;
  flex-direction: column;
  width: 100%;
  border: 1px solid transparent;
  border-radius: 12px;
  background: #fff;
  transition: border-color 0.2s, box-shadow 0.2s;
  min-height: 0;
  overflow: hidden;
  padding: 10px;
  gap: 8px;
}
/* 有边框模式 — 独立使用时显示 */
.magic-input-layout.is-bordered {
  border-color: #e5e5ea;
}
/* 聚焦态 — 1:1 对齐原版 border-primary */
.magic-input-layout:focus-within {
  border-color: #7c5cfc;
}

.input-extra {
  border-bottom: 1px solid #f0f0f0;
  padding: 0 0 8px;
}

.input-buttons {
  flex-shrink: 0;
  padding: 6px 14px 8px;
}
.input-buttons.compact {
  padding: 0 8px 2px;
  min-height: 0;
}

/* 话题页紧凑输入区 — 对齐首页 composer-editor：编辑区不撑满，避免遮挡底部工具栏 */
.magic-input-layout.topic-composer-editor {
  padding: 6px 8px;
  gap: 4px;
  border-radius: 10px;
  overflow: hidden;
  width: 100%;
  min-width: 0;
  box-sizing: border-box;
}
.magic-input-layout.topic-composer-editor .input-main {
  flex: 0 1 auto;
  overflow: hidden;
}
.magic-input-layout.topic-composer-editor .input-footer {
  position: relative;
  z-index: 2;
  flex-shrink: 0;
  width: 100%;
}

/* 主编辑区 — 1:1 对齐原版 messageEditorTextContainerVariants
   "relative flex min-h-0 w-full flex-1 select-text flex-col overflow-hidden" */
.input-main {
  position: relative;
  display: flex;
  flex-direction: column;
  flex: 1 1 auto;
  min-height: 0;
  width: 100%;
  overflow: hidden;
}

.input-footer {
  flex-shrink: 0;
}

.input-editor-area {
  /* placeholder class for editor styling */
}
</style>
