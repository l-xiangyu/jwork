<template>
  <div class="login-page">
    <div class="login-card">
      <div class="login-header">
        <img src="/logo.png" class="login-logo" alt="JAI">
        <h1>JAI</h1>
        <p>{{ headerSub }}</p>
      </div>

      <div v-if="mode === 'login'" class="login-form">
        <div class="form-group">
          <label>用户名</label>
          <input v-model="userName" type="text" placeholder="请输入用户名" autocomplete="username" />
        </div>
        <div class="form-group">
          <label>密码</label>
          <input v-model="password" type="password" placeholder="请输入密码" autocomplete="current-password" @keyup.enter="doLogin" />
        </div>
        <p v-if="errorMsg" class="error-msg">{{ errorMsg }}</p>
        <button class="login-btn" :disabled="loading" @click="doLogin">
          {{ loading ? '登录中...' : '登录' }}
        </button>
        <p class="switch-mode">
          <a href="#" @click.prevent="switchMode('forgot')">忘记密码</a>
          <template v-if="registerEnabled">
            <span class="switch-sep">·</span>
            还没有账号？<a href="#" @click.prevent="switchMode('register')">立即注册</a>
          </template>
        </p>
      </div>

      <div v-else-if="mode === 'forgot'" class="login-form">
        <div class="form-group">
          <label>注册邮箱</label>
          <input v-model="forgotEmail" type="email" placeholder="账号绑定的邮箱" autocomplete="email" />
        </div>
        <div class="form-group">
          <label>新密码</label>
          <input v-model="forgotPassword" type="password" placeholder="8～64 位，含字母和数字" autocomplete="new-password" />
        </div>
        <div class="form-group captcha-row">
          <div class="captcha-input">
            <label>图形验证码</label>
            <input v-model="captchaCode" type="text" placeholder="计算结果" />
          </div>
          <button type="button" class="captcha-btn" :disabled="captchaLoading" @click="refreshCaptcha">
            {{ captchaText || '获取' }}
          </button>
        </div>
        <div class="form-group otp-row">
          <div class="otp-input">
            <label>邮箱验证码</label>
            <input v-model="emailCode" type="text" placeholder="6 位数字" />
          </div>
          <button type="button" class="otp-btn" :disabled="sendCodeLoading || sendCodeCooldown > 0" @click="sendForgotCode">
            {{ sendCodeCooldown > 0 ? sendCodeCooldown + 's' : (sendCodeLoading ? '发送中...' : '发送验证码') }}
          </button>
        </div>
        <p v-if="errorMsg" class="error-msg">{{ errorMsg }}</p>
        <button class="login-btn" :disabled="loading" @click="doForgotReset">
          {{ loading ? '提交中...' : '重置密码' }}
        </button>
        <p class="switch-mode">
          <a href="#" @click.prevent="switchMode('login')">返回登录</a>
        </p>
      </div>

      <div v-else class="login-form">
        <div class="form-group">
          <label>用户名</label>
          <input v-model="regUsername" type="text" placeholder="3-32 位字母数字下划线" autocomplete="username" />
        </div>
        <div class="form-group">
          <label>邮箱</label>
          <input v-model="regEmail" type="email" placeholder="用于接收验证码" autocomplete="email" />
        </div>
        <div class="form-group">
          <label>密码</label>
          <input v-model="regPassword" type="password" placeholder="至少 8 位" autocomplete="new-password" />
        </div>
        <div class="form-group captcha-row">
          <div class="captcha-input">
            <label>图形验证码</label>
            <input v-model="captchaCode" type="text" placeholder="计算结果" />
          </div>
          <button type="button" class="captcha-btn" :disabled="captchaLoading" @click="refreshCaptcha">
            {{ captchaText || '获取' }}
          </button>
        </div>
        <div class="form-group otp-row">
          <div class="otp-input">
            <label>邮箱验证码</label>
            <input v-model="emailCode" type="text" placeholder="6 位数字" />
          </div>
          <button type="button" class="otp-btn" :disabled="sendCodeLoading || sendCodeCooldown > 0" @click="sendCode">
            {{ sendCodeCooldown > 0 ? sendCodeCooldown + 's' : (sendCodeLoading ? '发送中...' : '发送验证码') }}
          </button>
        </div>
        <p v-if="errorMsg" class="error-msg">{{ errorMsg }}</p>
        <button class="login-btn" :disabled="loading" @click="doRegister">
          {{ loading ? '注册中...' : '注册' }}
        </button>
        <p class="switch-mode">
          已有账号？<a href="#" @click.prevent="switchMode('login')">返回登录</a>
        </p>
      </div>
    </div>
  </div>
