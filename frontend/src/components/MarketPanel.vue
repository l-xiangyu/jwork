<template>
  <div class="employee-page">
    <!-- 数字员工市场 -->
    <div v-if="view === 'market'" class="market-view">
      <div class="page-header">
        <div class="header-text">
          <h1 class="page-title">数字员工市场</h1>
          <p class="page-subtitle">发现并雇用你的专属数字员工。</p>
        </div>
        <div class="header-actions">
          <button type="button" class="btn btn-outline" @click="view = 'mine'">
            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><path d="M16 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="8.5" cy="7" r="4"/><path d="M20 8v6M23 11h-6"/></svg>
            我的员工
          </button>
        </div>
      </div>

      <div class="search-bar">
        <div class="search-left">
          <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="#999" stroke-width="2"><circle cx="11" cy="11" r="8"/><path d="M21 21l-4.35-4.35"/><path d="M8 11h6M11 8v6"/></svg>
          <span class="search-label">搜索</span>
          <input
            v-model="searchQuery"
            class="search-input"
            placeholder="输入关键词或描述您的需求，获取所需的数字员工"
          />
        </div>
        <button type="button" class="search-submit" @click="onSearch">
          <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="#fff" stroke-width="2"><circle cx="11" cy="11" r="8"/><path d="M21 21l-4.35-4.35"/></svg>
        </button>
      </div>

      <div v-if="filteredMarketEmployees.length" class="employee-grid">
        <employee-market-card
          v-for="emp in filteredMarketEmployees"
          :key="emp.code"
          :employee="emp"
          @chat="$emit('chat-employee', emp)"
          @open="showEmployeeDetail(emp)"
        />
      </div>
      <el-empty v-else description="暂无匹配的员工" />

      <div v-if="filteredMarketEmployees.length" class="list-end">
        <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 6L9 17l-5-5"/></svg>
        <span>没有更多数据。</span>
      </div>
    </div>

    <!-- 我的员工 -->
    <div v-else class="mine-view">
      <button type="button" class="back-btn" @click="view = 'market'">
        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><path d="M15 18l-6-6 6-6"/></svg>
        返回
      </button>

      <div class="page-header">
        <div class="header-text">
          <h1 class="page-title">我的员工</h1>
          <p class="page-subtitle">管理您的专属数字员工。</p>
        </div>
        <div class="header-actions">
          <button type="button" class="btn btn-dark" @click="$emit('create-employee')">
            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><path d="M12 8v8M8 12h8"/></svg>
            创建员工
          </button>
        </div>
      </div>

      <div class="tab-bar">
        <button v-for="t in myTabs" :key="t.key" type="button" class="tab-item" :class="{ active: myTab === t.key }" @click="myTab = t.key">{{ t.label }}</button>
      </div>

      <div v-if="filteredMyEmployees.length" :class="myTab === 'usable' ? 'employee-grid' : 'my-employee-grid'">
        <template v-if="myTab === 'usable'">
          <employee-market-card
            v-for="emp in filteredMyEmployees"
            :key="emp.code"
            :employee="emp"
            @chat="$emit('chat-employee', emp)"
            @open="showEmployeeDetail(emp)"
          />
        </template>
        <template v-else>
          <my-employee-card
            v-for="emp in filteredMyEmployees"
            :key="emp.code"
            :employee="emp"
            @edit="onEditEmployee"
            @chat="$emit('chat-employee', emp)"
            @publish="onPublishEmployee"
            @deprecate="onDeprecateEmployee"
            @delete="onDeleteEmployee"
          />
        </template>
      </div>
      <el-empty v-else :description="myTab === 'usable' ? '暂无可用员工，请发布你创建的员工或从市场选择内置员工' : '暂无自定义员工，点击创建员工开始'" />

      <div v-if="filteredMyEmployees.length" class="list-end">
        <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 6L9 17l-5-5"/></svg>
        <span>没有更多数据。</span>
      </div>
    </div>

    <!-- 员工简介弹窗 -->
    <el-dialog :title="detailEmp ? detailEmp.name : ''" :visible.sync="detailVisible" width="420px" @close="detailEmp = null">
      <div v-if="detailEmp" style="text-align:center">
        <div class="detail-avatar" :style="{ background: detailEmp.color || '#7c5cfc' }">
          {{ detailEmp.avatar || (detailEmp.name || '?').charAt(0) }}
        </div>
        <div v-if="detailEmp.roleTitle" class="detail-role">{{ detailEmp.roleTitle }}</div>
        <p class="detail-desc">{{ detailEmp.desc || '暂无描述' }}</p>
      </div>
      <span slot="footer">
        <el-button @click="detailVisible = false">关闭</el-button>
        <el-button type="primary" @click="chatFromDetail">开始对话</el-button>
      </span>
    </el-dialog>
  </div>
</template>

