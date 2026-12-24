<template>
  <div class="mcp-page">
    <div class="page-toolbar">
      <div>
        <h2>MCP 服务器</h2>
        <p>通过 HTTP 地址接入远程 MCP；连通性请点「测试」。</p>
      </div>
      <div class="toolbar-actions">
        <span class="count-chip">{{ servers.length }} 个</span>
        <button class="btn-add" type="button" @click="$emit('mcp-manage')">+ 添加服务器</button>
      </div>
    </div>

    <div class="search-bar">
      <input
        v-model="searchQuery"
        placeholder="搜索名称或地址…"
        @input="page = 1; debounceSearch()"
      />
    </div>

    <div class="mcp-list" v-if="pagedServers.length">
      <div
        v-for="srv in pagedServers"
        :key="srv.id || srv.name"
        class="mcp-row"
        :class="{ disabled: !isEnabled(srv) }"
      >
        <div class="mcp-icon" aria-hidden="true">{{ (srv.name || 'M').charAt(0).toUpperCase() }}</div>
        <div class="mcp-info">
          <div class="mcp-title-line">
            <span class="mcp-name">{{ srv.name || srv.id }}</span>
            <span v-if="srv.source === 'system'" class="tag tag-muted">内置</span>
            <span v-if="!isEnabled(srv)" class="tag tag-warn">已停用</span>
          </div>
          <div class="mcp-url" :title="displayEndpoint(srv)">{{ displayEndpoint(srv) }}</div>
        </div>
        <div class="mcp-actions">
          <button
            type="button"
            class="btn ghost"
            :disabled="testingId === (srv.id || srv.name)"
            @click="runTest(srv)"
          >{{ testingId === (srv.id || srv.name) ? '测试中…' : '测试' }}</button>
          <button
            v-if="srv.source !== 'system'"
            type="button"
            class="btn ghost"
            @click="toggleEnabled(srv)"
          >{{ isEnabled(srv) ? '停用' : '启用' }}</button>
          <button
            v-if="srv.source !== 'system'"
            type="button"
            class="btn ghost"
            @click="$emit('mcp-manage', srv)"
          >编辑</button>
          <button
            v-if="srv.source !== 'system'"
            type="button"
            class="btn danger"
            @click="deleteServer(srv)"
          >删除</button>
        </div>
      </div>
    </div>
    <el-empty v-else description="暂无 MCP 服务器，点击右上角添加" />

    <div v-if="hasMore" class="load-more" @click="page++">加载更多…</div>

    <el-dialog title="MCP 测试结果" :visible.sync="testDialogVisible" width="560px" append-to-body>
      <div v-if="testReport" class="test-report">
        <p :class="testReport.ok ? 'ok' : 'fail'">
          {{ testReport.ok ? '✓ 测试通过' : '✗ 测试失败' }}
          <span class="ms">耗时 {{ testReport.elapsedMs }} ms</span>
        </p>
        <ul class="meta">
          <li><b>名称</b> {{ testReport.serverName }}</li>
          <li><b>类型</b> {{ testReport.type }}</li>
          <li><b>端点</b> {{ testReport.endpoint }}</li>
          <li><b>启用</b> {{ testReport.enabled ? '是' : '否（仍可测试）' }}</li>
          <li v-if="testReport.serverInfo"><b>serverInfo</b> {{ testReport.serverInfo }}</li>
          <li><b>工具数</b> {{ testReport.toolCount }}</li>
        </ul>
        <p v-if="testReport.error" class="err">{{ testReport.error }}</p>
        <div v-if="testReport.authRequired" class="oauth-hint">
          <p>该服务器需要鉴权。
            <span v-if="testReport.oauthDiscoverable">已发现 OAuth 元数据，可发起授权。</span>
            <span v-else>未完整发现 OAuth，也可在编辑里填 Headers。</span>
          </p>
          <p v-if="testReport.hasStoredToken" class="token-ok">本机已存 OAuth token（不会进入模型上下文）。</p>
        </div>
        <div v-if="testReport.steps && testReport.steps.length" class="steps">
          <div class="steps-title">步骤</div>
          <ol>
            <li v-for="(s, i) in testReport.steps" :key="i">{{ s }}</li>
          </ol>
        </div>
        <div v-if="testReport.tools && testReport.tools.length" class="tools">
          <div class="steps-title">工具列表</div>
          <div v-for="t in testReport.tools" :key="t.name" class="tool-row">
            <code>{{ t.name }}</code>
            <span>{{ t.description }}</span>
          </div>
        </div>
      </div>
      <span slot="footer">
        <el-button
          v-if="testReport && testReport.authRequired && testReport.oauthDiscoverable"
          type="warning"
          :loading="oauthStarting"
          @click="startOAuth"
        >去 OAuth 授权</el-button>
        <el-button type="primary" @click="testDialogVisible = false">关闭</el-button>
      </span>
    </el-dialog>
  </div>
