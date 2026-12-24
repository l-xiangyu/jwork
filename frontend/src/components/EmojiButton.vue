<template>
  <el-popover
    placement="top-start"
    trigger="click"
    popper-class="emoji-popper"
    v-model="visible"
  >
    <div class="emoji-picker">
      <button
        v-for="emoji in recentEmojis"
        :key="emoji.name"
        class="emoji-item"
        :title="emoji.name"
        @click.stop="handleClick(emoji)"
      >{{ emoji.emoji }}</button>
    </div>
    <button
      slot="reference"
      type="button"
      class="emoji-btn"
      :class="className"
      :title="'表情'"
    >
      <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2">
        <circle cx="12" cy="12" r="10"/>
        <path d="M8 14s1.5 2 4 2 4-2 4-2"/>
        <line x1="9" y1="9" x2="9.01" y2="9" stroke-width="3" stroke-linecap="round"/>
        <line x1="15" y1="9" x2="15.01" y2="9" stroke-width="3" stroke-linecap="round"/>
      </svg>
      <span v-if="showLabel" class="btn-label">表情</span>
    </button>
  </el-popover>
</template>

<script>
export default {
  name: 'EmojiButton',
  props: {
    className: { type: String, default: '' },
    showLabel: { type: Boolean, default: true },
  },
  emits: ['emoji-click'],
  data() {
    return {
      visible: false,
      recentEmojis: [
        { name: 'smile', emoji: '😊' },
        { name: 'laugh', emoji: '😂' },
        { name: 'heart', emoji: '❤️' },
        { name: 'thumbsup', emoji: '👍' },
        { name: 'clap', emoji: '👏' },
        { name: 'fire', emoji: '🔥' },
        { name: 'star', emoji: '⭐' },
        { name: 'think', emoji: '🤔' },
        { name: 'ok', emoji: '👌' },
        { name: 'rocket', emoji: '🚀' },
        { name: 'check', emoji: '✅' },
        { name: 'bulb', emoji: '💡' },
        { name: 'party', emoji: '🎉' },
        { name: 'eyes', emoji: '👀' },
        { name: 'wave', emoji: '👋' },
      ],
    }
  },
  methods: {
    handleClick(emoji) {
      this.visible = false
      this.$emit('emoji-click', emoji)
    },
  },
}
</script>

<style scoped>
.emoji-btn {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  border: none;
  background: transparent;
  color: #888;
  cursor: pointer;
  padding: 6px 8px;
  border-radius: 6px;
  transition: all 0.15s;
  font-size: 13px;
}
.emoji-btn:hover { background: #f5f5f5; color: #555; }
.btn-label { font-size: 12px; }
.emoji-picker {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 4px;
  padding: 8px;
}
.emoji-item {
  width: 32px;
  height: 32px;
  display: flex;
  align-items: center;
  justify-content: center;
  border: none;
  background: transparent;
  cursor: pointer;
  border-radius: 6px;
  font-size: 18px;
  transition: background 0.1s;
}
.emoji-item:hover { background: #f0f0f0; }
</style>
