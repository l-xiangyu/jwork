<template>
  <el-dialog
    :visible.sync="dialogVisible"
    title="分享项目"
    width="480px"
    :close-on-click-modal="false"
    data-testid="project-share-dialog"
    @closed="$emit('close')"
  >
    <div class="share-form">
      <p class="share-project-name" data-testid="project-share-name">{{ projectName }}</p>

      <label class="field-label">分享方式</label>
      <div class="share-type-group" data-testid="project-share-type-group">
        <label
          v-for="opt in shareTypeOptions"
          :key="opt.value"
          class="share-type-option"
          :class="{ active: form.shareType === opt.value }"
        >
          <input
            v-model="form.shareType"
            type="radio"
            :value="opt.value"
            :data-testid="'project-share-type-' + opt.value"
          />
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
            data-testid="project-share-password-input"
            :disabled="loading"
          />
          <el-button
            size="small"
            data-testid="project-share-regenerate-password"
            :disabled="loading"
            @click="regeneratePassword"
          >
            重新生成
          </el-button>
        </div>
      </div>

      <div v-if="isOrganization" class="org-hint">
        仅组织内成员可通过链接访问此项目。
      </div>
      <div v-if="isPublic" class="org-hint">
        任何拥有链接的人均可访问此项目。
      </div>
    </div>

    <span slot="footer" class="dialog-footer">
      <el-button :disabled="loading" @click="dialogVisible = false">取 消</el-button>
      <el-button
        type="primary"
        data-testid="project-share-submit"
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
  name: 'ProjectShareDialog',
  props: {
    visible: { type: Boolean, default: false },
    projectName: { type: String, default: '' },
    loading: { type: Boolean, default: false },
  },
  data() {
    return {
      shareTypeOptions: PROJECT_SHARE_TYPE_OPTIONS,
      form: {
        shareType: ProjectShareType.PasswordProtected,
        password: generateSharePassword(),
      },
    }
  },
  computed: {
    dialogVisible: {
      get() { return this.visible },
      set(v) { if (!v) this.$emit('update:visible', false) },
    },
    isPasswordProtected() {
      return this.form.shareType === ProjectShareType.PasswordProtected
    },
    isOrganization() {
      return this.form.shareType === ProjectShareType.Organization
    },
    isPublic() {
      return this.form.shareType === ProjectShareType.Public
    },
  },
  watch: {
    visible(val) {
      if (val) {
        this.form = {
          shareType: ProjectShareType.PasswordProtected,
          password: generateSharePassword(),
        }
      }
    },
    'form.shareType'(type) {
      if (type === ProjectShareType.PasswordProtected && !this.form.password) {
        this.form.password = generateSharePassword()
      }
    },
  },
  methods: {
    regeneratePassword() {
      this.form.password = generateSharePassword()
    },
    handleSubmit() {
      this.$emit('submit', {
        shareType: this.form.shareType,
        password: this.form.password,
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
.share-project-name {
  margin: 0;
  font-size: 14px;
  font-weight: 600;
  color: #18181b;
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
  padding: 10px 12px;
  border: 1px solid #e4e4e7;
  border-radius: 8px;
  cursor: pointer;
  font-size: 14px;
  color: #18181b;
}
.share-type-option.active {
  border-color: #3b82f6;
  background: #eff6ff;
}
.share-type-option input {
  margin: 0;
}
.password-row {
  display: flex;
  gap: 8px;
  align-items: center;
}
.password-row .el-input {
  flex: 1;
}
.org-hint {
  font-size: 12px;
  color: #71717a;
  line-height: 18px;
}
</style>
