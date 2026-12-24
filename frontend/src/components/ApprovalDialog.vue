<template>
  <div class="approval-overlay" v-if="visible">
    <div class="approval-modal">
      <div class="approval-header">
        <span>高危操作审批</span>
        <el-tag :type="riskType" size="small" effect="dark">{{ dialog.riskLabel }}</el-tag>
      </div>
      <el-form label-position="top" size="small">
        <el-form-item label="操作">
          <el-tag>{{ dialog.toolName }}</el-tag>
        </el-form-item>
        <el-form-item label="参数">
          <pre class="approval-args">{{ dialog.toolArgs }}</pre>
        </el-form-item>
        <el-form-item label="Agent 思考" v-if="dialog.thought">
          <span>{{ dialog.thought }}</span>
        </el-form-item>
        <el-form-item label="拒绝原因（可选）">
          <el-input v-model="rejectReason" type="textarea" :rows="2" placeholder="选填拒绝原因..." />
        </el-form-item>
      </el-form>
      <div class="approval-timeout" v-if="dialog.remaining > 0">
        {{ dialog.remaining }}s 后自动拒绝
      </div>
      <div class="approval-footer">
        <el-button @click="reject" :disabled="dialog.processing">
          {{ dialog.processing ? '处理中...' : '拒绝' }}
        </el-button>
        <el-button type="primary" @click="approve" :disabled="dialog.processing">
          {{ dialog.processing ? '处理中...' : '批准' }}
        </el-button>
      </div>
    </div>
  </div>
</template>

<script>
export default {
  name: 'ApprovalDialog',
  props: {
    visible: Boolean,
    dialog: { type: Object, default: () => ({}) }
  },
  data() {
    return { rejectReason: '' }
  },
  computed: {
    riskType() {
      return { high: 'danger', medium: 'warning', low: 'success' }[this.dialog.riskLevel] || 'info'
    }
  },
  methods: {
    approve() { this.$emit('approve', true) },
    reject() { this.$emit('approve', false) }
  }
}
</script>

<style scoped>
.approval-overlay {
  position: fixed; top: 0; left: 0; right: 0; bottom: 0;
  background: rgba(0,0,0,0.4); z-index: 9999;
  display: flex; align-items: center; justify-content: center;
}
.approval-modal {
  background: white; border-radius: 8px; width: 480px; max-width: 90%;
  box-shadow: 0 8px 32px rgba(0,0,0,0.2); padding: 20px;
}
.approval-header {
  display: flex; align-items: center; gap: 12px;
  font-size: 15px; font-weight: 600; margin-bottom: 16px;
}
.approval-args {
  font-size: 12px; background: #f5f5f5; padding: 8px 10px;
  border-radius: 4px; font-family: monospace; white-space: pre-wrap;
  word-break: break-all; margin: 0; max-height: 120px; overflow-y: auto;
}
.approval-timeout { text-align: right; font-size: 12px; color: #888; margin-bottom: 8px; }
.approval-footer { display: flex; gap: 8px; justify-content: flex-end; }
</style>