<script>
import EmployeeMarketCard from './EmployeeMarketCard'
import MyEmployeeCard from './MyEmployeeCard'
import { apiFetch, isAjaxSuccess, getAjaxError } from '@/utils/ajaxResult'
import { toAgentDisplayOption } from '@/utils/employeeDisplay'

export default {
  name: 'MarketPanel',
  components: { EmployeeMarketCard, MyEmployeeCard },
  props: {
    /** 市场页：内置员工（来自 /api/marketplace） */
    marketBuiltin: { type: Array, default: () => [] },
    /** 我的员工-我创建的（来自 /api/admin/employees/list） */
    myCreatedEmployees: { type: Array, default: () => [] },
    /** 我的员工-我雇佣的（来自 /api/employees/hired） */
    hiredEmployees: { type: Array, default: () => [] },
  },
  data() {
    return {
      view: 'market',
      searchQuery: '',
      detailVisible: false,
      detailEmp: null,
      myTab: 'created',
      myTabs: [
        { key: 'created', label: '我创建的' },
        { key: 'usable', label: '我雇佣的' }
      ],
    }
  },
  computed: {
    builtinEmployees() {
      return (this.marketBuiltin || []).map((item, index) => {
        const display = toAgentDisplayOption(item)
        return {
          ...item,
          ...display,
          roleTitle: display.role,
          publisher: '官方内置',
          isBuiltin: true,
          isFeatured: index === 0,
        }
      })
    },
    createdEmployees() {
      return (this.myCreatedEmployees || []).map(e => ({
        ...e,
        code: e.code,
        name: e.name || e.code,
        avatar: (e.name || e.code || '?').charAt(0),
        color: e.color || '#6366f1',
        tags: e.title ? [e.title] : ['员工'],
        desc: e.desc || e.description || '暂无描述',
        version: e.version ? (String(e.version).startsWith('v') ? e.version : `v${e.version}`) : 'draft',
        isBuiltin: false,
        publishStatus: e.status || 'draft',
      }))
    },
    hiredDisplayEmployees() {
      return (this.hiredEmployees || []).map(item => {
        const display = toAgentDisplayOption(item)
        const isBuiltin = item.builtin === true || item.isBuiltin === true
        return {
          ...item,
          ...display,
          roleTitle: isBuiltin ? display.role : (item.role || '员工'),
          publisher: isBuiltin ? '官方内置' : 'custom',
          isBuiltin,
          publishStatus: item.status || 'published',
        }
      })
    },
    /** 数字员工市场：仅官方内置 */
    marketEmployees() {
      return this.builtinEmployees
    },
    filteredMarketEmployees() {
      const q = this.searchQuery.trim().toLowerCase()
      if (!q) return this.marketEmployees
      return this.marketEmployees.filter(e =>
        e.name.toLowerCase().includes(q) ||
        (e.desc || '').toLowerCase().includes(q) ||
        (e.roleTitle || '').toLowerCase().includes(q)
      )
    },
    createdEmployeesList() {
      return [...this.createdEmployees]
    },
    /** 我雇佣的：后端 /api/employees/hired */
    usableEmployees() {
      return this.hiredDisplayEmployees
    },
    filteredMyEmployees() {
      if (this.myTab === 'usable') return this.usableEmployees
      return this.createdEmployeesList
    },
  },
  methods: {
    onSearch() {
      // search is reactive via computed
    },
    showEmployeeDetail(emp) {
      this.detailEmp = emp
      this.detailVisible = true
    },
    chatFromDetail() {
      this.detailVisible = false
      this.$emit('chat-employee', this.detailEmp)
    },
    onEditEmployee(emp) {
      this.$emit('edit-employee', emp)
    },
    onPublishEmployee(emp) {
      this.$emit('edit-employee', emp)
    },
    async onDeprecateEmployee(emp) {
      try {
        const resp = await apiFetch('/api/admin/employees/publish', {
          method: 'POST',
          headers: {'Content-Type':'application/json'},
          body: JSON.stringify({ agentCode: emp.code, action: 'deprecate' })
        })
        const data = await resp.json()
        if (isAjaxSuccess(data)) {
          this.$message.success('员工已下架')
          this.$emit('load-market')
        } else {
          this.$message.error(getAjaxError(data, '下架失败'))
        }
      } catch (e) { this.$message.error('下架失败') }
    },
    async onDeleteEmployee(emp) {
      try {
        const resp = await apiFetch('/api/admin/employees/delete', {
          method: 'POST',
          headers: {'Content-Type':'application/json'},
          body: JSON.stringify({ id: emp.id, code: emp.code })
        })
        const data = await resp.json()
        if (isAjaxSuccess(data)) {
          this.$message.success('员工已删除')
          this.$emit('load-market')
        } else {
          this.$message.error(getAjaxError(data, '删除失败'))
        }
      } catch (e) { this.$message.error('删除失败') }
    },
    showCreatedView() {
      this.view = 'mine'
      this.myTab = 'created'
    },
  },
}
</script>

