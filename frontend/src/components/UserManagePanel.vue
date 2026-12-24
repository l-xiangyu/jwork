<template>
  <div class="user-manage-page">
    <header class="page-hero">
      <div class="hero-text">
        <h1 class="page-title">用户管理</h1>
        <p class="page-subtitle">查看全部用户，开户、启停、重置密码与删除（超级管理员不可删/停）。</p>
      </div>
      <button type="button" class="tool-btn primary" @click="openCreate">新增用户</button>
    </header>

    <section class="tab-panel">
      <el-table :data="rows" stripe size="small" v-loading="loading" style="width: 100%">
        <el-table-column prop="userName" label="用户名" width="120" />
        <el-table-column prop="nickName" label="昵称" width="120" show-overflow-tooltip />
        <el-table-column prop="email" label="邮箱" min-width="180" show-overflow-tooltip />
        <el-table-column label="状态" width="90">
          <template slot-scope="{ row }">
            <span :class="row.status === '1' ? 'status-off' : 'status-on'">
              {{ row.status === '1' ? '停用' : '正常' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" width="160" />
        <el-table-column prop="loginDate" label="最后登录" width="160" />
        <el-table-column label="操作" width="340" fixed="right">
          <template slot-scope="{ row }">
            <button
              v-if="row.status === '1'"
              type="button"
              class="link-btn"
              @click="onEnable(row)"
            >启用</button>
            <button
              v-else
              type="button"
              class="link-btn"
              :disabled="row.superAdmin || isSelf(row)"
              :title="isSelf(row) ? '不可禁用自己' : ''"
              @click="onDisable(row)"
            >禁用</button>
            <button
              type="button"
              class="link-btn"
              :disabled="row.superAdmin && !isSelf(row)"
              :title="(row.superAdmin && !isSelf(row)) ? '不可重置超级管理员密码' : ''"
              @click="openReset(row)"
            >重置密码</button>
            <button type="button" class="link-btn" @click="onUnlock(row)">解除锁定</button>
            <button
              type="button"
              class="link-btn danger"
              :disabled="row.superAdmin || isSelf(row)"
              :title="isSelf(row) ? '不可删除自己' : (row.superAdmin ? '不可删除超级管理员' : '')"
              @click="onDelete(row)"
            >删除</button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination
          background
          layout="total, sizes, prev, pager, next, jumper"
          :current-page.sync="pageNum"
          :page-size.sync="pageSize"
          :page-sizes="[10, 20, 50, 100]"
          :total="total"
          @current-change="loadList"
          @size-change="onSizeChange"
        />
      </div>
    </section>

    <el-dialog title="新增用户" :visible.sync="createVisible" width="440px" append-to-body @closed="resetCreate">
      <el-form label-width="90px" size="small" @submit.native.prevent>
        <el-form-item label="用户名" required>
          <el-input v-model="createForm.userName" autocomplete="off" placeholder="字母开头，3～32 位" />
        </el-form-item>
        <el-form-item label="昵称">
          <el-input v-model="createForm.nickName" autocomplete="off" />
        </el-form-item>
        <el-form-item label="邮箱" required>
          <el-input v-model="createForm.email" autocomplete="email" />
        </el-form-item>
        <el-form-item label="密码" required>
          <el-input v-model="createForm.password" type="password" show-password autocomplete="new-password" placeholder="8～64 位，含字母和数字" />
        </el-form-item>
      </el-form>
      <span slot="footer">
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="createSaving" @click="submitCreate">创建</el-button>
      </span>
    </el-dialog>

    <el-dialog title="重置密码" :visible.sync="resetVisible" width="440px" append-to-body @closed="resetPwdForm">
      <p class="reset-hint">用户：{{ resetTarget && (resetTarget.userName || resetTarget.nickName) }}</p>
      <el-form label-width="90px" size="small" @submit.native.prevent>
        <el-form-item label="新密码" required>
          <el-input v-model="resetForm.password" type="password" show-password autocomplete="new-password" placeholder="8～64 位，含字母和数字" />
        </el-form-item>
        <el-form-item label="确认密码" required>
          <el-input v-model="resetForm.confirm" type="password" show-password autocomplete="new-password" />
        </el-form-item>
      </el-form>
      <span slot="footer">
        <el-button @click="resetVisible = false">取消</el-button>
        <el-button type="primary" :loading="resetSaving" @click="submitReset">确定</el-button>
      </span>
    </el-dialog>
  </div>
</template>

<script>
import {
  listUsers,
  createUser,
  enableUser,
  disableUser,
  resetUserPassword,
  unlockUserLogin,
  deleteUser,
} from '@/api/users'

export default {
  name: 'UserManagePanel',
  data() {
    return {
      loading: false,
      rows: [],
      total: 0,
      pageNum: 1,
      pageSize: 20,
      currentUserId: '',
      createVisible: false,
      createSaving: false,
      createForm: { userName: '', nickName: '', email: '', password: '' },
      resetVisible: false,
      resetSaving: false,
      resetTarget: null,
      resetForm: { password: '', confirm: '' },
    }
  },
  mounted() {
    this.resolveCurrentUser()
    this.loadList()
  },
  methods: {
    resolveCurrentUser() {
      try {
        const raw = sessionStorage.getItem('auth_user')
        const u = raw ? JSON.parse(raw) : null
        this.currentUserId = (u && (u.userId || u.id)) || ''
      } catch (_) {
        this.currentUserId = ''
      }
    },
    isSelf(row) {
      return !!(this.currentUserId && row && row.id === this.currentUserId)
    },
    onSizeChange() {
      this.pageNum = 1
      this.loadList()
    },
    async loadList() {
      this.loading = true
      try {
        const data = await listUsers({ pageNum: this.pageNum, pageSize: this.pageSize })
        this.rows = data.rows || []
        this.total = data.total || 0
      } catch (e) {
        this.$message.error(e.message || '加载失败')
      } finally {
        this.loading = false
      }
    },
    openCreate() {
      this.createVisible = true
    },
    resetCreate() {
      this.createForm = { userName: '', nickName: '', email: '', password: '' }
      this.createSaving = false
    },
    async submitCreate() {
      if (!this.createForm.userName || !this.createForm.email || !this.createForm.password) {
        this.$message.warning('请填写用户名、邮箱和密码')
        return
      }
      this.createSaving = true
      try {
        await createUser({
          userName: this.createForm.userName.trim(),
          nickName: (this.createForm.nickName || '').trim(),
          email: this.createForm.email.trim(),
          password: this.createForm.password,
        })
        this.$message.success('用户已创建')
        this.createVisible = false
        this.pageNum = 1
        await this.loadList()
      } catch (e) {
        this.$message.error(e.message || '创建失败')
      } finally {
        this.createSaving = false
      }
    },
    async onEnable(row) {
      try {
        await enableUser(row.id)
        this.$message.success('已启用')
        await this.loadList()
      } catch (e) {
        this.$message.error(e.message || '操作失败')
      }
    },
    onDisable(row) {
      if (row.superAdmin || this.isSelf(row)) return
      this.$confirm('确定禁用用户「' + row.userName + '」？其会话将立即失效。', '提示', { type: 'warning' })
        .then(async () => {
          try {
            await disableUser(row.id)
            this.$message.success('已禁用')
            await this.loadList()
          } catch (e) {
            this.$message.error(e.message || '操作失败')
          }
        })
        .catch(() => {})
    },
    openReset(row) {
      if (row.superAdmin && !this.isSelf(row)) return
      this.resetTarget = row
      this.resetVisible = true
    },
    resetPwdForm() {
      this.resetTarget = null
      this.resetForm = { password: '', confirm: '' }
      this.resetSaving = false
    },
    async submitReset() {
      if (!this.resetTarget) return
      if (!this.resetForm.password) {
        this.$message.warning('请填写新密码')
        return
      }
      if (this.resetForm.password !== this.resetForm.confirm) {
        this.$message.warning('两次密码不一致')
        return
      }
      this.resetSaving = true
      try {
        await resetUserPassword(this.resetTarget.id, this.resetForm.password)
        this.$message.success('密码已重置')
        this.resetVisible = false
      } catch (e) {
        this.$message.error(e.message || '重置失败')
      } finally {
        this.resetSaving = false
      }
    },
    async onUnlock(row) {
      try {
        await unlockUserLogin(row.id)
        this.$message.success('已解除登录锁定与相关 IP 限流')
      } catch (e) {
        this.$message.error(e.message || '解除失败')
      }
    },
    onDelete(row) {
      if (row.superAdmin || this.isSelf(row)) return
      this.$confirm('确定删除用户「' + row.userName + '」？此为软删除。', '提示', { type: 'warning' })
        .then(async () => {
          try {
            await deleteUser(row.id)
            this.$message.success('已删除')
            await this.loadList()
          } catch (e) {
            this.$message.error(e.message || '删除失败')
          }
        })
        .catch(() => {})
    },
  },
}
</script>

<style scoped>
.user-manage-page {
  padding: 24px 28px 40px;
  max-width: 1200px;
  margin: 0 auto;
}
.page-hero {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 20px;
}
.page-title {
  margin: 0 0 6px;
  font-size: 22px;
  font-weight: 600;
  color: #111827;
}
.page-subtitle {
  margin: 0;
  font-size: 13px;
  color: #6b7280;
  line-height: 1.5;
}
.tool-btn {
  border: 1px solid #d1d5db;
  background: #fff;
  border-radius: 8px;
  padding: 8px 14px;
  font-size: 13px;
  cursor: pointer;
  color: #374151;
}
.tool-btn.primary {
  background: #111827;
  border-color: #111827;
  color: #fff;
}
.tool-btn.primary:hover {
  background: #1f2937;
}
.tab-panel {
  background: #fff;
  border: 1px solid #e5e7eb;
  border-radius: 12px;
  padding: 16px;
}
.pager {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}
.link-btn {
  border: none;
  background: none;
  color: #2563eb;
  cursor: pointer;
  font-size: 13px;
  padding: 0 6px;
}
.link-btn:disabled {
  color: #9ca3af;
  cursor: not-allowed;
}
.link-btn.danger {
  color: #dc2626;
}
.link-btn.danger:disabled {
  color: #9ca3af;
}
.status-on { color: #059669; }
.status-off { color: #9ca3af; }
.reset-hint {
  margin: 0 0 12px;
  font-size: 13px;
  color: #6b7280;
}
</style>
