<template>
  <div class="admin-page">
    <header class="page-hero">
      <div class="hero-text">
        <h1 class="page-title">系统管理</h1>
        <p class="page-subtitle">管理内置员工、技能、聊天模型配置，以及系统信息与审计日志。</p>
      </div>
    </header>

    <div class="admin-tabs">
      <button
        v-for="tab in tabs"
        :key="tab.key"
        type="button"
        class="admin-tab"
        :class="{ active: activeTab === tab.key }"
        @click="switchTab(tab.key)"
      >
        <span class="tab-icon">{{ tab.icon }}</span>
        <span class="tab-label">{{ tab.label }}</span>
        <span v-if="tab.key === 'agents'" class="tab-count">{{ allAgents.length }}</span>
        <span v-if="tab.key === 'skills'" class="tab-count">{{ skillList.length }}</span>
        <span v-if="tab.key === 'models'" class="tab-count">{{ modelList.length }}</span>
      </button>
    </div>

    <!-- 内置员工 -->
    <section v-if="activeTab === 'agents'" class="tab-panel">
      <div class="panel-toolbar">
        <div class="filter-pills">
          <button
            v-for="opt in agentFilterOptions"
            :key="opt.value"
            type="button"
            class="filter-pill"
            :class="{ active: agentFilter === opt.value }"
            @click="setAgentFilter(opt.value)"
          >
            {{ opt.label }}
          </button>
        </div>
        <div class="toolbar-stats">
          <span class="stat-chip published">{{ agentPublishedCount }} 已发布</span>
          <span class="stat-chip deprecated">{{ agentDeprecatedCount }} 已下架</span>
        </div>
      </div>

      <div v-if="agentList.length" class="admin-card-grid">
        <article
          v-for="a in agentList"
          :key="a.agentCode"
          class="admin-card"
          :class="{ 'is-offline': a.status === 'deprecated' }"
        >
          <div class="card-main">
            <div class="card-avatar" :style="{ background: agentDisplay(a).color }">
              {{ agentDisplay(a).avatar }}
            </div>
            <div class="card-body">
              <div class="card-title-row">
                <h3 class="card-title">{{ a.agentName }}</h3>
                <span class="status-badge" :class="'status-' + a.status">{{ statusLabel(a.status) }}</span>
              </div>
              <div class="card-meta">
                <code class="code-tag">{{ a.agentCode }}</code>
                <span class="meta-dot">·</span>
                <span class="meta-text">v{{ a.version }}</span>
                <span v-if="a.updatedAt" class="meta-dot">·</span>
                <span v-if="a.updatedAt" class="meta-text">{{ a.updatedAt }}</span>
              </div>
              <p class="card-desc">{{ a.description || '暂无描述' }}</p>
            </div>
          </div>
          <div class="card-actions">
            <button
              v-if="a.status === 'published'"
              type="button"
              class="action-btn warn"
              @click="deprecateAgent(a.agentCode)"
            >
              下架
            </button>
            <button
              v-if="a.status === 'deprecated'"
              type="button"
              class="action-btn primary"
              @click="publishAgent(a.agentCode)"
            >
              发布
            </button>
          </div>
        </article>
      </div>
      <div v-else class="empty-state">
        <div class="empty-icon">🤖</div>
        <p class="empty-title">暂无内置员工</p>
        <p class="empty-hint">调整筛选条件，或检查数据库中的发布记录。</p>
      </div>
    </section>

    <!-- 技能 -->
    <section v-if="activeTab === 'skills'" class="tab-panel">
      <div class="panel-toolbar">
        <div class="filter-pills">
          <button
            v-for="opt in skillFilterOptions"
            :key="opt.value"
            type="button"
            class="filter-pill"
            :class="{ active: skillFilter === opt.value }"
            @click="setSkillFilter(opt.value)"
          >
            {{ opt.label }}
          </button>
        </div>
        <div class="toolbar-actions">
          <button type="button" class="tool-btn" :disabled="reloading" @click="reloadSkills">
            {{ reloading ? '刷新中…' : '刷新目录' }}
          </button>
          <button type="button" class="tool-btn primary" @click="importSkill">导入技能</button>
        </div>
      </div>

      <div v-if="skillList.length" class="admin-card-grid skills">
        <article
          v-for="(s, i) in skillList"
          :key="s.name"
          class="admin-card skill-card"
          :class="{ 'is-offline': s.status !== 'active' }"
        >
          <div class="card-main">
            <div class="card-avatar skill-thumb" :style="{ background: skillColor(s.name) }">
              {{ (s.nameCn || s.name || 'S').charAt(0) }}
            </div>
            <div class="card-body">
              <div class="card-title-row">
                <h3 class="card-title">{{ s.nameCn || s.name }}</h3>
                <span class="status-badge" :class="s.status === 'active' ? 'status-published' : 'status-deprecated'">
                  {{ s.status === 'active' ? '启用' : '停用' }}
                </span>
              </div>
              <div class="card-meta">
                <code class="code-tag">{{ s.name }}</code>
                <span class="meta-dot">·</span>
                <span class="meta-text">#{{ i + 1 }}</span>
              </div>
              <p class="card-desc">{{ s.description || '暂无描述' }}</p>
            </div>
          </div>
          <div class="card-actions multi">
            <button type="button" class="action-btn ghost" @click="editSkill(s)">编辑</button>
            <button
              type="button"
              class="action-btn"
              :class="s.status === 'active' ? 'warn' : 'primary'"
              @click="toggleSkill(s)"
            >
              {{ s.status === 'active' ? '停用' : '启用' }}
            </button>
            <button type="button" class="action-btn danger" @click="deleteSkill(s)">删除</button>
          </div>
        </article>
      </div>
      <div v-else class="empty-state">
        <div class="empty-icon">📚</div>
        <p class="empty-title">暂无技能</p>
        <p class="empty-hint">可导入 .md / .zip 技能包，或点击刷新同步目录。</p>
      </div>
    </section>

    <!-- 模型配置 -->
    <section v-if="activeTab === 'models'" class="tab-panel">
      <div class="panel-toolbar">
        <div class="filter-pills">
          <button
            v-for="opt in modelFilterOptions"
            :key="'m-' + opt.value"
            type="button"
            class="filter-pill"
            :class="{ active: modelFilter === opt.value }"
            @click="setModelFilter(opt.value)"
          >
            {{ opt.label }}
          </button>
        </div>
        <div class="toolbar-actions">
          <button type="button" class="tool-btn" @click="loadModels">刷新</button>
          <button type="button" class="tool-btn primary" @click="openModelDialog()">新增模型</button>
        </div>
      </div>

      <div v-if="filteredModels.length" class="admin-card-grid">
        <article
          v-for="m in filteredModels"
          :key="m.id"
          class="admin-card"
          :class="{ 'is-offline': m.status !== 'active' }"
        >
          <div class="card-main">
            <div class="card-avatar model-thumb">M</div>
            <div class="card-body">
              <div class="card-title-row">
                <h3 class="card-title">{{ m.name }}</h3>
                <span class="status-badge" :class="m.status === 'active' ? 'status-published' : 'status-deprecated'">
                  {{ m.status === 'active' ? '启用' : '停用' }}
                </span>
              </div>
              <div class="card-meta">
                <code class="code-tag">{{ m.provider || '-' }}</code>
              </div>
              <p class="card-desc mono-desc">{{ m.baseUrl || '（baseUrl 空，运行时回退 Config）' }}</p>
            </div>
          </div>
          <div class="card-actions multi">
            <button type="button" class="action-btn ghost" @click="openModelDialog(m)">编辑</button>
            <button
              type="button"
              class="action-btn"
              :class="m.status === 'active' ? 'warn' : 'primary'"
              @click="toggleModelStatus(m)"
            >
              {{ m.status === 'active' ? '停用' : '启用' }}
            </button>
            <button type="button" class="action-btn danger" @click="removeModel(m)">删除</button>
          </div>
        </article>
      </div>
      <div v-else class="empty-state">
        <div class="empty-icon">🧩</div>
        <p class="empty-title">暂无模型配置</p>
        <p class="empty-hint">点击「新增模型」写入 ai_chat_model_config；api_key 仍走环境变量。</p>
      </div>

      <el-dialog
        :title="modelForm.id ? '编辑模型' : '新增模型'"
        :visible.sync="modelDialogVisible"
        width="480px"
        append-to-body
      >
        <el-form label-width="110px" size="small">
          <el-form-item label="模型名" required>
            <el-input v-model="modelForm.name" placeholder="如 qwen3.6-flash" />
          </el-form-item>
          <el-form-item label="协议类型" required>
            <el-select v-model="modelForm.providerType" style="width: 100%">
              <el-option
                v-for="t in providerTypeOptions"
                :key="t"
                :label="t"
                :value="t"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="Base URL">
            <el-input v-model="modelForm.baseUrl" placeholder="可空，空则回退 Config" />
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="modelForm.status" style="width: 100%">
              <el-option label="启用 active" value="active" />
              <el-option label="停用 inactive" value="inactive" />
            </el-select>
          </el-form-item>
        </el-form>
        <span slot="footer">
          <el-button @click="modelDialogVisible = false">取消</el-button>
          <el-button type="primary" :loading="modelSaving" @click="saveModel">保存</el-button>
        </span>
      </el-dialog>
    </section>

    <!-- 系统信息 -->
    <section v-if="activeTab === 'system'" class="tab-panel">
      <div class="panel-toolbar">
        <p class="section-hint">只读排障信息（无成本字段；api_key 仅显示是否已配置）。</p>
        <div class="toolbar-actions">
          <button type="button" class="tool-btn" :disabled="systemLoading" @click="loadSystemInfo">
            {{ systemLoading ? '刷新中…' : '刷新' }}
          </button>
        </div>
      </div>
      <div v-if="systemInfo" class="info-grid">
        <div v-for="row in systemInfoRows" :key="row.key" class="info-item">
          <div class="info-label">{{ row.label }}</div>
          <div class="info-value">{{ row.value }}</div>
        </div>
      </div>
      <div v-else class="empty-state">
        <p class="empty-title">{{ systemLoading ? '加载中…' : '暂无数据' }}</p>
      </div>
    </section>

    <!-- 审计日志 -->
    <section v-if="activeTab === 'audit'" class="tab-panel">
      <div class="panel-toolbar audit-toolbar">
        <div class="audit-filters">
          <el-input v-model="auditQuery.action" clearable size="small" placeholder="action" style="width: 140px" />
          <el-input v-model="auditQuery.targetType" clearable size="small" placeholder="targetType" style="width: 140px" />
          <el-select v-model="auditQuery.status" clearable size="small" placeholder="status" style="width: 120px">
            <el-option label="success" value="success" />
            <el-option label="error" value="error" />
          </el-select>
          <button type="button" class="tool-btn primary" @click="searchAudit">查询</button>
        </div>
      </div>
      <el-table :data="auditRows" stripe size="small" v-loading="auditLoading" style="width: 100%">
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="createdAt" label="时间" width="160" />
        <el-table-column prop="action" label="action" width="120" />
        <el-table-column prop="operator" label="operator" width="90" />
        <el-table-column prop="targetType" label="targetType" width="100" />
        <el-table-column prop="targetId" label="targetId" width="160" show-overflow-tooltip />
        <el-table-column prop="status" label="status" width="90" />
        <el-table-column prop="detail" label="detail" min-width="200" show-overflow-tooltip />
      </el-table>
      <div class="audit-pager">
        <el-pagination
          background
          layout="total, sizes, prev, pager, next, jumper"
          :current-page.sync="auditPage"
          :page-size.sync="auditPageSize"
          :page-sizes="[10, 20, 50, 100]"
          :total="auditTotal"
          @current-change="loadAudit"
          @size-change="onAuditSizeChange"
        />
      </div>
    </section>
  </div>
