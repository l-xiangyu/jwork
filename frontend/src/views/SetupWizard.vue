<template>
  <div class="setup-page">
    <div class="setup-card">
      <h1>初始化设置</h1>
      <div class="steps-bar">
        <span v-for="(s,i) in steps" :key="i" class="step-dot" :class="{active:step===i,done:step>i}">{{ s }}</span>
      </div>
      <div v-if="step===0" class="step-panel">
        <h2>第一步：配置 AI 供应商</h2>
        <div class="form-group"><label>API 提供商</label><select v-model="form.provider"><option value="anthropic">Anthropic (Claude)</option><option value="openai">OpenAI</option></select></div>
        <div class="form-group"><label>API Key</label><input v-model="form.apiKey" type="password" placeholder="sk-..." /></div>
        <div class="form-group"><label>Base URL（可选）</label><input v-model="form.baseUrl" placeholder="https://api.anthropic.com" /></div>
        <button class="step-btn" @click="next">下一步</button>
      </div>
      <div v-if="step===1" class="step-panel">
        <h2>第二步：配置模型</h2>
        <div class="form-group"><label>默认模型</label><select v-model="form.model"><option value="claude-opus-4-8">Claude Opus 4.8</option><option value="claude-sonnet-4-6">Claude Sonnet 4.6</option><option value="gpt-4o">GPT-4o</option></select></div>
        <p class="step-hint">后续可在管理面板中修改</p>
        <button class="step-btn" @click="next">下一步</button>
      </div>
      <div v-if="step===2" class="step-panel">
        <h2>第三步：创建默认员工</h2>
        <div class="form-group"><label>员工名称</label><input v-model="form.employeeName" placeholder="通用助手" /></div>
        <p class="step-hint">员工即 AI Agent，帮助完成各类任务</p>
        <button class="step-btn primary" @click="finish">完成设置</button>
      </div>
    </div>
  </div>
</template>

<script>
export default {
  name: 'SetupWizard',
  data() { return {
    step: 0, steps: ['供应商', '模型', '员工'],
    form: { provider: 'anthropic', apiKey: '', baseUrl: '', model: 'claude-sonnet-4-6', employeeName: '通用助手' }
  }; },
  methods: {
    next() { if (this.step<2) this.step++; },
    finish() {
      localStorage.setItem('setup_complete', 'true');
      localStorage.setItem('provider', JSON.stringify(this.form));
      this.$router.push('/');
    }
  }
};
</script>

<style scoped>
.setup-page { display:flex; align-items:center; justify-content:center; min-height:100vh; background:#f5f5f7; }
.setup-card { background:#fff; border-radius:16px; padding:40px; width:520px; max-width:90vw; box-shadow:0 4px 24px rgba(0,0,0,.08); }
.setup-card h1 { text-align:center; margin:0 0 24px; color:#1a1a2e; }
.steps-bar { display:flex; justify-content:center; gap:40px; margin-bottom:32px; }
.step-dot { width:32px; height:32px; border-radius:50%; background:#eee; color:#999; display:flex; align-items:center; justify-content:center; font-size:13px; font-weight:600; }
.step-dot.active { background:#667eea; color:#fff; }
.step-dot.done { background:#4caf50; color:#fff; }
.step-panel h2 { font-size:18px; margin:0 0 20px; color:#333; }
.step-hint { color:#999; font-size:13px; margin:12px 0; }
.form-group { margin-bottom:16px; }
.form-group label { display:block; font-size:13px; color:#555; margin-bottom:6px; }
.form-group input, .form-group select { width:100%; padding:10px 14px; border:1px solid #ddd; border-radius:8px; font-size:15px; outline:none; box-sizing:border-box; }
.step-btn { width:100%; padding:12px; background:#667eea; color:#fff; border:none; border-radius:8px; font-size:15px; cursor:pointer; margin-top:8px; }
.step-btn.primary { background:linear-gradient(135deg,#667eea,#764ba2); }
</style>
