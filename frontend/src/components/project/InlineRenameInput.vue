<template>
  <div class="inline-rename-input" data-testid="inline-rename-input">
    <input
      ref="input"
      class="rename-field"
      type="text"
      :value="value"
      :placeholder="placeholder"
      :maxlength="maxLength"
      :disabled="disabled"
      data-testid="inline-rename-input-field"
      @input="$emit('input', $event.target.value)"
      @keydown="onKeydown"
      @blur="onBlur"
    />
    <button
      type="button"
      class="rename-btn rename-btn--confirm"
      :disabled="disabled || !hasValue"
      aria-label="确认"
      data-testid="inline-rename-submit"
      @mousedown.prevent
      @click="$emit('submit')"
    >
      <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2">
        <path d="M20 6 9 17l-5-5" />
      </svg>
    </button>
    <button
      type="button"
      class="rename-btn rename-btn--cancel"
      :disabled="disabled"
      aria-label="取消"
      data-testid="inline-rename-cancel"
      @mousedown.prevent
      @click="$emit('cancel')"
    >
      <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2">
        <path d="M18 6 6 18" />
        <path d="m6 6 12 12" />
      </svg>
    </button>
  </div>
</template>

<script>
export default {
  name: 'InlineRenameInput',
  props: {
    value: {
      type: String,
      default: '',
    },
    placeholder: {
      type: String,
      default: '',
    },
    maxLength: {
      type: Number,
      default: 100,
    },
    disabled: {
      type: Boolean,
      default: false,
    },
  },
  computed: {
    hasValue() {
      return Boolean(String(this.value || '').trim())
    },
  },
  mounted() {
    this.$nextTick(() => {
      const input = this.$refs.input
      if (!input) return
      input.focus()
      input.select()
    })
  },
  methods: {
    onKeydown(e) {
      if (e.key === 'Enter') {
        e.preventDefault()
        e.stopPropagation()
        if (this.hasValue) this.$emit('submit')
        return
      }
      if (e.key === 'Escape') {
        e.preventDefault()
        e.stopPropagation()
        this.$emit('cancel')
      }
    },
    onBlur(e) {
      if (e.relatedTarget && this.$el.contains(e.relatedTarget)) return
      if (this.hasValue) {
        this.$emit('submit')
      } else {
        this.$emit('cancel')
      }
    },
  },
}
</script>

<style scoped>
.inline-rename-input {
  display: flex;
  align-items: center;
  gap: 4px;
  width: 100%;
}

.rename-field {
  flex: 1;
  min-width: 0;
  height: 32px;
  padding: 0 8px;
  border: 1px solid #e4e4e7;
  border-radius: 6px;
  background: #fafafa;
  font-size: 14px;
  line-height: 20px;
  color: #18181b;
  outline: none;
}

.rename-field:focus {
  border-color: #3b82f6;
  background: #fff;
}

.rename-btn {
  display: inline-flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  padding: 0;
  border: 1px solid #e4e4e7;
  border-radius: 6px;
  background: #fff;
  cursor: pointer;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.04);
}

.rename-btn:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.rename-btn--confirm {
  color: #22c55e;
}

.rename-btn--cancel {
  color: #ef4444;
}
</style>