</template>

<script>
import {
  fetchAdminSkills,
  reloadSkills as reloadSkillsApi,
  deleteSkill as deleteSkillApi,
  toggleSkillStatus,
  importAdminSkillFile,
} from '@/api/skill'
import { fetchAdminAgents, toggleAgentStatus } from '@/api/agent'
import {
  listAdminModels,
  createAdminModel,
  updateAdminModel,
  deleteAdminModel,
  getSystemInfo,
  listAuditLog,
} from '@/api/admin'
import { toAgentDisplayOption, employeeColor } from '@/utils/employeeDisplay'

export default {
  name: 'AdminPanel',
  data() {
    return {
      activeTab: 'agents',
      tabs: [
        { key: 'agents', label: '内置员工', icon: '🤖' },
        { key: 'skills', label: '技能', icon: '📚' },
        { key: 'models', label: '模型', icon: '🧩' },
        { key: 'system', label: '系统信息', icon: 'ℹ️' },
        { key: 'audit', label: '审计日志', icon: '📋' },
      ],
      agentFilterOptions: [
        { value: '', label: '全部' },
        { value: 'published', label: '已发布' },
        { value: 'deprecated', label: '已下架' },
      ],
      skillFilterOptions: [
        { value: '', label: '全部' },
        { value: 'active', label: '启用' },
        { value: 'inactive', label: '停用' },
      ],
      modelFilterOptions: [
        { value: '', label: '全部' },
        { value: 'active', label: '启用' },
        { value: 'inactive', label: '停用' },
      ],
      providerTypeOptions: ['openai-compatible', 'anthropic', 'mock'],
      allAgents: [],
      agentFilter: '',
      skillList: [],
      skillFilter: '',
      reloading: false,
      modelList: [],
      modelFilter: '',
      modelDialogVisible: false,
      modelSaving: false,
      modelForm: {
        id: '',
        name: '',
        providerType: 'openai-compatible',
        baseUrl: '',
        status: 'active',
      },
      systemInfo: null,
      systemLoading: false,
      auditRows: [],
      auditTotal: 0,
      auditPage: 1,
      auditPageSize: 20,
      auditLoading: false,
      auditQuery: {
        action: '',
        targetType: '',
        status: '',
      },
    }
  },
  computed: {
    agentList() {
      if (!this.agentFilter) return this.allAgents
      return this.allAgents.filter(a => a.status === this.agentFilter)
    },
    agentPublishedCount() {
      return this.allAgents.filter(a => a.status === 'published').length
    },
    agentDeprecatedCount() {
      return this.allAgents.filter(a => a.status === 'deprecated').length
    },
    filteredModels() {
      if (!this.modelFilter) return this.modelList
      return this.modelList.filter(m => m.status === this.modelFilter)
    },
    systemInfoRows() {
      const info = this.systemInfo || {}
      const labels = {
        model: '默认模型',
        baseUrl: 'Base URL',
        apiKeySet: 'API Key 已配置',
        timeout: '超时（秒）',
        rpmLimit: 'RPM 限流',
        agentCount: '启用员工数',
        compressMsgThreshold: '压缩消息阈值',
        compressTokenThreshold: '压缩 Token 阈值',
        compressKeepRecent: '压缩保留条数',
      }
      return Object.keys(labels).map((key) => ({
        key,
        label: labels[key],
        value: info[key] === undefined || info[key] === null ? '-' : String(info[key]),
      }))
    },
  },
  created() {
    this.loadAll()
  },
  methods: {
    agentDisplay(a) {
      return toAgentDisplayOption({
        code: a.agentCode,
        name: a.agentName,
        desc: a.description,
      })
    },
    skillColor(name) {
      return employeeColor(name)
    },
    switchTab(tab) {
      this.activeTab = tab
      this.loadTabData(tab)
    },
    setAgentFilter(value) {
      this.agentFilter = value
    },
    setSkillFilter(value) {
      this.skillFilter = value
      this.loadSkills()
    },
    setModelFilter(value) {
      this.modelFilter = value
    },
    loadAll() {
      this.loadAgents()
      this.loadSkills()
    },
    loadTabData(tab) {
      const map = {
        agents: 'loadAgents',
        skills: 'loadSkills',
        models: 'loadModels',
        system: 'loadSystemInfo',
        audit: 'loadAudit',
      }
      if (map[tab]) this[map[tab]]()
    },
    async loadAgents() {
      try {
        this.allAgents = await fetchAdminAgents()
      } catch (e) { console.error(e) }
    },
    async deprecateAgent(code) {
      try {
        await this.$confirm('确定下架此员工？下架后将不再出现在员工市场和首页。', '下架确认', { confirmButtonText: '下架', cancelButtonText: '取消', type: 'warning' })
      } catch (e) { return }
      try {
        await toggleAgentStatus(code, 'deprecate')
        this.$message.success('已下架')
        await this.loadAgents()
        this.$emit('agents-changed')
      } catch (e) {
        this.$message.error(e.message || '操作失败')
      }
    },
    async publishAgent(code) {
      try {
        await this.$confirm('确定发布此员工？发布后将可在员工列表中使用。', '发布确认', { confirmButtonText: '发布', cancelButtonText: '取消', type: 'info' })
      } catch (e) { return }
      try {
        await toggleAgentStatus(code, 'publish')
        this.$message.success('已发布')
        await this.loadAgents()
        this.$emit('agents-changed')
      } catch (e) {
        this.$message.error(e.message || '操作失败')
      }
    },
    statusLabel(s) {
      return { published: '已发布', deprecated: '已下架' }[s] || s
    },
    async loadSkills() {
      try {
        this.skillList = await fetchAdminSkills(this.skillFilter || undefined)
      } catch (e) { console.error(e) }
    },
    async reloadSkills() {
      this.reloading = true
      try {
        await reloadSkillsApi()
        this.$message.success('技能已重新加载')
        await this.loadSkills()
      } catch (e) {
        this.$message.error(e.message || '重载失败')
      }
      this.reloading = false
    },
    editSkill(s) {
      this.$message.info('编辑功能开发中，可通过对话修改: 帮我改进 ' + s.name + ' 技能')
    },
    async deleteSkill(s) {
      try {
        await this.$confirm('确定删除技能 ' + s.name + '？', '提示')
        await deleteSkillApi(s.name)
        this.$message.success('已删除')
        await this.loadSkills()
      } catch (e) {
        if (e !== 'cancel' && e !== 'close') {
          this.$message.error(e.message || '删除失败')
        }
      }
    },
    async toggleSkill(s) {
      const action = s.status === 'active' ? 'disable' : 'enable'
      try {
        await toggleSkillStatus(s.name, action)
        this.$message.success(s.status === 'active' ? '已停用' : '已启用')
        await this.loadSkills()
      } catch (e) {
        this.$message.error(e.message || '操作失败')
      }
    },
    async importSkill() {
      try {
        const input = document.createElement('input')
        input.type = 'file'
        input.accept = '.zip,.skill,.md'
        input.onchange = async (e) => {
          const file = e.target.files[0]
          if (!file) return
          try {
            await importAdminSkillFile(file)
            this.$message.success('导入成功')
            await this.loadSkills()
          } catch (err) {
            this.$message.error(err.message || '导入失败')
          }
        }
        input.click()
      } catch (e) { this.$message.error('导入失败') }
    },

    async loadModels() {
      try {
        this.modelList = await listAdminModels()
      } catch (e) {
        console.error(e)
        this.$message.error(e.message || '加载模型失败')
      }
    },
    openModelDialog(row) {
      if (row) {
        this.modelForm = {
          id: row.id,
          name: row.name || '',
          providerType: row.provider || 'openai-compatible',
          baseUrl: row.baseUrl || '',
          status: row.status || 'active',
        }
      } else {
        this.modelForm = {
          id: '',
          name: '',
          providerType: 'openai-compatible',
          baseUrl: '',
          status: 'active',
        }
      }
      this.modelDialogVisible = true
    },
    async saveModel() {
      if (!this.modelForm.name || !this.modelForm.name.trim()) {
        this.$message.warning('请填写模型名')
        return
      }
      this.modelSaving = true
      try {
        const payload = {
          name: this.modelForm.name.trim(),
          providerType: this.modelForm.providerType,
          baseUrl: this.modelForm.baseUrl || '',
          status: this.modelForm.status || 'active',
        }
        if (this.modelForm.id) {
          await updateAdminModel({ id: this.modelForm.id, ...payload })
          this.$message.success('已更新')
        } else {
          await createAdminModel(payload)
          this.$message.success('已新增')
        }
        this.modelDialogVisible = false
        await this.loadModels()
      } catch (e) {
        this.$message.error(e.message || '保存失败')
      }
      this.modelSaving = false
    },
    async toggleModelStatus(m) {
      const next = m.status === 'active' ? 'inactive' : 'active'
      try {
        await updateAdminModel({ id: m.id, status: next })
        this.$message.success(next === 'active' ? '已启用' : '已停用')
        await this.loadModels()
      } catch (e) {
        this.$message.error(e.message || '操作失败')
      }
    },
    async removeModel(m) {
      try {
        await this.$confirm('确定删除模型 ' + m.name + '？', '提示', { type: 'warning' })
      } catch (e) { return }
      try {
        await deleteAdminModel(m.id)
        this.$message.success('已删除')
        await this.loadModels()
      } catch (e) {
        this.$message.error(e.message || '删除失败')
      }
    },

    async loadSystemInfo() {
      this.systemLoading = true
      try {
        this.systemInfo = await getSystemInfo()
      } catch (e) {
        this.systemInfo = null
        this.$message.error(e.message || '加载系统信息失败')
      }
      this.systemLoading = false
    },

    searchAudit() {
      this.auditPage = 1
      this.loadAudit()
    },
    onAuditSizeChange() {
      this.auditPage = 1
      this.loadAudit()
    },
    async loadAudit() {
      this.auditLoading = true
      try {
        const res = await listAuditLog({
          page: this.auditPage,
          pageSize: this.auditPageSize,
          action: this.auditQuery.action,
          targetType: this.auditQuery.targetType,
          status: this.auditQuery.status,
        })
        this.auditRows = res.rows || []
        this.auditTotal = res.total || 0
      } catch (e) {
        this.auditRows = []
        this.auditTotal = 0
        this.$message.error(e.message || '加载审计日志失败')
      }
      this.auditLoading = false
    },
  },
}
</script>

