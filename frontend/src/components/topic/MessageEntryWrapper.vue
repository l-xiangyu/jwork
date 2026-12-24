<template>
  <div
    class="message-entry-wrapper"
    :class="wrapperClass"
    :style="wrapperStyle"
    data-testid="message-entry-wrapper"
  >
    <slot />
  </div>
</template>

<script>
import {
  getMessageEntryVariant,
  resolveEntryWrapperState,
} from '@/utils/topicMessageEntryAnimation'

export default {
  name: 'MessageEntryWrapper',
  props: {
    message: { type: Object, default: null },
    animate: { type: Boolean, default: false },
    order: { type: Number, default: 0 },
    variant: { type: String, default: '' },
  },
  computed: {
    resolvedVariant() {
      return this.variant || getMessageEntryVariant(this.message)
    },
    wrapperClass() {
      return resolveEntryWrapperState({
        animate: this.animate,
        variant: this.resolvedVariant,
        order: this.order,
      }).className
    },
    wrapperStyle() {
      return resolveEntryWrapperState({
        animate: this.animate,
        variant: this.resolvedVariant,
        order: this.order,
      }).style
    },
  },
}
</script>