</template>

<script>
import {
  login,
  register,
  getCaptcha,
  sendRegisterCode,
  getRegisterEnabled,
  sendForgotPasswordCode,
  resetForgotPassword,
} from '@/api/auth'

export default {
  name: 'LoginPage',
  data() {
    return {
      mode: 'login',
      userName: '',
      password: '',
      regUsername: '',
      regEmail: '',
      regPassword: '',
      forgotEmail: '',
      forgotPassword: '',
      captchaId: '',
      captchaCode: '',
      captchaText: '',
      captchaLoading: false,
      emailCode: '',
      sendCodeLoading: false,
      sendCodeCooldown: 0,
      registerEnabled: false,
      loading: false,
      errorMsg: '',
    }
  },
  computed: {
    headerSub() {
      if (this.mode === 'register') return '创建账号，加入 JAI'
      if (this.mode === 'forgot') return '通过邮箱验证码重置密码'
      return '欢迎回来，开启智能协作'
    },
  },
  async created() {
    try {
      const res = await getRegisterEnabled()
      this.registerEnabled = !!(res && res.enabled)
    } catch (_) {
      this.registerEnabled = false
    }
  },
  beforeDestroy() {
    if (this._cooldownTimer) clearInterval(this._cooldownTimer)
  },
  methods: {
    switchMode(mode) {
      this.mode = mode
      this.errorMsg = ''
      this.emailCode = ''
      this.captchaCode = ''
      if ((mode === 'register' || mode === 'forgot') && !this.captchaId) {
        this.refreshCaptcha()
      } else if (mode === 'register' || mode === 'forgot') {
        this.refreshCaptcha()
      }
    },
    async refreshCaptcha() {
      this.captchaLoading = true
      try {
        const data = await getCaptcha()
        this.captchaId = data.captchaId || data.id || ''
        this.captchaText = data.question || data.expression || '刷新'
      } catch (e) {
        this.errorMsg = e.message || '获取验证码失败'
      } finally {
        this.captchaLoading = false
      }
    },
    startCooldown(seconds) {
      if (this._cooldownTimer) clearInterval(this._cooldownTimer)
      this.sendCodeCooldown = seconds
      this._cooldownTimer = setInterval(() => {
        this.sendCodeCooldown -= 1
        if (this.sendCodeCooldown <= 0) {
          clearInterval(this._cooldownTimer)
          this._cooldownTimer = null
        }
      }, 1000)
    },
    async sendCode() {
      if (!this.regEmail) {
        this.errorMsg = '请先填写邮箱'
        return
      }
      if (!this.captchaId || !this.captchaCode) {
        this.errorMsg = '请先完成图形验证码'
        return
      }
      this.sendCodeLoading = true
      this.errorMsg = ''
      try {
        await sendRegisterCode(this.regEmail.trim(), this.captchaId, this.captchaCode.trim())
        this.startCooldown(60)
        this.refreshCaptcha()
        this.captchaCode = ''
      } catch (e) {
        this.errorMsg = e.message || '发送失败'
        this.refreshCaptcha()
      } finally {
        this.sendCodeLoading = false
      }
    },
    async sendForgotCode() {
      if (!this.forgotEmail) {
        this.errorMsg = '请先填写邮箱'
        return
      }
      if (!this.captchaId || !this.captchaCode) {
        this.errorMsg = '请先完成图形验证码'
        return
      }
      this.sendCodeLoading = true
      this.errorMsg = ''
      try {
        await sendForgotPasswordCode(this.forgotEmail.trim(), this.captchaId, this.captchaCode.trim())
        this.startCooldown(60)
        this.refreshCaptcha()
        this.captchaCode = ''
      } catch (e) {
        this.errorMsg = e.message || '发送失败'
        this.refreshCaptcha()
      } finally {
        this.sendCodeLoading = false
      }
    },
    async doLogin() {
      if (!this.userName || !this.password) {
        this.errorMsg = '请输入用户名和密码'
        return
      }
      this.loading = true
      this.errorMsg = ''
      try {
        const user = await login(this.userName.trim(), this.password)
        sessionStorage.setItem('auth_user', JSON.stringify(user || {}))
        this.$router.replace('/')
      } catch (e) {
        this.errorMsg = e.message || '登录失败'
      } finally {
        this.loading = false
      }
    },
    async doRegister() {
      if (!this.regUsername || !this.regEmail || !this.regPassword || !this.emailCode) {
        this.errorMsg = '请填写完整注册信息'
        return
      }
      this.loading = true
      this.errorMsg = ''
      try {
        await register(
          this.regUsername.trim(),
          this.regEmail.trim(),
          this.regPassword,
          this.emailCode.trim(),
        )
        this.mode = 'login'
        this.userName = this.regUsername.trim()
        this.password = ''
        this.errorMsg = ''
        this.$message.success('注册成功，请登录')
      } catch (e) {
        this.errorMsg = e.message || '注册失败'
      } finally {
        this.loading = false
      }
    },
    async doForgotReset() {
      if (!this.forgotEmail || !this.forgotPassword || !this.emailCode) {
        this.errorMsg = '请填写邮箱、新密码和验证码'
        return
      }
      this.loading = true
      this.errorMsg = ''
      try {
        await resetForgotPassword(
          this.forgotEmail.trim(),
          this.emailCode.trim(),
          this.forgotPassword,
        )
        this.mode = 'login'
        this.password = ''
        this.forgotPassword = ''
        this.emailCode = ''
        this.errorMsg = ''
        this.$message.success('密码已重置，请使用新密码登录')
      } catch (e) {
        this.errorMsg = e.message || '重置失败'
      } finally {
        this.loading = false
      }
    },
  },
}
</script>