<style scoped>
.admin-page {
  height: 100%;
  overflow-y: auto;
  padding: 32px 40px 48px;
  background: linear-gradient(180deg, #fafafa 0%, #fff 120px);
}

.page-hero {
  margin-bottom: 24px;
}

.page-title {
  margin: 0 0 6px;
  font-size: 28px;
  font-weight: 700;
  color: var(--color-text-0);
  letter-spacing: -0.02em;
}

.page-subtitle {
  margin: 0;
  font-size: 14px;
  color: var(--color-text-2);
  line-height: 1.5;
}

.admin-tabs {
  display: inline-flex;
  gap: 6px;
  padding: 4px;
  margin-bottom: 24px;
  background: var(--grey-1);
  border-radius: 10px;
  border: 1px solid var(--color-border-light);
  flex-wrap: wrap;
}

.admin-tab {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 8px 16px;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: var(--color-text-2);
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.2s ease;
}

.admin-tab:hover {
  color: var(--color-text-0);
  background: rgba(255, 255, 255, 0.6);
}

.admin-tab.active {
  background: #fff;
  color: var(--color-text-0);
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.06);
}

.tab-icon { font-size: 15px; line-height: 1; }

.tab-count {
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  border-radius: 999px;
  background: var(--grey-2);
  color: var(--color-text-2);
  font-size: 11px;
  font-weight: 600;
  line-height: 18px;
  text-align: center;
}