</template>

<script>
import { apiFetch, isAjaxSuccess, getAjaxError, getAjaxData } from '@/utils/ajaxResult'

export default {
  name: 'McpPage',
  props: { servers: { type: Array, default: () => [] } },
  data() {
    return {
      searchQuery: '',
      page: 1,
      pageSize: 10,
      testingId: '',
      testDialogVisible: false,
      testReport: null,
      oauthStarting: false,
    }
  },
  computed: {
    filteredServers() {
      const q = this.searchQuery.trim().toLowerCase()
      if (!q) return this.servers
      return this.servers.filter(s =>
        (s.name || '').toLowerCase().includes(q) ||
        (s.url || '').toLowerCase().includes(q)
      )
    },
    pagedServers() { return this.filteredServers.slice(0, this.page * this.pageSize) },
    hasMore() { return this.pagedServers.length < this.filteredServers.length },
  },
  methods: {
    displayEndpoint(srv) {
      if (!srv) return '未配置地址'
      return srv.url || srv.command || '未配置地址'
    },
    debounceSearch() {
      clearTimeout(this._searchTimer)
      this._searchTimer = setTimeout(() => { this.page = 1 }, 300)
    },
    toggleEnabled(srv) {
      this.$emit('mcp-toggle-enabled', srv)
    },
    isEnabled(srv) {
      return srv && srv.enabled !== false && srv.enabled !== 0
    },
    async runTest(srv) {
      const id = srv.id || srv.name
      this.testingId = id
      try {
        const resp = await apiFetch('/api/mcp/test', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ server_name: srv.name || srv.id }),
        })
        const body = await resp.json()
        if (!isAjaxSuccess(body)) {
          this.$message.error(getAjaxError(body, '测试失败'))
          return
        }
        this.testReport = getAjaxData(body) || body
        this.testDialogVisible = true
      } catch (e) {
        this.$message.error('测试失败: ' + (e.message || ''))
      } finally {
        this.testingId = ''
      }
    },
    deleteServer(srv) {
      this.$confirm('确定删除 MCP 服务器 "' + (srv.name || srv.id) + '"？', '确认', { type: 'warning' }).then(() => {
        this.$emit('mcp-delete', srv)
      }).catch(() => {})
    },
    async startOAuth() {
      if (!this.testReport || !this.testReport.serverName) return
      this.oauthStarting = true
      try {
        const resp = await apiFetch('/api/mcp/oauth/start', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ server_name: this.testReport.serverName }),
        })
        const body = await resp.json()
        if (!isAjaxSuccess(body)) {
          this.$message.error(getAjaxError(body, '发起 OAuth 失败'))
          return
        }
        const data = getAjaxData(body) || {}
        if (!data.authorizeUrl) {
          this.$message.error('未返回 authorizeUrl')
          return
        }
        window.open(data.authorizeUrl, '_blank', 'noopener,noreferrer')
        this.$message.success('已打开授权页；完成后请再点「测试」')
      } catch (e) {
        this.$message.error('发起 OAuth 失败: ' + (e.message || ''))
      } finally {
        this.oauthStarting = false
      }
    },
  },
}
</script>

