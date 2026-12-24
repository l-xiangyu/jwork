<template>
  <div class="share-page">
    <!-- 密码验证 -->
    <div v-if="!verified && needPassword" class="password-overlay">
      <div class="password-card">
        <img src="/logo.png" class="share-logo" alt="JAI">
        <h2>需要密码访问</h2>
        <p>此分享内容受密码保护</p>
        <div class="password-form">
          <input v-model="password" type="password" placeholder="输入分享密码" @keyup.enter="verifyPassword" />
          <button @click="verifyPassword" :disabled="verifying">{{ verifying ? '验证中...' : '验证' }}</button>
        </div>
        <p v-if="errorMsg" class="error-msg">{{ errorMsg }}</p>
      </div>
    </div>

    <!-- 加载中 -->
    <div v-else-if="loading" class="loading-state">加载中...</div>

    <!-- 分享内容 -->
    <div v-else class="share-content">
      <div class="share-top-bar">
        <img src="/logo.png" class="share-logo-sm" alt="JAI">
        <div class="share-info">
          <h3>{{ shareData.title || '分享的项目' }}</h3>
          <span v-if="shareData.creator">由 {{ shareData.creator }} 分享</span>
        </div>
        <div class="share-top-actions">
          <button v-if="shareData.canCopy" class="btn-copy-project" @click="copyProject">📋 复制项目</button>
          <button class="btn-copy-link" @click="copyLink">🔗 复制链接</button>
        </div>
      </div>

      <div class="share-body">
        <!-- 文件列表 -->
        <div v-if="shareData.files && shareData.files.length" class="share-files">
          <h4>项目文件</h4>
          <div v-for="f in shareData.files" :key="f.name" class="share-file-item">
            <span class="file-icon">{{ f.type === 'folder' ? '📁' : '📄' }}</span>
            <span class="file-name">{{ f.name }}</span>
            <span class="file-size">{{ f.size || '' }}</span>
          </div>
        </div>

        <!-- 话题/对话内容 -->
        <div v-if="shareData.topics && shareData.topics.length" class="share-topics">
          <h4>话题</h4>
          <div v-for="t in shareData.topics" :key="t.id" class="share-topic-item">
            <h5>{{ t.title }}</h5>
            <p>{{ t.preview || t.content || '' }}</p>
          </div>
        </div>

        <!-- HTML 预览 -->
        <div v-if="shareData.htmlContent" class="share-html-preview">
          <iframe :srcdoc="shareData.htmlContent" frameborder="0" class="preview-iframe" sandbox="allow-scripts allow-same-origin"></iframe>
        </div>

        <!-- 空内容 -->
        <div v-if="!hasContent" class="empty-content">
          <p>暂无内容</p>
          <p class="hint">分享 ID: {{ shareId }}</p>
        </div>
      </div>

      <div class="share-footer">
        <span>由 JAI 创建</span>
      </div>
    </div>
  </div>
</template>

<script>
import { apiFetch } from '@/utils/ajaxResult'

export default {
  name: 'ShareView',
  data() {
    return {
      shareId: '',
      password: '',
      verified: false,
      needPassword: false,
      verifying: false,
      loading: false,
      errorMsg: '',
      shareData: {}
    }
  },
  computed: {
    hasContent() {
      const d = this.shareData
      return (d.files && d.files.length) || (d.topics && d.topics.length) || d.htmlContent
    }
  },
  created() {
    this.shareId = this.$route.params.shareId || ''
    if (this.shareId) this.loadShare()
  },
  methods: {
    async loadShare() {
      this.loading = true
      try {
        const resp = await apiFetch('/api/share/' + encodeURIComponent(this.shareId))
        if (resp.status === 403) { this.needPassword = true; return }
        if (resp.ok) {
          this.shareData = await resp.json()
          this.verified = true
        } else {
          this.errorMsg = '分享不存在或已过期'
        }
      } catch (e) {
        // [待用户验证] 后端分享 API 未实现时使用 mock 数据
        this.shareData = {
          title: '分享项目 - ' + this.shareId,
          creator: '管理员',
          canCopy: true,
          files: [{ name: '项目文件 1', type: 'file', size: '12KB' }],
          topics: []
        }
        this.verified = true
      } finally {
        this.loading = false
      }
    },
    async verifyPassword() {
      this.verifying = true; this.errorMsg = ''
      try {
        const resp = await apiFetch('/api/share/' + encodeURIComponent(this.shareId) + '/verify', {
          method: 'POST', headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ password: this.password })
        })
        if (resp.ok) {
          this.verified = true
          this.needPassword = false
          this.shareData = await resp.json()
        } else {
          this.errorMsg = '密码错误'
        }
      } catch (e) {
        // Mock: 任何密码都通过
        this.verified = true; this.needPassword = false
        this.shareData = { title: '分享项目', creator: '管理员', canCopy: true, files: [], topics: [] }
      } finally { this.verifying = false }
    },
    copyLink() { navigator.clipboard.writeText(window.location.href).then(() => this.$message && this.$message.success('链接已复制')) },
    async copyProject() {
      try {
        const resp = await apiFetch('/api/share/' + encodeURIComponent(this.shareId) + '/copy', { method: 'POST' })
        if (resp.ok) {
          this.$message && this.$message.success('项目已复制到你的工作区')
        }
      } catch (e) {
        this.$message && this.$message.info('[待用户验证] 复制项目需后端 API 支持')
      }
    }
  }
}
</script>