.admin-tab.active .tab-count {
  background: #eff6ff;
  color: var(--color-blue);
}

.panel-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  margin-bottom: 20px;
}

.filter-pills {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.filter-pill {
  padding: 6px 14px;
  border: 1px solid var(--color-border);
  border-radius: 999px;
  background: #fff;
  color: var(--color-text-2);
  font-size: 13px;
  cursor: pointer;
  transition: all 0.15s ease;
}

.filter-pill:hover {
  border-color: #c7d2fe;
  color: var(--color-text-0);
}

.filter-pill.active {
  border-color: var(--color-blue);
  background: #eff6ff;
  color: var(--color-blue);
  font-weight: 500;
}

.toolbar-stats {
  display: flex;
  gap: 8px;
}

.stat-chip {
  padding: 5px 12px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 500;
}

.stat-chip.published {
  background: #ecfdf5;
  color: #059669;
}

.stat-chip.deprecated {
  background: #fef2f2;
  color: #dc2626;
}

.toolbar-actions {
  display: flex;
  gap: 8px;
}

.tool-btn {
  padding: 7px 14px;
  border: 1px solid var(--color-border);
  border-radius: 8px;
  background: #fff;
  color: var(--color-text-1);
  font-size: 13px;
  cursor: pointer;
  transition: all 0.15s ease;
}

.tool-btn:hover:not(:disabled) {
  border-color: var(--color-blue);
  color: var(--color-blue);
}

.tool-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.tool-btn.primary {
  background: var(--color-text-0);
  border-color: var(--color-text-0);
  color: #fff;
}

.tool-btn.primary:hover:not(:disabled) {
  background: #333;
  border-color: #333;
  color: #fff;
}

.section-hint {
  margin: 0;
  font-size: 13px;
  color: var(--color-text-2);
}

.admin-card-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(340px, 1fr));
  gap: 16px;
}

