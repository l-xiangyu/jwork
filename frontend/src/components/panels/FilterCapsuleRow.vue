<template>
  <div class="filter-capsule-row">
    <span v-if="label" class="filter-label">{{ label }}</span>
    <div class="capsule-track">
      <button
        v-for="opt in options"
        :key="opt.value"
        type="button"
        class="capsule-btn"
        :class="{ selected: opt.value === currentValue }"
        @click="$emit('change', opt.value)"
      >
        {{ opt.label }}
      </button>
    </div>
  </div>
</template>

<script>
export default {
  name: 'FilterCapsuleRow',
  props: {
    label: { type: String, default: '' },
    options: { type: Array, default: () => [] },
    currentValue: { type: String, default: '' },
  },
}
</script>

<style scoped>
.filter-capsule-row {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.filter-label {
  font-size: 13px;
  font-weight: 500;
  color: #666;
}
.capsule-track {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.capsule-btn {
  height: 32px;
  padding: 0 14px;
  border: 1px solid #e5e5ea;
  border-radius: 9999px;
  background: #fff;
  color: #333;
  font-size: 13px;
  cursor: pointer;
  transition: border-color 0.15s, background 0.15s, color 0.15s;
}
.capsule-btn:hover {
  border-color: #c4c4cc;
  background: #f8f8fa;
}
.capsule-btn.selected {
  border-color: #7c5cfc;
  background: rgba(124, 92, 252, 0.08);
  color: #7c5cfc;
  font-weight: 500;
}
</style>
