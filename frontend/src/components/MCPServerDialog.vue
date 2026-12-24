<template>
  <el-dialog
    :title="isEdit ? '编辑 MCP 服务器' : '添加 MCP 服务器'"
    :visible.sync="dialogVisible"
    width="560px"
    custom-class="mcp-server-dialog"
    @close="handleClose"
  >
    <el-form ref="formRef" :model="form" :rules="rules" label-position="top" size="small" class="mcp-form">
      <el-form-item label="名称" prop="name">
        <el-input
          v-model="form.name"
          :disabled="isEdit"
          placeholder="如 my-mcp-server"
          maxlength="64"
          show-word-limit
        />
      </el-form-item>

      <!-- Stdio UI 隐藏：SHOW_STDIO_UI=false，逻辑保留便于日后放开 -->
      <el-form-item v-if="SHOW_STDIO_UI" label="类型">
        <el-radio-group v-model="form.type">
          <el-radio label="http">HTTP</el-radio>
          <el-radio label="stdio">Stdio</el-radio>
        </el-radio-group>
      </el-form-item>

      <el-form-item v-if="form.type === 'http' || !SHOW_STDIO_UI" label="服务地址" prop="url">
        <el-input
          v-model="form.url"
          placeholder="https://example.com/mcp"
        />
        <p class="field-hint">填写完整 HTTP MCP 地址（含路径）。鉴权可用下方 Headers 或测试后走 OAuth。</p>
      </el-form-item>

      <el-form-item v-if="SHOW_STDIO_UI && form.type === 'stdio'" label="命令" prop="command">
        <el-input
          v-model="form.command"
          placeholder="npx -y @modelcontextprotocol/server-filesystem /path"
        />
      </el-form-item>

      <el-form-item v-if="form.type === 'http' || !SHOW_STDIO_UI" label="Headers（可选）">
        <p v-if="isEdit" class="field-hint edit-headers-hint">
          编辑时不回填已有 Headers；留空则不修改，填写则覆盖。
        </p>
        <div class="header-rows">
          <div v-for="(row, idx) in headerRows" :key="idx" class="header-row">
            <el-input v-model="row.key" placeholder="Header 名，如 Authorization" class="header-key" />
            <el-input v-model="row.value" placeholder="值，如 Bearer xxx" class="header-val" />
            <button type="button" class="btn-icon" title="删除" @click="removeHeaderRow(idx)">×</button>
          </div>
          <button type="button" class="btn-link" @click="addHeaderRow">+ 添加 Header</button>
        </div>
      </el-form-item>
    </el-form>

    <div v-if="!isEdit" class="import-area">
      <button type="button" class="btn-link" @click="showImport = !showImport">
        {{ showImport ? '收起 JSON 导入' : '从 JSON 导入' }}
      </button>
      <div v-if="showImport" class="import-form">
        <p class="import-hint">
          格式对齐常见 MCP 客户端的 <code>mcpServers</code>：
          外层固定 <code>{"mcpServers":{...}}</code>；
          HTTP 填 <code>type</code> + <code>url</code>（可加 <code>headers</code>）。
        </p>
        <el-input
          type="textarea"
          :rows="8"
          v-model="importJson"
          :placeholder="importPlaceholder"
        />
        <el-button
          size="small"
          type="success"
          class="import-btn"
          :loading="importing"
          @click="importServers"
        >导入</el-button>
      </div>
    </div>

    <span slot="footer" class="dialog-footer">
      <el-button @click="handleClose">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submit">
        {{ isEdit ? '保存' : '添加' }}
      </el-button>
    </span>
  </el-dialog>
</template>

<script>
import { apiFetch, isAjaxSuccess, getAjaxError, getAjaxData } from '@/utils/ajaxResult'

/** 前端开关：隐藏 Stdio 入口；设为 true 可重新放出（不删逻辑） */
const SHOW_STDIO_UI = false

