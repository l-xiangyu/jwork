<template>
  <div v-if="prompt" class="mcp-elicit-panel">
    <div class="title">MCP 需要确认（Elicitation）</div>
    <p class="msg">{{ prompt.message || '请确认' }}</p>
    <template v-if="prompt.mode === 'url'">
      <p class="url-line">
        <a :href="prompt.url" target="_blank" rel="noopener noreferrer">{{ prompt.url }}</a>
      </p>
      <div class="actions">
        <el-button size="small" type="primary" @click="submit('accept')">已完成 / 接受</el-button>
        <el-button size="small" @click="submit('decline')">拒绝</el-button>
        <el-button size="small" @click="submit('cancel')">取消</el-button>
      </div>
    </template>
    <template v-else>
      <el-input
        v-model="formJson"
        type="textarea"
        :rows="6"
        placeholder='表单 JSON，例如 {"name":"Alice"}'
      />
      <div class="actions">
        <el-button size="small" type="primary" :loading="submitting" @click="submitForm">提交</el-button>
        <el-button size="small" @click="submit('decline')">拒绝</el-button>
        <el-button size="small" @click="submit('cancel')">取消</el-button>
      </div>
    </template>
  </div>
</template>

<script>
import { answerMcpElicitation } from '@/api/agent'

export default {
  name: 'McpElicitationPanel',
  props: {
    prompt: { type: Object, default: null },
  },
  data() {
    return {
      formJson: '{}',
      submitting: false,
    }
  },
  watch: {
    prompt: {
      immediate: true,
      handler(p) {
        if (p && p.mode === 'form') {
          this.formJson = '{}'
        }
      },
    },
  },
  methods: {
    async submit(action, content) {
      if (!this.prompt || !this.prompt.elicitId) return
      this.submitting = true
      try {
        await answerMcpElicitation(this.prompt.elicitId, action, content || {})
        this.$emit('done')
      } catch (e) {
        this.$message.error((e && e.message) || '提交失败')
      } finally {
        this.submitting = false
      }
    },
    submitForm() {
      let content = {}
      try {
        content = JSON.parse(this.formJson || '{}')
      } catch (e) {
        this.$message.error('表单 JSON 无效')
        return
      }
      this.submit('accept', content)
    },
  },
}
</script>

<style scoped>
.mcp-elicit-panel {
  margin: 8px 12px;
  padding: 12px;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  background: #fafafa;
}
.title {
  font-weight: 600;
  margin-bottom: 6px;
}
.msg {
  margin: 0 0 8px;
  color: #333;
}
.url-line {
  word-break: break-all;
  margin: 0 0 10px;
}
.actions {
  margin-top: 10px;
  display: flex;
  gap: 8px;
}
</style>
