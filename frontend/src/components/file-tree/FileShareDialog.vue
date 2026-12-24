<template>
  <!-- 对齐原版 Share/FileShareModal — 文件分享弹窗 -->
  <el-dialog
    :visible.sync="dialogVisible"
    title="分享文件"
    width="480px"
    :close-on-click-modal="false"
    data-testid="file-share-dialog"
    @closed="$emit('close')"
  >
    <div class="share-form">
      <p class="file-count" data-testid="file-share-count">已选择 {{ files.length }} 个文件</p>
      <ul class="file-preview-list">
        <li v-for="file in files.slice(0, 5)" :key="file.path">{{ file.name }}</li>
        <li v-if="files.length > 5" class="more-hint">…等 {{ files.length }} 个文件</li>
      </ul>

      <label class="field-label">分享方式</label>
      <div class="share-type-group" data-testid="file-share-type-group">
        <label
          v-for="opt in shareTypeOptions"
          :key="opt.value"
          class="share-type-option"
          :class="{ active: form.shareType === opt.value }"
        >
          <input v-model="form.shareType" type="radio" :value="opt.value" />
          <span>{{ opt.label }}</span>
        </label>
      </div>

      <div v-if="isPasswordProtected" class="password-field">
        <label class="field-label">访问密码</label>
        <div class="password-row">
          <el-input
            v-model="form.password"
            maxlength="20"
            placeholder="自动生成密码"
            data-testid="file-share-password-input"
            :disabled="loading"
          />
          <el-button size="small" :disabled="loading" @click="regeneratePassword">重新生成</el-button>
        </div>
      </div>
    </div>

    <span slot="footer" class="dialog-footer">
      <el-button :disabled="loading" @click="dialogVisible = false">取 消</el-button>
      <el-button
        type="primary"
        data-testid="file-share-submit"
        :loading="loading"
        @click="handleSubmit"
      >
        {{ loading ? '生成中…' : '生成分享链接' }}
      </el-button>
    </span>
  </el-dialog>
</template>

<script>
import { PROJECT_SHARE_TYPE_OPTIONS, ProjectShareType } from '@/constants/projectShare'
import { generateSharePassword } from '@/utils/projectShare'

export default {
  name: 'FileShareDialog',
  props: {
    visible: { type: Boolean, default: false },
    files: { type: Array, default: () => [] },
    projectName: { type: String, default: '' },
    loading: { type: Boolean, default: false },
  },
  data() {
    return {
      dialogVisible: false,
      shareTypeOptions: PROJECT_SHARE_TYPE_OPTIONS,
      form: {
        shareType: ProjectShareType.PasswordProtected,
        password: generateSharePassword(),
      },
    }
  },
  computed: {
    isPasswordProtected() {
      return this.form.shareType === ProjectShareType.PasswordProtected
    },
  },
  watch: {
    visible: {
      immediate: true,
      handler(val) {
        this.dialogVisible = val
        if (val) {
          this.form = {
            shareType: ProjectShareType.PasswordProtected,
            password: generateSharePassword(),
          }
        }
      },
    },
    dialogVisible(val) {
      this.$emit('update:visible', val)
    },
  },
  methods: {
    regeneratePassword() {
      this.form.password = generateSharePassword()
    },
    handleSubmit() {
      this.$emit('submit', {
        shareType: this.form.shareType,
        password: this.isPasswordProtected ? this.form.password : '',
        filePaths: this.files.map((f) => f.path),
      })
    },
  },
}
</script>

<style scoped>
.share-form {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.file-count {
  margin: 0;
  font-size: 13px;
  color: #52525b;
}
.file-preview-list {
  margin: 0;
  padding: 8px 12px;
  list-style: none;
  background: #fafafa;
  border: 1px solid #e8e8ec;
  border-radius: 8px;
  font-size: 12px;
  color: #3f3f46;
  max-height: 120px;
  overflow-y: auto;
}
.more-hint {
  color: #71717a;
}
.field-label {
  font-size: 13px;
  font-weight: 500;
  color: #3f3f46;
}
.share-type-group {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.share-type-option {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 10px;
  border: 1px solid #e8e8ec;
  border-radius: 8px;
  cursor: pointer;
}
.share-type-option.active {
  border-color: #3b82f6;
  background: #eff6ff;
}
.password-row {
  display: flex;
  gap: 8px;
  align-items: center;
}
.password-row .el-input {
  flex: 1;
}
</style>
