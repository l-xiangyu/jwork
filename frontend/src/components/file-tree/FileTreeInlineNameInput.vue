<template>
  <div class="file-tree-inline-input" data-testid="file-tree-inline-input">
    <input
      ref="input"
      class="inline-field"
      type="text"
      :value="value"
      :disabled="disabled"
      data-testid="file-tree-inline-input-field"
      @input="$emit('input', $event.target.value)"
      @keydown="onKeydown"
      @click.stop
    />
    <p v-if="errorMessage" class="inline-error" data-testid="file-tree-inline-error">
      {{ errorMessage }}
    </p>
  </div>
</template>

<script>
import { selectBaseName } from '@/utils/fileTreeInlineEdit'

export default {
  name: 'FileTreeInlineNameInput',
  props: {
    value: { type: String, default: '' },
    errorMessage: { type: String, default: '' },
    disabled: { type: Boolean, default: false },
  },
  mounted() {
    this.$nextTick(() => {
      const input = this.$refs.input
      if (!input) return
      input.focus()
      const { start, end } = selectBaseName(this.value || '')
      input.setSelectionRange(start, end)
    })
  },
  methods: {
    onKeydown(e) {
      if (e.key === 'Enter') {
        e.preventDefault()
        e.stopPropagation()
        this.$emit('submit')
        return
      }
      if (e.key === 'Escape') {
        e.preventDefault()
        e.stopPropagation()
        this.$emit('cancel')
      }
    },
  },
}
</script>

<style scoped>
.file-tree-inline-input {
  flex: 1;
  min-width: 0;
}

.inline-field {
  width: 100%;
  height: 24px;
  padding: 0 6px;
  border: 1px solid #3b82f6;
  border-radius: 4px;
  background: #fff;
  font-size: 13px;
  color: #18181b;
  outline: none;
}

.inline-error {
  margin: 2px 0 0;
  font-size: 11px;
  line-height: 1.3;
  color: #ef4444;
}
</style>
