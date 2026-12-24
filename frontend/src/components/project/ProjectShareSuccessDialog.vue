<template>
  <el-dialog
    :visible.sync="dialogVisible"
    title="分享成功"
    width="520px"
    :close-on-click-modal="false"
    data-testid="project-share-success-dialog"
    @closed="$emit('close')"
  >
    <div v-if="shareData" class="success-body">
      <p class="success-tip">分享链接已生成，可复制后发送给协作者。</p>

      <label class="field-label">分享链接</label>
      <div class="copy-row">
        <el-input
          :value="shareData.shareUrl"
          readonly
          data-testid="project-share-success-url"
        />
        <el-button
          data-testid="project-share-copy-link"
          @click="copyLink"
        >
          复制链接
        </el-button>
      </div>

      <template v-if="shareData.password">
        <label class="field-label">访问密码</label>
        <div class="copy-row">
          <el-input
            :value="shareData.password"
            readonly
            data-testid="project-share-success-password"
          />
          <el-button
            data-testid="project-share-copy-password"
            @click="copyPassword"
          >
            复制密码
          </el-button>
        </div>
      </template>

      <div class="meta-row">
        <span>分享方式：{{ shareTypeLabel }}</span>
      </div>
    </div>

    <span slot="footer" class="dialog-footer">
      <el-button
        type="primary"
        data-testid="project-share-copy-all"
        @click="copyAll"
      >
        复制全部信息
      </el-button>
      <el-button @click="dialogVisible = false">完 成</el-button>
    </span>
  </el-dialog>
</template>

<script>
import { buildShareCopyText, getShareTypeLabel } from '@/utils/projectShare'

async function writeClipboard(text) {
  if (navigator.clipboard && navigator.clipboard.writeText) {
    await navigator.clipboard.writeText(text)
    return
  }
  const input = document.createElement('textarea')
  input.value = text
  document.body.appendChild(input)
  input.select()
  document.execCommand('copy')
  document.body.removeChild(input)
}

export default {
  name: 'ProjectShareSuccessDialog',
  props: {
    visible: { type: Boolean, default: false },
    shareData: { type: Object, default: null },
  },
  computed: {
    dialogVisible: {
      get() { return this.visible },
      set(v) { if (!v) this.$emit('update:visible', false) },
    },
    shareTypeLabel() {
      if (!this.shareData) return ''
      return getShareTypeLabel(this.shareData.shareType)
    },
  },
  methods: {
    async copyLink() {
      if (!this.shareData) return
      await writeClipboard(this.shareData.shareUrl)
      this.toast('链接已复制')
    },
    async copyPassword() {
      if (!this.shareData || !this.shareData.password) return
      await writeClipboard(this.shareData.password)
      this.toast('密码已复制')
    },
    async copyAll() {
      if (!this.shareData) return
      const text = buildShareCopyText(this.shareData)
      await writeClipboard(text)
      this.toast('分享信息已复制')
    },
    toast(msg) {
      if (this.$message) this.$message.success(msg)
    },
  },
}
</script>

<style scoped>
.success-body {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.success-tip {
  margin: 0 0 4px;
  font-size: 13px;
  color: #52525b;
}
.field-label {
  font-size: 13px;
  font-weight: 500;
  color: #3f3f46;
}
.copy-row {
  display: flex;
  gap: 8px;
  align-items: center;
}
.copy-row .el-input {
  flex: 1;
}
.meta-row {
  margin-top: 4px;
  font-size: 12px;
  color: #71717a;
}
</style>
