<template>
  <div class="magic-splitter" :class="[`layout-${layout}`]">
    <slot />
  </div>
</template>

<script>
/**
 * MagicSplitter — 可拖拽分隔面板布局。
 * 参考原版 @/components/base/MagicSplitter。
 *
 * 使用方式：
 *   <magic-splitter>
 *     <magic-splitter-panel :min="200" :default-size="240" :max="300">
 *       左侧面板
 *     </magic-splitter-panel>
 *     <magic-splitter-panel>
 *       右侧面板
 *     </magic-splitter-panel>
 *   </magic-splitter>
 */
export default {
  name: 'MagicSplitter',
  props: {
    layout: {
      type: String,
      default: 'horizontal', // horizontal | vertical
    },
  },
}
</script>

<style scoped>
.magic-splitter {
  display: flex;
  width: 100%;
  height: 100%;
  overflow: hidden;
}
.magic-splitter.layout-vertical {
  flex-direction: column;
}
</style>
