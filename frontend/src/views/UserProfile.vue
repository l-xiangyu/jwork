<template>
  <div class="user-profile-page">
    <div class="profile-header">
      <button class="back-btn" @click="$router.back()">← 返回</button>
      <h1>个人中心</h1>
    </div>
    <div class="profile-content">
      <div class="profile-card">
        <div class="avatar-section">
          <div class="avatar">{{ (user.userName || user.username || user.name || '?').charAt(0) }}</div>
          <div>
            <h3>{{ user.userName || user.username || user.name || '用户' }}</h3>
            <p>{{ user.email || 'admin@example.com' }}</p>
          </div>
        </div>
      </div>
      <div class="settings-section">
        <h3>设置</h3>
        <div class="setting-item">
          <span>API 提供商</span>
          <span class="setting-val">{{ providerInfo.provider || '未配置' }}</span>
        </div>
        <div class="setting-item">
          <span>默认模型</span>
          <span class="setting-val">{{ providerInfo.model || '未配置' }}</span>
        </div>
        <div class="setting-item">
          <span>登录设备</span>
          <span class="setting-val">当前设备</span>
        </div>
      </div>
      <div class="settings-section">
        <h3>安全</h3>
        <div class="setting-item">
          <span>修改密码</span>
          <button class="action-btn" @click="alert('待实现')">修改</button>
        </div>
        <div class="setting-item">
          <span>退出登录</span>
          <button class="action-btn danger" @click="logout">退出</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script>
import { logout as logoutApi } from '@/api/auth'

export default {
  name: 'UserProfile',
  data() {
    const user = JSON.parse(sessionStorage.getItem('auth_user') || localStorage.getItem('user') || '{}');
    const providerInfo = JSON.parse(localStorage.getItem('provider') || '{}');
    return { user, providerInfo };
  },
  methods: {
    logout() {
      sessionStorage.removeItem('auth_user')
      sessionStorage.setItem('jai_logging_out', '1')
      this.$router.replace('/login')
      logoutApi()
        .catch(() => {})
        .finally(() => {
          setTimeout(() => sessionStorage.removeItem('jai_logging_out'), 2000)
        })
    }
  }
};
</script>

<style scoped>
.user-profile-page { min-height:100vh; background:#f5f5f7; }
.profile-header { background:#fff; padding:16px 24px; display:flex; align-items:center; gap:16px; border-bottom:1px solid #eee; }
.back-btn { background:none; border:none; color:#667eea; cursor:pointer; font-size:14px; }
.profile-header h1 { margin:0; font-size:20px; color:#1a1a2e; }
.profile-content { max-width:640px; margin:24px auto; padding:0 16px; }
.profile-card { background:#fff; border-radius:12px; padding:24px; margin-bottom:16px; }
.avatar-section { display:flex; align-items:center; gap:16px; }
.avatar { width:56px; height:56px; border-radius:50%; background:linear-gradient(135deg,#667eea,#764ba2); color:#fff; display:flex; align-items:center; justify-content:center; font-size:24px; font-weight:700; }
.avatar-section h3 { margin:0 0 4px; color:#1a1a2e; }
.avatar-section p { margin:0; color:#888; font-size:14px; }
.settings-section { background:#fff; border-radius:12px; padding:24px; margin-bottom:16px; }
.settings-section h3 { margin:0 0 16px; color:#1a1a2e; font-size:16px; }
.setting-item { display:flex; justify-content:space-between; align-items:center; padding:12px 0; border-bottom:1px solid #f0f0f0; }
.setting-item:last-child { border-bottom:none; }
.setting-val { color:#888; font-size:14px; }
.action-btn { padding:6px 16px; border:1px solid #ddd; border-radius:6px; background:#fff; cursor:pointer; font-size:13px; }
.action-btn.danger { border-color:#e74c3c; color:#e74c3c; }
</style>
