<template>
  <div class="user-account-menu" ref="root">
    <button
      type="button"
      class="user-trigger"
      :class="{ open: menuOpen }"
      :title="displayName"
      @click.stop="toggleMenu"
    >
      <span class="user-avatar">{{ avatarLetter }}</span>
      <span class="user-name" v-show="!collapsed">{{ displayName }}</span>
      <svg
        v-show="!collapsed"
        class="user-chevron"
        viewBox="0 0 24 24"
        width="14"
        height="14"
        fill="none"
        stroke="currentColor"
        stroke-width="2"
      >
        <path d="M6 9l6 6 6-6"/>
      </svg>
    </button>

    <div v-if="menuOpen" class="user-dropdown" @click.stop>
      <div class="user-dropdown-head">
        <div class="user-dropdown-name">{{ displayName }}</div>
        <div class="user-dropdown-email">{{ profile.email || '未设置邮箱' }}</div>
      </div>
      <button type="button" class="user-dropdown-item" @click="openProfile">个人信息</button>
      <button type="button" class="user-dropdown-item" @click="openPassword">修改密码</button>
      <button type="button" class="user-dropdown-item" @click="openEmail">修改邮箱</button>
      <button
        v-if="profile.isSuperAdmin"
        type="button"
        class="user-dropdown-item"
        @click="goAdmin"
      >系统管理</button>
      <button type="button" class="user-dropdown-item danger" @click="doLogout">退出登录</button>
    </div>

    <el-dialog title="个人信息" :visible.sync="profileVisible" width="420px" append-to-body>
      <div class="profile-rows">
        <div class="profile-row"><span>用户名</span><b>{{ profile.userName || '-' }}</b></div>
        <div class="profile-row"><span>昵称</span><b>{{ profile.nickName || '-' }}</b></div>
        <div class="profile-row"><span>邮箱</span><b>{{ profile.email || '未设置' }}</b></div>
        <div class="profile-row"><span>角色</span><b>{{ profile.isSuperAdmin ? '超级管理员' : '普通用户' }}</b></div>
      </div>
      <span slot="footer">
        <el-button type="primary" @click="profileVisible = false">关闭</el-button>
      </span>
    </el-dialog>

    <el-dialog title="修改密码" :visible.sync="pwdVisible" width="420px" append-to-body @closed="resetPwdForm">
      <el-form label-width="90px" size="small" @submit.native.prevent>
        <el-form-item label="当前密码">
          <el-input v-model="pwdForm.oldPassword" type="password" show-password autocomplete="current-password" />
        </el-form-item>
        <el-form-item label="新密码">
          <el-input v-model="pwdForm.newPassword" type="password" show-password autocomplete="new-password" placeholder="8～64 位，含字母和数字" />
        </el-form-item>
        <el-form-item label="确认密码">
          <el-input v-model="pwdForm.confirmPassword" type="password" show-password autocomplete="new-password" />
        </el-form-item>
      </el-form>
      <span slot="footer">
        <el-button @click="pwdVisible = false">取消</el-button>
        <el-button type="primary" :loading="pwdSaving" @click="submitPassword">保存</el-button>
      </span>
    </el-dialog>

    <el-dialog title="修改邮箱" :visible.sync="emailVisible" width="420px" append-to-body @closed="resetEmailForm">
      <el-form label-width="90px" size="small" @submit.native.prevent>
        <el-form-item label="当前邮箱">
          <el-input :value="profile.email || '未设置'" disabled />
        </el-form-item>
        <el-form-item label="新邮箱">
          <el-input v-model="emailForm.email" autocomplete="email" />
        </el-form-item>
        <el-form-item label="当前密码">
          <el-input v-model="emailForm.password" type="password" show-password autocomplete="current-password" />
        </el-form-item>
      </el-form>
      <span slot="footer">
        <el-button @click="emailVisible = false">取消</el-button>
        <el-button type="primary" :loading="emailSaving" @click="submitEmail">保存</el-button>
      </span>
    </el-dialog>
  </div>
</template>

<script>
import { getMe, logout, changePassword, changeEmail } from '@/api/auth'

