<template>
  <el-dialog title="收窄 MCP 服务器" :visible.sync="visible" width="480px" @close="handleClose">
    <p class="hint">勾选后仅挂载选中服务器（收窄本轮范围）。不选则按员工配置挂载全部可见启用项。</p>
    <div v-if="loading" class="loading-wrap">
      <i class="el-icon-loading"></i>
      <span>加载中...</span>
    </div>
    <div v-else-if="availableServers.length" class="mcp-list">
      <label v-for="srv in availableServers" :key="srv.id" class="mcp-row">
        <el-checkbox :label="srv.id" v-model="checkedIds">
          <span class="srv-name">{{ srv.name || srv.id }}</span>
          <span v-if="srv.url" class="srv-meta">{{ srv.url }}</span>
        </el-checkbox>
      </label>
    </div>
    <el-empty v-else description="暂无已启用的 MCP 服务器" />
    <span slot="footer">
      <el-button @click="handleClose">取消</el-button>
      <el-button type="primary" @click="confirm">确定 ({{ checkedIds.length }})</el-button>
    </span>
  </el-dialog>
</template>

<script>
import { apiFetch, unwrapAjaxList } from '@/utils/ajaxResult'

export default {
  name: 'McpSelectorDialog',
  props: {
    visible: Boolean,
    value: { type: Array, default: () => [] },
  },
  data() {
    return {
      loading: false,
      servers: [],
      checkedIds: [],
    }
  },
  computed: {
    availableServers() {
      return this.servers.filter(s => s.enabled !== false && s.enabled !== 0)
    },
  },
  watch: {
    visible(val) {
      if (val) {
        this.checkedIds = [...(this.value || [])]
        this.loadServers()
      }
    },
  },
  methods: {
    async loadServers() {
      this.loading = true
      try {
        const resp = await apiFetch('/api/mcp/servers')
        const body = await resp.json()
        this.servers = unwrapAjaxList(body)
        if (!this.checkedIds.length) {
          this.checkedIds = this.availableServers.map(s => s.id || s.name)
        }
      } catch (e) {
        this.$message.error('加载 MCP 列表失败')
      }
      this.loading = false
    },
    confirm() {
      this.$emit('input', [...this.checkedIds])
      this.$emit('change', [...this.checkedIds])
      this.$emit('close')
    },
    handleClose() {
      this.$emit('close')
    },
  },
}
</script>

<style scoped>
.hint { font-size: 13px; color: #888; margin: 0 0 12px; }
.loading-wrap { text-align: center; padding: 32px; color: #999; }
.mcp-list { max-height: 320px; overflow-y: auto; }
.mcp-row {
  display: block;
  padding: 10px 0;
  border-bottom: 1px solid #f0f0f0;
  cursor: pointer;
}
.srv-name { font-weight: 500; margin-right: 8px; }
.srv-meta {
  display: block;
  margin-top: 4px;
  margin-left: 24px;
  font-size: 12px;
  color: #9aa0b0;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 380px;
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
}
</style>