export default {
  name: 'MCPServerDialog',
  props: {
    visible: { type: Boolean, default: false },
    /** 编辑对象；null/undefined 为创建模式 */
    server: { type: Object, default: null },
  },
  emits: ['close', 'changed'],
  data() {
    return {
      SHOW_STDIO_UI,
      saving: false,
      importing: false,
      showImport: false,
      importJson: '',
      headerRows: [{ key: '', value: '' }],
      form: {
        name: '',
        type: 'http',
        url: '',
        command: '',
      },
      importPlaceholder: [
        '{',
        '  "mcpServers": {',
        '    "example": {',
        '      "type": "http",',
        '      "url": "https://example.com/mcp",',
        '      "headers": {',
        '        "Authorization": "Bearer YOUR_TOKEN"',
        '      }',
        '    }',
        '  }',
        '}',
      ].join('\n'),
      rules: {
        name: [{ required: true, message: '请输入名称', trigger: 'blur' }],
        url: [{
          validator: (rule, value, callback) => {
            if (!SHOW_STDIO_UI || this.form.type === 'http') {
              if (!value || !String(value).trim()) {
                callback(new Error('请输入服务地址'))
                return
              }
            }
            callback()
          },
          trigger: 'blur',
        }],
        command: [{
          validator: (rule, value, callback) => {
            if (SHOW_STDIO_UI && this.form.type === 'stdio') {
              if (!value || !String(value).trim()) {
                callback(new Error('请输入命令'))
                return
              }
            }
            callback()
          },
          trigger: 'blur',
        }],
      },
    }
  },
  computed: {
    dialogVisible: {
      get() { return this.visible },
      set(val) { if (!val) this.$emit('close') },
    },
    isEdit() {
      return !!(this.server && (this.server.name || this.server.id))
    },
  },
  watch: {
    visible(val) {
      if (val) this.resetFormFromProps()
    },
  },
  methods: {
    resetFormFromProps() {
      this.showImport = false
      this.importJson = ''
      this.saving = false
      this.importing = false
      if (this.isEdit) {
        const srv = this.server
        const type = (srv.type || 'http').toLowerCase()
        this.form = {
          name: srv.name || srv.id || '',
          type: SHOW_STDIO_UI ? type : 'http',
          url: type === 'stdio' ? '' : (srv.url || ''),
          command: type === 'stdio' ? (srv.url || srv.command || '') : '',
        }
        // 列表不回 headers：编辑不回填
        this.headerRows = [{ key: '', value: '' }]
      } else {
        this.form = { name: '', type: 'http', url: '', command: '' }
        this.headerRows = [{ key: '', value: '' }]
      }
      this.$nextTick(() => {
        if (this.$refs.formRef) this.$refs.formRef.clearValidate()
      })
    },
    addHeaderRow() {
      this.headerRows.push({ key: '', value: '' })
    },
    removeHeaderRow(idx) {
      this.headerRows.splice(idx, 1)
      if (!this.headerRows.length) this.headerRows.push({ key: '', value: '' })
    },
    /** @returns {Record<string,string>|null} 无有效行返回 null */
    buildHeadersObject() {
      const obj = {}
      let has = false
      this.headerRows.forEach((row) => {
        const k = (row.key || '').trim()
        if (!k) return
        obj[k] = row.value != null ? String(row.value) : ''
        has = true
      })
      return has ? obj : null
    },
    handleClose() {
      this.$emit('close')
    },
    submit() {
      this.$refs.formRef.validate(async (ok) => {
        if (!ok) return
        if (this.isEdit) await this.updateServer()
        else await this.addServer()
      })
    },
    async addServer() {
      this.saving = true
      try {
        const type = SHOW_STDIO_UI ? this.form.type : 'http'
        const body = {
          name: this.form.name.trim(),
          type,
        }
        if (type === 'http') {
          body.url = this.form.url.trim()
          const headers = this.buildHeadersObject()
          if (headers) body.headers = headers
        } else {
          body.command = this.form.command.trim()
        }
        const resp = await apiFetch('/api/mcp/add', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify(body),
        })
        const result = await resp.json()
        if (isAjaxSuccess(result)) {
          this.$message.success('已添加: ' + body.name)
          this.$emit('changed')
          this.handleClose()
        } else {
          this.$message.error(getAjaxError(result, '添加失败'))
        }
      } catch (e) {
        this.$message.error('添加失败: ' + e.message)
      } finally {
        this.saving = false
      }
    },
    async updateServer() {
      this.saving = true
      try {
        const type = SHOW_STDIO_UI ? this.form.type : 'http'
        const body = {
          server_name: this.server.name || this.server.id,
          type,
        }
        if (type === 'http') {
          body.url = this.form.url.trim()
          // 未填 headers 则不传，保留库内原值
          const headers = this.buildHeadersObject()
          if (headers) body.headers = headers
        } else {
          body.command = this.form.command.trim()
        }
        const resp = await apiFetch('/api/mcp/update', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify(body),
        })
        const result = await resp.json()
        if (isAjaxSuccess(result)) {
          this.$message.success('已更新')
          this.$emit('changed')
          this.handleClose()
        } else {
          this.$message.error(getAjaxError(result, '更新失败'))
        }
      } catch (e) {
        this.$message.error('更新失败: ' + e.message)
      } finally {
        this.saving = false
      }
    },
    async importServers() {
      if (!this.importJson.trim()) {
        this.$message.warning('请输入 JSON')
        return
      }
      this.importing = true
      try {
        const resp = await apiFetch('/api/mcp/import', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: this.importJson,
        })
        const result = await resp.json()
        if (isAjaxSuccess(result)) {
          const data = getAjaxData(result) || {}
          const imported = data.imported != null ? data.imported : 0
          this.$message.success('已导入 ' + imported + ' 个服务器')
          this.importJson = ''
          this.showImport = false
          this.$emit('changed')
          this.handleClose()
        } else {
          this.$message.error(getAjaxError(result, '导入失败'))
        }
      } catch (e) {
        this.$message.error('导入失败: ' + e.message)
      } finally {
        this.importing = false
      }
    },
  },
}
</script>

