<template>
  <div v-if="visible" class="undo-confirm-overlay" data-testid="undo-confirm-dialog" @click.self="onCancel">
    <div class="undo-confirm-panel" role="dialog" aria-modal="true">
      <h3 class="undo-confirm-title">消息撤回</h3>
      <p class="undo-confirm-content">
        确认从此撤回?
      </p>
      <div class="undo-confirm-actions">
        <button type="button" class="btn-cancel" @click="onCancel">取消</button>
        <button type="button" class="btn-confirm" @click="onConfirm">确定</button>
      </div>
    </div>
  </div>
</template>

<script>
export default {
  name: 'UndoConfirmDialog',
  props: {
    visible: { type: Boolean, default: false },
  },
  methods: {
    onCancel() {
      this.$emit('cancel')
    },
    onConfirm() {
      this.$emit('confirm')
    },
  },
}
</script>

<style scoped>
.undo-confirm-overlay {
  position: fixed;
  inset: 0;
  z-index: 2000;
  display: flex;
  align-items: center;
  justify-content: center;
  background: rgba(0, 0, 0, 0.45);
}
.undo-confirm-panel {
  width: min(420px, calc(100vw - 32px));
  padding: 20px 24px;
  border-radius: 12px;
  background: #fff;
  box-shadow: 0 12px 32px rgba(0, 0, 0, 0.15);
}
.undo-confirm-title {
  margin: 0 0 12px;
  font-size: 16px;
  font-weight: 600;
  color: #111827;
}
.undo-confirm-content {
  margin: 0 0 20px;
  font-size: 14px;
  line-height: 1.6;
  color: #4b5563;
}
.undo-confirm-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}
.btn-cancel,
.btn-confirm {
  min-width: 72px;
  height: 32px;
  padding: 0 14px;
  border-radius: 6px;
  font-size: 14px;
  cursor: pointer;
}
.btn-cancel {
  border: 1px solid #e5e7eb;
  background: #fff;
  color: #374151;
}
.btn-confirm {
  border: none;
  background: #7c5cfc;
  color: #fff;
}
</style>
