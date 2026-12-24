<template>
  <el-dialog
    :title="dialogTitle"
    :visible.sync="dialogVisible"
    width="520px"
    custom-class="ask-user-dialog"
    :close-on-click-modal="false"
    :close-on-press-escape="false"
    :show-close="true"
    append-to-body
    data-testid="ask-user-panel"
    @close="onDialogClose"
  >
    <p class="ask-user-question">{{ question }}</p>
    <p class="ask-user-mode-hint">{{ modeHint }}</p>

    <div v-if="options.length" class="ask-user-list">
      <el-radio-group
        v-if="!multi"
        v-model="singleValue"
        class="ask-user-radio-group"
        @change="onSingleChange"
      >
        <el-radio
          v-for="(opt, idx) in options"
          :key="'r-' + idx"
          :label="opt"
          class="ask-user-option-row"
        >
          <span class="ask-user-option-text">{{ opt }}</span>
        </el-radio>
      </el-radio-group>

      <el-checkbox-group
        v-else
        v-model="selected"
        class="ask-user-checkbox-group"
        @change="onMultiChange"
      >
        <el-checkbox
          v-for="(opt, idx) in options"
          :key="'c-' + idx"
          :label="opt"
          class="ask-user-option-row"
        >
          <span class="ask-user-option-text">{{ opt }}</span>
        </el-checkbox>
      </el-checkbox-group>
    </div>

    <div class="ask-user-other">
      <el-checkbox v-model="otherOpen" @change="onOtherToggle">其他（自行填写）</el-checkbox>
      <el-input
        v-if="otherOpen || !options.length"
        v-model="customText"
        type="textarea"
        :rows="3"
        :placeholder="options.length ? '写下你的看法…' : '请输入你的回答…'"
        class="ask-user-textarea"
        @keydown.native.meta.enter.prevent="onSubmit"
        @keydown.native.ctrl.enter.prevent="onSubmit"
      />
    </div>

    <span slot="footer" class="dialog-footer">
      <el-button @click="onCancel">取消</el-button>
      <el-button type="primary" :disabled="!canSubmit" :loading="submitting" @click="onSubmit">
        确认
      </el-button>
    </span>
  </el-dialog>
</template>

<script>
import { formatAskUserAnswer } from '@/utils/askUserAnswer'

export default {
  name: 'AskUserOptionsPanel',
  props: {
    askId: { type: String, default: '' },
    question: { type: String, default: '' },
    options: { type: Array, default: () => [] },
    multi: { type: Boolean, default: false },
    askIndex: { type: Number, default: 1 },
    askTotal: { type: Number, default: 1 },
  },
  data() {
    return {
      dialogVisible: false,
      singleValue: '',
      selected: [],
      otherOpen: false,
      customText: '',
      submitting: false,
      closingBySubmit: false,
    }
  },
  computed: {
    dialogTitle() {
      const base = this.multi ? '需要你回答（可多选）' : '需要你回答'
      if (this.askTotal > 1) {
        return `${base}（${this.askIndex}/${this.askTotal}）`
      }
      return base
    },
    modeHint() {
      if (this.multi) return '可多选，选完后点确认'
      if (this.options && this.options.length) return '请选择一项，或填写其他'
      return '请输入你的回答'
    },
    canSubmit() {
      if (this.submitting) return false
      const answer = formatAskUserAnswer({
        selected: this.effectiveSelected,
        customText: this.otherOpen || !this.options.length ? this.customText : '',
      })
      return !!answer
    },
    effectiveSelected() {
      if (this.multi) return this.selected
      return this.singleValue ? [this.singleValue] : []
    },
  },
  watch: {
    askId: {
      immediate: true,
      handler(id) {
        this.resetLocal()
        this.dialogVisible = !!id
      },
    },
    options: {
      deep: true,
      immediate: true,
      handler(list) {
        if (!list || !list.length) {
          this.otherOpen = true
        }
      },
    },
  },
  methods: {
    resetLocal() {
      this.singleValue = ''
      this.selected = []
      this.customText = ''
      this.submitting = false
      this.closingBySubmit = false
      this.otherOpen = !this.options || !this.options.length
    },
    onSingleChange() {
      if (this.singleValue) {
        this.otherOpen = false
        this.customText = ''
      }
    },
    onMultiChange() {
      // 多选可与「其他」并存
    },
    onOtherToggle(checked) {
      if (checked && !this.multi) {
        this.singleValue = ''
      }
    },
    onSubmit() {
      if (this.submitting || !this.canSubmit) return
      const answer = formatAskUserAnswer({
        selected: this.effectiveSelected,
        customText: this.otherOpen || !this.options.length ? this.customText : '',
      })
      if (!answer) return
      this.submitting = true
      this.closingBySubmit = true
      this.dialogVisible = false
      this.$emit('submit', { askId: this.askId, answer })
    },
    onCancel() {
      this.closingBySubmit = true
      this.dialogVisible = false
      this.$emit('cancel')
    },
    onDialogClose() {
      // 点遮罩被禁用；点 X / ESC 已禁用 ESC，X 关闭也算取消
      if (this.closingBySubmit) {
        this.closingBySubmit = false
        return
      }
      this.$emit('cancel')
    },
  },
}
</script>

<style scoped>
.ask-user-question {
  margin: 0 0 6px;
  font-size: 14px;
  line-height: 1.55;
  color: #0f172a;
  white-space: pre-wrap;
  word-break: break-word;
}
.ask-user-mode-hint {
  margin: 0 0 12px;
  font-size: 12px;
  color: #94a3b8;
}
.ask-user-list {
  max-height: 320px;
  overflow-y: auto;
  margin-bottom: 12px;
  padding-right: 4px;
}
.ask-user-radio-group,
.ask-user-checkbox-group {
  display: flex;
  flex-direction: column;
  align-items: stretch;
  width: 100%;
}
.ask-user-option-row {
  display: flex !important;
  align-items: flex-start;
  width: 100%;
  margin: 0 0 8px !important;
  padding: 10px 12px;
  border: 1px solid #e2e8f0;
  border-radius: 10px;
  background: #f8fafc;
  white-space: normal;
  height: auto !important;
  line-height: 1.45;
}
.ask-user-option-row:hover {
  border-color: #94a3b8;
  background: #fff;
}
.ask-user-option-text {
  display: inline-block;
  white-space: pre-wrap;
  word-break: break-word;
  color: #334155;
  font-size: 13px;
}
.ask-user-other {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding-top: 4px;
  border-top: 1px dashed #e2e8f0;
}
.ask-user-textarea {
  margin-top: 4px;
}
</style>

<style>
/* 弹窗 body 内 radio/checkbox label 可换行 */
.ask-user-dialog .el-dialog__body {
  padding-top: 12px;
  padding-bottom: 8px;
}
.ask-user-dialog .ask-user-option-row .el-radio__label,
.ask-user-dialog .ask-user-option-row .el-checkbox__label {
  white-space: normal;
  line-height: 1.45;
  padding-left: 8px;
}
.ask-user-dialog .ask-user-option-row.is-checked,
.ask-user-dialog .ask-user-option-row .el-checkbox.is-checked {
  border-color: #64748b;
}
</style>