export default {
  name: 'UserAccountMenu',
  props: {
    collapsed: { type: Boolean, default: false },
  },
  data() {
    return {
      menuOpen: false,
      profile: { userName: '', nickName: '', email: '', isSuperAdmin: false },
      profileVisible: false,
      pwdVisible: false,
      pwdSaving: false,
      pwdForm: { oldPassword: '', newPassword: '', confirmPassword: '' },
      emailVisible: false,
      emailSaving: false,
      emailForm: { email: '', password: '' },
    }
  },
  computed: {
    displayName() {
      return this.profile.nickName || this.profile.userName || '用户'
    },
    avatarLetter() {
      const name = this.displayName
      return name ? name.charAt(0).toUpperCase() : '?'
    },
  },
  mounted() {
    this.loadProfile()
    document.addEventListener('mousedown', this.onDocClick, true)
  },
  beforeDestroy() {
    document.removeEventListener('mousedown', this.onDocClick, true)
  },
  methods: {
    async loadProfile() {
      try {
        const data = await getMe()
        this.profile = {
          userName: (data && (data.userName || data.username)) || '',
          nickName: (data && data.nickName) || '',
          email: (data && data.email) || '',
          isSuperAdmin: !!(data && data.isSuperAdmin),
        }
        sessionStorage.setItem('auth_user', JSON.stringify(data || {}))
      } catch (_) {
        this.profile = { userName: '', nickName: '', email: '', isSuperAdmin: false }
      }
    },
    toggleMenu() {
      this.menuOpen = !this.menuOpen
    },
    onDocClick(e) {
      if (!this.menuOpen) return
      const root = this.$refs.root
      if (root && !root.contains(e.target)) {
        this.menuOpen = false
      }
    },
    openProfile() {
      this.menuOpen = false
      this.loadProfile()
      this.profileVisible = true
    },
    openPassword() {
      this.menuOpen = false
      this.pwdVisible = true
    },
    openEmail() {
      this.menuOpen = false
      this.emailVisible = true
    },
    goAdmin() {
      this.menuOpen = false
      this.$emit('nav-change', 'admin')
    },
    resetPwdForm() {
      this.pwdForm = { oldPassword: '', newPassword: '', confirmPassword: '' }
      this.pwdSaving = false
    },
    resetEmailForm() {
      this.emailForm = { email: '', password: '' }
      this.emailSaving = false
    },
    async submitPassword() {
      if (!this.pwdForm.oldPassword || !this.pwdForm.newPassword) {
        this.$message.warning('请填写完整')
        return
      }
      if (this.pwdForm.newPassword !== this.pwdForm.confirmPassword) {
        this.$message.warning('两次新密码不一致')
        return
      }
      this.pwdSaving = true
      try {
        await changePassword(this.pwdForm.oldPassword, this.pwdForm.newPassword)
        this.$message.success('密码已修改，请重新登录')
        this.pwdVisible = false
        sessionStorage.removeItem('auth_user')
        this.$router.push('/login')
      } catch (e) {
        this.$message.error(e.message || '修改失败')
      } finally {
        this.pwdSaving = false
      }
    },
    async submitEmail() {
      if (!this.emailForm.email || !this.emailForm.password) {
        this.$message.warning('请填写完整')
        return
      }
      this.emailSaving = true
      try {
        const data = await changeEmail(this.emailForm.password, this.emailForm.email.trim())
        this.profile.email = (data && data.email) || this.emailForm.email.trim()
        this.$message.success('邮箱已更新')
        this.emailVisible = false
        this.loadProfile()
      } catch (e) {
        this.$message.error(e.message || '修改失败')
      } finally {
        this.emailSaving = false
      }
    },
    doLogout() {
      this.menuOpen = false
      // 先清本地态并立刻跳登录，避免等 Redis/网络让用户以为按钮坏了
      sessionStorage.removeItem('auth_user')
      sessionStorage.setItem('jai_logging_out', '1')
      this.$router.replace('/login')
      logout()
        .catch(() => {})
        .finally(() => {
          // 稍后再清标记，避免退出瞬间其它请求 401 触发整页硬跳
          setTimeout(() => sessionStorage.removeItem('jai_logging_out'), 2000)
        })
    },
  },
}
</script>

<style scoped>
.user-account-menu {
  position: relative;
}
.user-trigger {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: #333;
  cursor: pointer;
  text-align: left;
}
.user-trigger:hover,
.user-trigger.open {
  background: #f3f4f6;
}
.user-avatar {
  width: 28px;
  height: 28px;
  border-radius: 50%;
  background: linear-gradient(135deg, #667eea, #764ba2);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  font-weight: 700;
  flex-shrink: 0;
}
.user-name {
  flex: 1;
  font-size: 13px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.user-chevron {
  color: #999;
  flex-shrink: 0;
}
.user-dropdown {
  position: absolute;
  left: 0;
  right: 0;
  bottom: calc(100% + 8px);
  background: #fff;
  border: 1px solid #e8e8ec;
  border-radius: 10px;
  box-shadow: 0 8px 24px rgba(0, 0, 0, 0.12);
  padding: 6px;
  z-index: 40;
}
.user-dropdown-head {
  padding: 8px 10px 10px;
  border-bottom: 1px solid #f0f0f0;
  margin-bottom: 4px;
}
.user-dropdown-name {
  font-size: 13px;
  font-weight: 600;
  color: #1a1a2e;
}
.user-dropdown-email {
  font-size: 12px;
  color: #888;
  margin-top: 2px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.user-dropdown-item {
  width: 100%;
  display: block;
  border: none;
  background: transparent;
  text-align: left;
  padding: 9px 10px;
  border-radius: 6px;
  font-size: 13px;
  color: #333;
  cursor: pointer;
}
.user-dropdown-item:hover {
  background: #f5f5f7;
}
.user-dropdown-item.danger {
  color: #e53e3e;
}
.profile-rows {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.profile-row {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  font-size: 14px;
  color: #666;
}
.profile-row b {
  color: #1a1a2e;
  font-weight: 600;
}
</style>