<style scoped>
.login-page { display:flex; align-items:center; justify-content:center; min-height:100vh; background:linear-gradient(135deg,#667eea 0%,#764ba2 100%); }
.login-card { background:#fff; border-radius:12px; padding:40px; width:400px; max-width:90vw; box-shadow:0 20px 60px rgba(0,0,0,.15); }
.login-header { text-align:center; margin-bottom:30px; }
.login-logo { width:60px; height:60px; object-fit:contain; margin:0 auto 16px; display:block; }
.login-header h1 { font-size:24px; color:#1a1a2e; margin:0 0 8px; }
.login-header p { color:#888; margin:0; }
.form-group { margin-bottom:16px; }
.form-group label { display:block; font-size:13px; color:#555; margin-bottom:6px; font-weight:500; }
.form-group input { width:100%; padding:10px 14px; border:1px solid #ddd; border-radius:8px; font-size:15px; outline:none; transition:border .2s; box-sizing:border-box; }
.form-group input:focus { border-color:#667eea; }
.captcha-row, .otp-row { display:flex; gap:10px; align-items:flex-end; }
.captcha-input, .otp-input { flex:1; }
.captcha-btn, .otp-btn { padding:10px 12px; border:1px solid #667eea; border-radius:8px; background:#fff; color:#667eea; font-size:13px; cursor:pointer; white-space:nowrap; margin-bottom:0; flex-shrink:0; }
.captcha-btn:disabled, .otp-btn:disabled { opacity:.5; cursor:not-allowed; }
.error-msg { color:#e53e3e; font-size:13px; margin:0 0 12px; }
.login-btn { width:100%; padding:12px; background:linear-gradient(135deg,#667eea,#764ba2); color:#fff; border:none; border-radius:8px; font-size:16px; cursor:pointer; transition:opacity .2s; }
.login-btn:disabled { opacity:.6; cursor:not-allowed; }
.switch-mode { text-align:center; color:#888; font-size:13px; margin-top:16px; }
.switch-mode a { color:#667eea; text-decoration:none; }
.switch-sep { margin:0 6px; color:#ccc; }
</style>