.admin-card {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 18px;
  border: 1px solid #e8e8ec;
  border-radius: 14px;
  background: #fff;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.04);
  transition: border-color 0.2s ease, box-shadow 0.2s ease, transform 0.2s ease;
}

.admin-card:hover {
  border-color: #d0d0d8;
  box-shadow: 0 8px 24px rgba(0, 0, 0, 0.06);
  transform: translateY(-2px);
}

.admin-card.is-offline {
  opacity: 0.82;
  background: #fafafa;
}

.card-main {
  display: flex;
  gap: 14px;
  align-items: flex-start;
}

.card-avatar {
  flex-shrink: 0;
  width: 48px;
  height: 48px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  font-size: 18px;
  font-weight: 600;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.1);
}

.skill-thumb {
  font-size: 16px;
  border-radius: 10px;
}

.model-thumb {
  background: #334155;
  font-size: 15px;
}

.card-body {
  flex: 1;
  min-width: 0;
}

.card-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
}

.card-title {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
  color: var(--color-text-0);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.status-badge {
  flex-shrink: 0;
  padding: 2px 8px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
}

.status-badge.status-published {
  background: #ecfdf5;
  color: #059669;
}

.status-badge.status-deprecated {
  background: #fef2f2;
  color: #dc2626;
}

.card-meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px;
  margin-bottom: 8px;
}