<style scoped>
.mcp-form {
  margin-top: -4px;
}
.field-hint {
  margin: 6px 0 0;
  font-size: 12px;
  line-height: 1.5;
  color: #909399;
}
.edit-headers-hint {
  margin-bottom: 8px;
}
.header-rows {
  display: flex;
  flex-direction: column;
  gap: 8px;
  width: 100%;
}
.header-row {
  display: flex;
  align-items: center;
  gap: 8px;
}
.header-key {
  flex: 0 0 38%;
}
.header-val {
  flex: 1;
  min-width: 0;
}
.btn-icon {
  flex-shrink: 0;
  width: 28px;
  height: 28px;
  border: 1px solid #e4e7ed;
  border-radius: 6px;
  background: #fff;
  color: #909399;
  cursor: pointer;
  font-size: 16px;
  line-height: 1;
}
.btn-icon:hover {
  border-color: #f56c6c;
  color: #f56c6c;
}
.btn-link {
  align-self: flex-start;
  border: none;
  background: none;
  padding: 0;
  color: #5b6cff;
  font-size: 13px;
  cursor: pointer;
}
.btn-link:hover {
  color: #4050e0;
}
.import-area {
  margin-top: 8px;
  padding-top: 12px;
  border-top: 1px solid #eef0f4;
}
.import-form {
  margin-top: 10px;
}
.import-hint {
  margin: 0 0 8px;
  font-size: 12px;
  line-height: 1.55;
  color: #909399;
}
.import-hint code {
  font-size: 11px;
  background: #f4f5f7;
  padding: 1px 5px;
  border-radius: 3px;
  color: #606266;
}
.import-btn {
  margin-top: 8px;
}
</style>
