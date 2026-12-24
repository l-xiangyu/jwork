<template>
  <div v-if="prompt" class="mcp-sampling-panel">
    <div class="title">
      MCP Sampling 确认
      <span class="phase">（{{ prompt.phase === 'response' ? '审核模型回复' : '审核采样请求' }}）</span>
    </div>
    <p v-if="prompt.systemPrompt" class="sys">System: {{ prompt.systemPrompt }}</p>
    <div v-if="prompt.phase !== 'response'" class="preview">
      <div v-for="(m, i) in (prompt.messagesPreview || [])" :key="i" class="msg-row">
        <strong>{{ m.role }}</strong>: {{ m.text }}
      </div>
      <el-input
        v-model="userText"
        type="textarea"
        :rows="3"
        placeholder="可选：改写用户提示后再接受"
      />
    </div>
    <div v-else class="preview">
      <el-input
        v-model="responseText"
        type="textarea"
        :rows="6"
        placeholder="模型草稿（可编辑后接受）"
      />
    </div>
    <div class="actions">
      <el-button size="small" type="primary" :loading="submitting" @click="submit('accept')">接受</el-button>
      <el-button size="small" @click="submit('decline')">拒绝</el-button>
      <el-button size="small" @click="submit('cancel')">取消</el-button>
    </div>
  </div>
</template>

<script>
import { answerMcpSampling } from '@/api/agent'

export default {
  name: 'McpSamplingPanel',
  props: {
    prompt: { type: Object, default: null },
  },
  data() {
    return {
      userText: '',
      responseText: '',
      submitting: false,
    }
  },
  watch: {
    prompt: {
      immediate: true,
      handler(p) {
        if (!p) return
        if (p.phase === 'response') {
          this.responseText = p.draftResponse || ''
        } else {
          const msgs = p.messagesPreview || []
          const lastUser = [...msgs].reverse().find((m) => m && m.role === 'user')
          this.userText = lastUser ? lastUser.text : ''
        }
      },
    },
  },
  methods: {
    async submit(action) {
      if (!this.prompt || !this.prompt.samplingId) return
      this.submitting = true
      try {
        const content = {}
        if (action === 'accept') {
          if (this.prompt.phase === 'response') {
            content.responseText = this.responseText
          } else {
            if (this.userText) content.userText = this.userText
            if (this.prompt.systemPrompt) content.systemPrompt = this.prompt.systemPrompt
          }
        }
        await answerMcpSampling(this.prompt.samplingId, action, content)
        this.$emit('done')
      } catch (e) {
        this.$message.error((e && e.message) || '提交失败')
      } finally {
        this.submitting = false
      }
    },
  },
}
</script>

<style scoped>
.mcp-sampling-panel {
  margin: 8px 12px;
  padding: 12px;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  background: #f8fafc;
}
.title {
  font-weight: 600;
  margin-bottom: 6px;
}
.phase {
  font-weight: 400;
  color: #666;
  font-size: 12px;
}
.sys {
  margin: 0 0 8px;
  color: #555;
  font-size: 13px;
}
.preview {
  margin-bottom: 8px;
}
.msg-row {
  margin-bottom: 6px;
  font-size: 13px;
  white-space: pre-wrap;
  word-break: break-word;
}
.actions {
  margin-top: 10px;
  display: flex;
  gap: 8px;
}
</style>
