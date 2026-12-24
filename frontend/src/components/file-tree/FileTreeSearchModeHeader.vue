<template>
  <!--
    文件树搜索模式头部 — G-2
    对齐原版 TopicFilesButton/components/SearchModeHeader.tsx
  -->
  <div class="file-tree-search-header" data-testid="file-tree-search-header">
    <div class="search-input-wrap">
      <svg
        class="search-icon"
        viewBox="0 0 24 24"
        width="14"
        height="14"
        fill="none"
        stroke="currentColor"
        stroke-width="2"
      >
        <circle cx="11" cy="11" r="8" />
        <line x1="21" y1="21" x2="16.65" y2="16.65" />
      </svg>
      <input
        ref="input"
        type="text"
        class="search-input"
        data-testid="file-search-input"
        placeholder="搜索文件"
        :value="value"
        @input="onInput"
      />
    </div>
    <button
      type="button"
      class="close-btn"
      title="关闭搜索"
      data-testid="file-search-close-button"
      aria-label="关闭搜索"
      @click="$emit('close')"
    >
      <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2">
        <line x1="18" y1="6" x2="6" y2="18" />
        <line x1="6" y1="6" x2="18" y2="18" />
      </svg>
    </button>
  </div>
</template>

<script>
export default {
  name: 'FileTreeSearchModeHeader',
  props: {
    value: {
      type: String,
      default: '',
    },
  },
  mounted() {
    this.$nextTick(() => {
      if (this.$refs.input) this.$refs.input.focus()
    })
  },
  methods: {
    onInput(e) {
      this.$emit('input', e.target.value)
    },
  },
}
</script>

<style scoped>
.file-tree-search-header {
  display: flex;
  align-items: center;
  gap: 4px;
  height: 32px;
  padding: 0 8px 0 12px;
  flex-shrink: 0;
}

.search-input-wrap {
  flex: 1;
  display: flex;
  align-items: center;
  gap: 6px;
  height: 24px;
  padding: 0 8px;
  border-radius: 6px;
  background: #f4f4f5;
  border: 1px solid transparent;
}

.search-input-wrap:focus-within {
  background: #fff;
  border-color: #e4e4e7;
}

.search-icon {
  flex-shrink: 0;
  color: #a1a1aa;
}

.search-input {
  flex: 1;
  border: none;
  background: transparent;
  font-size: 13px;
  line-height: 20px;
  color: #18181b;
  outline: none;
  min-width: 0;
}

.search-input::placeholder {
  color: #a1a1aa;
}

.close-btn {
  width: 24px;
  height: 24px;
  border: none;
  border-radius: 6px;
  background: transparent;
  color: #71717a;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 0;
  flex-shrink: 0;
}

.close-btn:hover {
  background: #f4f4f5;
  color: #18181b;
}
</style>
