<template>
  <span
    v-if="label"
    class="message-source-tag"
    :class="`channel-${channel}`"
    data-testid="message-source-tag"
  >
    {{ label }}
  </span>
</template>

<script>
import { getMessageSourceChannel } from '@/utils/userMessage'

export default {
  name: 'MessageSourceTag',
  props: {
    message: { type: Object, required: true },
  },
  computed: {
    sourceMeta() {
      return getMessageSourceChannel(this.message)
    },
    channel() {
      return this.sourceMeta ? this.sourceMeta.channel : ''
    },
    label() {
      return this.sourceMeta ? this.sourceMeta.label : ''
    },
  },
}
</script>

<style scoped>
.message-source-tag {
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 8px;
  border-radius: 6px;
  border: 1px solid #d1d5db;
  font-size: 12px;
  line-height: 16px;
  font-weight: 500;
  color: #6b7280;
}
.channel-dingtalk { border-color: #3296fa; color: #3296fa; }
.channel-lark { border-color: #6366f1; color: #6366f1; }
.channel-wechat { border-color: #22c55e; color: #22c55e; }
.channel-wecom { border-color: #3b82f6; color: #3b82f6; }
</style>