<style scoped>
.mcp-page {
  height: 100%;
  overflow-y: auto;
  padding: 28px 32px 40px;
}
.page-toolbar {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 16px;
  margin-bottom: 20px;
  flex-wrap: wrap;
}
.page-toolbar h2 {
  margin: 0 0 6px;
  font-size: 22px;
  font-weight: 650;
  color: #1f2430;
  letter-spacing: -0.02em;
}
.page-toolbar p {
  margin: 0;
  color: #8b90a0;
  font-size: 13px;
  line-height: 1.5;
}
.toolbar-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}
.count-chip {
  font-size: 12px;
  color: #6b7280;
  background: #eef0f5;
  padding: 6px 10px;
  border-radius: 999px;
}
.btn-add {
  padding: 10px 18px;
  background: #3d4ef5;
  color: #fff;
  border: none;
  border-radius: 8px;
  cursor: pointer;
  font-size: 14px;
  font-weight: 500;
}
.btn-add:hover {
  background: #2f3fd4;
}
.search-bar {
  margin-bottom: 14px;
}
.search-bar input {
  width: 100%;
  max-width: 520px;
  padding: 11px 14px;
  border: 1px solid #e2e5ee;
  border-radius: 10px;
  font-size: 14px;
  outline: none;
  background: #fff;
  box-sizing: border-box;
}
.search-bar input:focus {
  border-color: #3d4ef5;
  box-shadow: 0 0 0 3px rgba(61, 78, 245, 0.12);
}
.mcp-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.mcp-row {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 16px 18px;
  background: #fff;
  border: 1px solid #e8ebf2;
  border-radius: 12px;
  transition: border-color 0.15s, box-shadow 0.15s;
}
.mcp-row:hover {
  border-color: #d5daf0;
  box-shadow: 0 4px 14px rgba(31, 36, 48, 0.04);
}
.mcp-row.disabled {
  opacity: 0.72;
}
.mcp-icon {
  width: 40px;
  height: 40px;
  border-radius: 10px;
  background: linear-gradient(145deg, #eef0ff, #e4e8ff);
  color: #3d4ef5;
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 700;
  font-size: 15px;
  flex-shrink: 0;
}
.mcp-info {
  flex: 1;
  min-width: 0;
}
.mcp-title-line {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.mcp-name {
  font-size: 14px;
  font-weight: 600;
  color: #1f2430;
}
.tag {
  font-size: 11px;
  padding: 2px 7px;
  border-radius: 4px;
  font-weight: 500;
}
.tag-muted {
  color: #6b7280;
  background: #f3f4f6;
}
.tag-warn {
  color: #b45309;
  background: #fff7ed;
}
.mcp-url {
  margin-top: 4px;
  font-size: 12px;
  color: #9aa0b0;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
}
.mcp-actions {
  display: flex;
  gap: 6px;
  flex-shrink: 0;
  flex-wrap: wrap;
  justify-content: flex-end;
}
.btn {
  padding: 6px 12px;
  border-radius: 7px;
  font-size: 12px;
  cursor: pointer;
  border: 1px solid #e2e5ee;
  background: #fff;
  color: #4b5563;
  transition: all 0.15s;
}
.btn:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}
.btn.ghost:hover:not(:disabled) {
  border-color: #3d4ef5;
  color: #3d4ef5;
  background: #f5f6ff;
}
.btn.danger:hover {
  border-color: #ef4444;
  color: #ef4444;
  background: #fef2f2;
}
.load-more {
  text-align: center;
  padding: 18px;
  color: #3d4ef5;
  cursor: pointer;
  font-size: 13px;
}
.test-report .ok { color: #059669; font-weight: 600; }
.test-report .fail { color: #dc2626; font-weight: 600; }
.test-report .ms { margin-left: 8px; color: #888; font-weight: 400; font-size: 12px; }
.test-report .meta { list-style: none; padding: 0; margin: 12px 0; font-size: 13px; line-height: 1.8; color: #333; }
.test-report .meta b { display: inline-block; min-width: 88px; color: #666; font-weight: 500; }
.test-report .err { background: #fef2f2; color: #b91c1c; padding: 8px 10px; border-radius: 6px; font-size: 13px; }
.test-report .oauth-hint { background: #fffbeb; border: 1px solid #fde68a; border-radius: 6px; padding: 10px; font-size: 13px; color: #92400e; margin: 10px 0; }
.test-report .oauth-hint .token-ok { color: #059669; margin: 6px 0 0; }
.test-report .steps-title { font-size: 13px; font-weight: 600; margin: 12px 0 6px; color: #333; }
.test-report .steps ol { margin: 0; padding-left: 18px; font-size: 12px; color: #555; line-height: 1.7; }
.test-report .tool-row { display: flex; gap: 10px; font-size: 12px; padding: 4px 0; border-bottom: 1px solid #f0f0f0; }
.test-report .tool-row code { color: #3d4ef5; flex-shrink: 0; }
.test-report .tool-row span { color: #888; }

@media (max-width: 720px) {
  .mcp-page { padding: 20px 16px; }
  .mcp-row { flex-wrap: wrap; }
  .mcp-actions { width: 100%; justify-content: flex-start; }
  .search-bar input { max-width: none; }
}
</style>
