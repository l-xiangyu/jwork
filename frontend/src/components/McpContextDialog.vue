<template>
  <el-dialog
    title="添加 MCP 上下文"
    :visible.sync="dialogVisible"
    width="560px"
    @open="load"
  >
    <p class="hint">选用 Resource / Prompt，随下一条消息注入模型上下文（需员工已开 MCP）。</p>
    <el-tabs v-model="tab">
      <el-tab-pane label="Resources" name="resources">
        <el-table
          :data="resources"
          size="mini"
          height="280"
          @selection-change="onResSelect"
        >
          <el-table-column type="selection" width="42" />
          <el-table-column prop="serverName" label="Server" width="100" />
          <el-table-column prop="name" label="Name" width="120" />
          <el-table-column prop="uri" label="URI" show-overflow-tooltip />
        </el-table>
      </el-tab-pane>
      <el-tab-pane label="Prompts" name="prompts">
        <el-table
          :data="prompts"
          size="mini"
          height="280"
          @selection-change="onPromptSelect"
        >
          <el-table-column type="selection" width="42" />
          <el-table-column prop="serverName" label="Server" width="100" />
          <el-table-column prop="name" label="Name" width="140" />
          <el-table-column prop="description" label="说明" show-overflow-tooltip />
        </el-table>
      </el-tab-pane>
    </el-tabs>
    <span slot="footer">
      <el-button @click="dialogVisible = false">取消</el-button>
      <el-button type="primary" :loading="loading" @click="confirm">加入本轮</el-button>
    </span>
  </el-dialog>
</template>

<script>
import { getMcpResources, getMcpPrompts } from '@/api/agent'

export default {
  name: 'McpContextDialog',
  props: {
    visible: { type: Boolean, default: false },
  },
  data() {
    return {
      tab: 'resources',
      loading: false,
      resources: [],
      prompts: [],
      selectedResources: [],
      selectedPrompts: [],
    }
  },
  computed: {
    dialogVisible: {
      get() { return this.visible },
      set(v) { this.$emit('update:visible', v) },
    },
  },
  methods: {
    async load() {
      this.loading = true
      try {
        const [res, prompts] = await Promise.all([
          getMcpResources(),
          getMcpPrompts(),
        ])
        this.resources = Array.isArray(res) ? res : []
        this.prompts = Array.isArray(prompts) ? prompts : []
      } catch (e) {
        this.$message.error((e && e.message) || '加载 MCP 上下文失败')
      } finally {
        this.loading = false
      }
    },
    onResSelect(rows) {
      this.selectedResources = rows || []
    },
    onPromptSelect(rows) {
      this.selectedPrompts = rows || []
    },
    confirm() {
      const mcpContext = {
        resources: this.selectedResources.map((r) => ({
          server: r.serverName,
          uri: r.uri,
        })),
        prompts: this.selectedPrompts.map((p) => ({
          server: p.serverName,
          name: p.name,
        })),
      }
      this.$emit('confirm', mcpContext)
      this.dialogVisible = false
    },
  },
}
</script>

<style scoped>
.hint {
  margin: 0 0 12px;
  color: #666;
  font-size: 13px;
}
</style>