<style scoped>
.employee-page {
  height: 100%;
  overflow-y: auto;
  overflow-x: hidden;
  padding: 28px 32px 40px;
  box-sizing: border-box;
  min-width: 0;
}

.page-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 20px;
  margin-bottom: 24px;
  flex-wrap: wrap;
}
.page-title {
  font-size: 32px;
  font-weight: 700;
  color: #1a1a2e;
  margin: 0 0 8px;
  line-height: 1.2;
}
.page-subtitle {
  font-size: 14px;
  color: #888;
  margin: 0;
}
.header-actions {
  display: flex;
  gap: 10px;
  flex-shrink: 0;
}
.btn {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  height: 36px;
  padding: 0 16px;
  border-radius: 8px;
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.15s ease;
  white-space: nowrap;
}
.btn-dark {
  border: none;
  background: #1a1a2e;
  color: #fff;
}
.btn-dark:hover { background: #333; }
.btn-outline {
  border: 1px solid #e8e8ec;
  background: #fff;
  color: #333;
}
.btn-outline:hover { border-color: #ccc; }

/* Detail dialog */
.detail-avatar {
  width: 80px;
  height: 80px;
  border-radius: 50%;
  margin: 0 auto 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  font-size: 28px;
  font-weight: 600;
}
.detail-role {
  font-size: 14px;
  color: #666;
  margin-bottom: 8px;
}
.detail-desc {
  font-size: 14px;
  line-height: 1.7;
  color: #555;
  margin: 0;
  text-align: center;
}

/* Search */
.search-bar {
  display: flex;
  align-items: center;
  border: 1px solid #e8e8ec;
  border-radius: 999px;
  background: #fff;
  padding: 6px 6px 6px 20px;
  margin-bottom: 16px;
  box-shadow: 0 1px 3px rgba(0,0,0,0.03);
}
.search-left {
  display: flex;
  align-items: center;
  gap: 10px;
  flex: 1;
  min-width: 0;
}
.search-label {
  font-size: 14px;
  color: #666;
  font-weight: 500;
  flex-shrink: 0;
}
.search-input {
  flex: 1;
  border: none;
  outline: none;
  font-size: 14px;
  color: #333;
  background: transparent;
  min-width: 0;
}
.search-input::placeholder { color: #bbb; }
.search-submit {
  width: 40px;
  height: 40px;
  border: none;
  border-radius: 10px;
  background: #1a1a2e;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.search-submit:hover { background: #333; }

/* Category */
.category-bar {
  display: flex;
  gap: 8px;
  margin-bottom: 28px;
}
.cat-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 6px 14px;
  border: 1px solid #1a1a2e;
  border-radius: 999px;
  background: #fff;
  font-size: 13px;
  color: #1a1a2e;
  font-weight: 500;
  cursor: pointer;
}
.cat-pill:not(.active) {
  border-color: #e8e8ec;
  color: #666;
  font-weight: 400;
}

/* Grids */
.employee-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
  width: 100%;
}
.employee-grid > * {
  min-width: 0;
}
@media (max-width: 1200px) {
  .employee-grid { grid-template-columns: repeat(3, minmax(0, 1fr)); }
}
@media (max-width: 900px) {
  .employee-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
@media (max-width: 600px) {
  .employee-grid { grid-template-columns: minmax(0, 1fr); }
}

.my-employee-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 48px 16px;
  padding-top: 24px;
  width: 100%;
}
.my-employee-grid > * {
  min-width: 0;
}
@media (max-width: 1200px) {
  .my-employee-grid { grid-template-columns: repeat(3, minmax(0, 1fr)); }
}
@media (max-width: 900px) {
  .my-employee-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
@media (max-width: 600px) {
  .my-employee-grid { grid-template-columns: minmax(0, 1fr); }
}

.list-end {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 32px 0 8px;
  font-size: 12px;
  color: #ccc;
}

/* My employees */
.back-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  border: 1px solid #e8e8ec;
  border-radius: 8px;
  background: #fff;
  padding: 6px 12px;
  font-size: 13px;
  color: #666;
  cursor: pointer;
  margin-bottom: 20px;
}
.back-btn:hover { border-color: #ccc; color: #333; }

.tab-bar {
  display: inline-flex;
  background: #f0f0f3;
  border-radius: 10px;
  padding: 4px;
  margin-bottom: 8px;
}
.tab-item {
  padding: 8px 20px;
  border: none;
  border-radius: 8px;
  background: transparent;
  font-size: 13px;
  color: #666;
  cursor: pointer;
}
.tab-item.active {
  background: #fff;
  color: #1a1a2e;
  font-weight: 500;
  box-shadow: 0 1px 3px rgba(0,0,0,0.06);
}


</style>
