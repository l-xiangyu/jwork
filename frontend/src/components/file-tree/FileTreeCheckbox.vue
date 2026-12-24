<template>
  <input
    type="checkbox"
    class="tree-checkbox"
    :checked="checked"
    :data-testid="testId"
    @click.stop
    @change="$emit('change', $event)"
  />
</template>

<script>
export default {
  name: 'FileTreeCheckbox',
  props: {
    checked: { type: Boolean, default: false },
    indeterminate: { type: Boolean, default: false },
    testId: { type: String, default: 'file-tree-checkbox' },
  },
  watch: {
    indeterminate: 'syncIndeterminate',
    checked: 'syncIndeterminate',
  },
  mounted() {
    this.syncIndeterminate()
  },
  updated() {
    this.syncIndeterminate()
  },
  methods: {
    syncIndeterminate() {
      if (this.$el) {
        this.$el.indeterminate = this.indeterminate
      }
    },
  },
}
</script>

<style scoped>
.tree-checkbox {
  width: 14px;
  height: 14px;
  margin: 0;
  flex-shrink: 0;
  cursor: pointer;
  accent-color: #7c5cfc;
}
</style>