.code-tag {
  padding: 2px 7px;
  border-radius: 4px;
  background: var(--grey-1);
  font-family: var(--font-mono, ui-monospace, monospace);
  font-size: 11px;
  color: var(--color-text-2);
}

.meta-dot {
  color: var(--color-text-3);
  font-size: 12px;
}

.meta-text {
  font-size: 12px;
  color: var(--color-text-3);
}

.card-desc {
  margin: 0;
  font-size: 13px;
  line-height: 1.55;
  color: var(--color-text-2);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.mono-desc {
  font-family: var(--font-mono, ui-monospace, monospace);
  font-size: 12px;
  word-break: break-all;
  -webkit-line-clamp: 3;
}

.card-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  padding-top: 4px;
  border-top: 1px solid var(--color-border-light);
}

.card-actions.multi {
  justify-content: stretch;
}

.card-actions.multi .action-btn {
  flex: 1;
}

.action-btn {
  padding: 7px 14px;
  border-radius: 8px;
  border: 1px solid var(--color-border);
  background: #fff;
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.15s ease;
}

.action-btn.primary {
  background: var(--color-text-0);
  border-color: var(--color-text-0);
  color: #fff;
}

.action-btn.primary:hover {
  background: #333;
  border-color: #333;
}

.action-btn.warn {
  background: #fff7ed;
  border-color: #fed7aa;
  color: #c2410c;
}

