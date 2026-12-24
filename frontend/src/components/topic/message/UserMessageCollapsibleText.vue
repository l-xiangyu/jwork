<template>
  <div class="collapsible-text" data-testid="user-message-collapsible-text">
    <div class="collapsible-inner">
      <div
        ref="contentEl"
        class="collapsible-body"
        :class="{ collapsed: isTruncatable && !expanded, expanded }"
        tabindex="0"
        role="group"
        :aria-expanded="isTruncatable ? expanded : undefined"
        @click="onBodyClick"
        @keydown.enter.prevent="onExpand"
        @keydown.space.prevent="onExpand"
        @blur="onBlur"
      >
        <div class="rich-text" v-html="renderedHtml" />
      </div>
      <div
        v-if="isTruncatable && !expanded"
        class="fade-overlay"
        aria-hidden="true"
      />
    </div>
    <button
      v-if="isTruncatable && !expanded"
      type="button"
      class="expand-btn"
      data-testid="user-message-expand-btn"
      @click.stop="onExpand"
    >
      展开
    </button>
  </div>
</template>

<script>
import { renderMarkdownHtml } from '@/utils/markdownRenderer'

/** 对齐原版 USER_MESSAGE_COLLAPSED_MAX_PX = 88 */
const COLLAPSED_MAX_PX = 88

export default {
  name: 'UserMessageCollapsibleText',
  props: {
    content: { type: String, default: '' },
  },
  data() {
    return {
      expanded: false,
      isTruncatable: false,
    }
  },
  computed: {
    renderedHtml() {
      if (!this.content) return ''
      return renderMarkdownHtml(this.content)
    },
  },
  watch: {
    content: {
      immediate: true,
      handler() {
        this.expanded = false
        this.$nextTick(() => this.measureTruncation())
      },
    },
    expanded(val) {
      if (!val) this.$nextTick(() => this.measureTruncation())
    },
  },
  mounted() {
    this.measureTruncation()
    if (typeof ResizeObserver !== 'undefined' && this.$refs.contentEl) {
      this._ro = new ResizeObserver(() => this.measureTruncation())
      this._ro.observe(this.$refs.contentEl)
    }
  },
  beforeDestroy() {
    if (this._ro) this._ro.disconnect()
  },
  methods: {
    measureTruncation() {
      if (this.expanded) return
      const el = this.$refs.contentEl
      if (!el) {
        this.isTruncatable = false
        return
      }
      const inner = el.querySelector('.rich-text')
      const height = inner ? inner.scrollHeight : el.scrollHeight
      this.isTruncatable = height > COLLAPSED_MAX_PX + 1
    },
    onExpand() {
      if (!this.isTruncatable || this.expanded) return
      this.expanded = true
    },
    onBodyClick(event) {
      if (!this.isTruncatable || this.expanded) return
      const target = event.target
      if (target instanceof HTMLElement && target.closest('a, button')) return
      this.onExpand()
    },
    onBlur(event) {
      if (!this.expanded || !this.isTruncatable) return
      const next = event.relatedTarget
      const el = this.$refs.contentEl
      if (next instanceof Node && el && el.contains(next)) return
      this.expanded = false
    },
  },
}
</script>

<style scoped>
.collapsible-text {
  position: relative;
  width: 100%;
  min-width: 0;
}
.collapsible-inner {
  position: relative;
}
.collapsible-body {
  outline: none;
  word-break: break-word;
}
.collapsible-body.collapsed {
  max-height: 5.5rem;
  overflow: hidden;
  cursor: pointer;
}
.collapsible-body.expanded {
  max-height: min(70vh, 28rem);
  overflow-y: auto;
}
.rich-text {
  font-size: 14px;
  line-height: 1.4;
  color: #111827;
}
.rich-text >>> p { margin: 0 0 4px; }
.rich-text >>> p:last-child { margin-bottom: 0; }
.fade-overlay {
  pointer-events: none;
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  height: 48px;
  background: linear-gradient(to top, #fff, transparent);
}
.expand-btn {
  margin-top: 4px;
  padding: 0;
  border: none;
  background: none;
  color: #7c5cfc;
  font-size: 12px;
  cursor: pointer;
}
.expand-btn:hover { text-decoration: underline; }
</style>
