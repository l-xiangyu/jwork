<template>
  <!-- 对齐原版 DuplicateFileModal.tsx -->
  <el-dialog
    :visible.sync="dialogVisible"
    width="440px"
    :show-close="true"
    :close-on-click-modal="false"
    custom-class="duplicate-file-dialog"
    data-testid="duplicate-file-modal"
    @closed="handleClosed"
  >
    <div class="duplicate-body">
      <div class="duplicate-header">
        <div class="warning-icon" aria-hidden="true">!</div>
        <div class="duplicate-content">
          <h5 class="duplicate-title">文件已存在</h5>
          <p class="duplicate-message">
            目标位置已存在名为
            <strong class="file-name">{{ fileName }}</strong>
            的文件，请选择如何处理。
          </p>
        </div>
      </div>

      <div class="duplicate-footer">
        <label v-if="showApplyToAll" class="apply-all">
          <input v-model="applyToAll" type="checkbox" data-testid="duplicate-apply-to-all" />
          <span>全部应用</span>
        </label>
        <div v-else class="apply-all-placeholder" />

        <div class="action-buttons">
          <el-button data-testid="duplicate-cancel" @click="handleCancel">取消</el-button>
          <el-button data-testid="duplicate-keep-both" @click="handleKeepBoth">保留两者</el-button>
          <el-button type="primary" data-testid="duplicate-replace" @click="handleReplace">替换</el-button>
        </div>
      </div>
    </div>
  </el-dialog>
</template>

<script>
export default {
  name: 'DuplicateFileModal',
  props: {
    visible: { type: Boolean, default: false },
    fileName: { type: String, default: '' },
    totalDuplicates: { type: Number, default: 1 },
  },
  data() {
    return {
      dialogVisible: false,
      applyToAll: false,
    }
  },
  computed: {
    showApplyToAll() {
      return (this.totalDuplicates || 0) > 1
    },
  },
  watch: {
    visible: {
      immediate: true,
      handler(val) {
        this.dialogVisible = val
        if (val) this.applyToAll = false
      },
    },
    dialogVisible(val) {
      this.$emit('update:visible', val)
    },
  },
  methods: {
    handleReplace() {
      this.$emit('replace', { applyToAll: this.applyToAll })
      this.dialogVisible = false
    },
    handleKeepBoth() {
      this.$emit('keep-both', { applyToAll: this.applyToAll })
      this.dialogVisible = false
    },
    handleCancel() {
      this.$emit('cancel')
      this.dialogVisible = false
    },
    handleClosed() {
      this.applyToAll = false
    },
  },
}
</script>

<style scoped>
.duplicate-body {
  padding: 4px 0 0;
}
.duplicate-header {
  display: flex;
  gap: 12px;
  align-items: flex-start;
}
.warning-icon {
  width: 24px;
  height: 24px;
  border-radius: 50%;
  background: #fef3c7;
  color: #d97706;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.duplicate-title {
  margin: 0 0 8px;
  font-size: 18px;
  font-weight: 600;
  color: #18181b;
}
.duplicate-message {
  margin: 0;
  font-size: 14px;
  line-height: 1.5;
  color: #18181b;
}
.file-name {
  word-break: break-all;
}
.duplicate-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 20px;
  padding-top: 4px;
}
.apply-all {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
  color: #18181b;
  cursor: pointer;
  user-select: none;
}
.apply-all-placeholder {
  min-width: 1px;
}
.action-buttons {
  display: flex;
  align-items: center;
  gap: 8px;
}
</style>