.action-btn.warn:hover {
  background: #ffedd5;
}

.action-btn.ghost {
  color: var(--color-text-2);
}

.action-btn.ghost:hover {
  border-color: var(--color-blue);
  color: var(--color-blue);
}

.action-btn.danger {
  background: #fef2f2;
  border-color: #fecaca;
  color: #dc2626;
}

.action-btn.danger:hover {
  background: #fee2e2;
}

.empty-state {
  padding: 64px 24px;
  text-align: center;
  border: 1px dashed var(--color-border);
  border-radius: 16px;
  background: #fff;
}

.empty-icon {
  font-size: 40px;
  margin-bottom: 12px;
  line-height: 1;
}

.empty-title {
  margin: 0 0 6px;
  font-size: 16px;
  font-weight: 600;
  color: var(--color-text-0);
}

.empty-hint {
  margin: 0;
  font-size: 13px;
  color: var(--color-text-3);
}

.info-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
  gap: 12px;
}

.info-item {
  padding: 14px 16px;
  border: 1px solid #e8e8ec;
  border-radius: 12px;
  background: #fff;
}

.info-label {
  font-size: 12px;
  color: var(--color-text-3);
  margin-bottom: 6px;
}

.info-value {
  font-size: 14px;
  font-weight: 500;
  color: var(--color-text-0);
  word-break: break-all;
}

.audit-toolbar {
  align-items: flex-start;
}

.audit-filters {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
}

.audit-pager {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}

@media (max-width: 768px) {
  .admin-page {
    padding: 20px 16px 32px;
  }

  .admin-card-grid {
    grid-template-columns: 1fr;
  }

  .panel-toolbar {
    flex-direction: column;
    align-items: stretch;
  }

  .toolbar-stats,
  .toolbar-actions {
    justify-content: flex-start;
  }
}
</style>