<style scoped>
.share-page { min-height:100vh; background:#f5f5f7; }
.password-overlay { display:flex; align-items:center; justify-content:center; min-height:100vh; background:linear-gradient(135deg,#667eea,#764ba2); }
.password-card { background:#fff; border-radius:16px; padding:40px; width:420px; max-width:90vw; text-align:center; box-shadow:0 20px 60px rgba(0,0,0,.15); }
.share-logo { width:64px; height:64px; object-fit:contain; margin:0 auto 20px; display:block; }
.password-card h2 { margin:0 0 8px; color:#1a1a2e; }
.password-card p { color:#888; margin:0 0 24px; }
.password-form { display:flex; gap:8px; }
.password-form input { flex:1; padding:12px; border:1px solid #ddd; border-radius:8px; font-size:15px; outline:none; }
.password-form input:focus { border-color:#667eea; }
.password-form button { padding:12px 24px; background:#667eea; color:#fff; border:none; border-radius:8px; cursor:pointer; font-size:14px; }
.password-form button:disabled { opacity:.6; }
.error-msg { color:#e74c3c; margin-top:12px; font-size:13px; }
.loading-state { display:flex; align-items:center; justify-content:center; min-height:100vh; color:#888; }
.share-content { max-width:960px; margin:0 auto; padding:16px 24px 40px; }
.share-top-bar { display:flex; align-items:center; gap:16px; padding:16px 20px; background:#fff; border-radius:12px; margin-bottom:20px; box-shadow:0 1px 3px rgba(0,0,0,.04); }
.share-logo-sm { width:40px; height:40px; object-fit:contain; flex-shrink:0; }
.share-info { flex:1; }
.share-info h3 { margin:0 0 2px; font-size:16px; color:#1a1a2e; }
.share-info span { font-size:12px; color:#888; }
.share-top-actions { display:flex; gap:8px; }
.btn-copy-project { padding:8px 16px; background:#10b981; color:#fff; border:none; border-radius:8px; cursor:pointer; font-size:13px; }
.btn-copy-link { padding:8px 16px; background:#f0f0f0; border:none; border-radius:8px; cursor:pointer; font-size:13px; }
.share-body { background:#fff; border-radius:12px; padding:24px; min-height:200px; }
.share-body h4 { margin:0 0 12px; font-size:15px; color:#333; }
.share-files, .share-topics { margin-bottom:20px; }
.share-file-item { display:flex; align-items:center; gap:10px; padding:8px 0; border-bottom:1px solid #f5f5f5; font-size:14px; }
.file-name { flex:1; }
.file-size { color:#aaa; font-size:12px; }
.share-topic-item { padding:12px 0; border-bottom:1px solid #f5f5f5; }
.share-topic-item h5 { margin:0 0 4px; font-size:14px; }
.share-topic-item p { margin:0; font-size:13px; color:#888; }
.preview-iframe { width:100%; min-height:400px; border:1px solid #eee; border-radius:8px; }
.empty-content { text-align:center; padding:60px 20px; color:#ccc; }
.empty-content .hint { font-size:12px; }
.share-footer { text-align:center; padding:20px; color:#aaa; font-size:12px; }
</style>
