<template>
  <div
    ref="scroller"
    class="assistant-virtual-list"
    data-testid="assistant-virtual-list"
    @scroll="onScroll"
  >
    <div class="assistant-virtual-list__phantom" :style="{ height: totalHeight + 'px' }">
      <div class="assistant-virtual-list__content" :style="{ transform: `translateY(${offsetY}px)` }">
        <div
          v-for="(item, index) in visibleItems"
          :key="resolveKey(item, startIndex + index)"
          class="assistant-virtual-list__row"
          :style="{ height: itemHeight + 'px' }"
        >
          <slot :item="item" :index="startIndex + index" />
        </div>
      </div>
    </div>
    <slot name="footer" />
  </div>
</template>

<script>
import { getVirtualVisibleRange } from '@/services/assistant/AssistantListService'
import { ASSISTANT_ITEM_HEIGHT } from '@/constants/assistantList'

export default {
  name: 'AssistantVirtualList',
  props: {
    items: { type: Array, default: () => [] },
    itemHeight: { type: Number, default: ASSISTANT_ITEM_HEIGHT },
    itemKey: { type: String, default: 'id' },
    buffer: { type: Number, default: 3 },
  },
  data() {
    return {
      scrollTop: 0,
      clientHeight: 0,
    }
  },
  computed: {
    totalHeight() {
      return this.items.length * this.itemHeight
    },
    startIndex() {
      return getVirtualVisibleRange({
        scrollTop: this.scrollTop,
        clientHeight: this.clientHeight,
        itemHeight: this.itemHeight,
        totalCount: this.items.length,
        buffer: this.buffer,
      }).start
    },
    endIndex() {
      return getVirtualVisibleRange({
        scrollTop: this.scrollTop,
        clientHeight: this.clientHeight,
        itemHeight: this.itemHeight,
        totalCount: this.items.length,
        buffer: this.buffer,
      }).end
    },
    visibleItems() {
      return this.items.slice(this.startIndex, this.endIndex)
    },
    offsetY() {
      return this.startIndex * this.itemHeight
    },
  },
  mounted() {
    this.measure()
    window.addEventListener('resize', this.measure)
  },
  beforeDestroy() {
    window.removeEventListener('resize', this.measure)
  },
  methods: {
    measure() {
      const el = this.$refs.scroller
      if (!el) return
      this.clientHeight = el.clientHeight || 0
      this.scrollTop = el.scrollTop || 0
    },
    resolveKey(item, index) {
      if (!item) return index
      return item[this.itemKey] || index
    },
    onScroll(event) {
      const el = event.target
      this.scrollTop = el.scrollTop
      this.clientHeight = el.clientHeight
      this.$emit('scroll', event)
    },
    scrollToBottom() {
      const el = this.$refs.scroller
      if (!el) return
      el.scrollTop = el.scrollHeight
    },
  },
}
</script>

<style scoped>
.assistant-virtual-list {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  overflow-x: hidden;
  width: 100%;
  padding: 0 8px;
}

.assistant-virtual-list__phantom {
  position: relative;
  width: 100%;
}

.assistant-virtual-list__content {
  position: absolute;
  left: 0;
  top: 0;
  width: 100%;
}

.assistant-virtual-list__row {
  width: 100%;
}

.assistant-virtual-list::-webkit-scrollbar {
  width: 6px;
}

.assistant-virtual-list::-webkit-scrollbar-thumb {
  background: #e0e0e0;
  border-radius: 6px;
}
</style>
