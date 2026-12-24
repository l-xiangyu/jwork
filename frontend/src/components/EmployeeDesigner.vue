<template>
  <el-dialog :title="editingEmployee ? '编辑员工' : '创建员工'" :visible.sync="visible" width="640px" top="3vh" @close="$emit('close')">
    <div class="emp-editor">
      <!-- 步骤导航 -->
      <div class="ee-steps">
        <button v-for="(s, i) in steps" :key="i" :class="{ active: step === i, done: step > i }" @click="step = i">
          <span class="ee-step-num">{{ i + 1 }}</span>
          <span>{{ s }}</span>
        </button>
      </div>

      <!-- Step 1: 身份信息 -->
      <div v-if="step === 0" class="ee-panel">
        <div class="ee-avatar-section">
          <div class="ee-avatar" :style="{ background: avatarColor }">{{ (form.name || '?').charAt(0) }}</div>
          <div>
            <h3>员工头像</h3>
            <p>头像根据名称自动生成，可自定义颜色</p>
            <div class="ee-color-pick">
              <span v-for="c in avatarColors" :key="c" :class="{ active: avatarColor === c }" :style="{ background: c }" @click="avatarColor = c"></span>
            </div>
          </div>
        </div>
        <el-form label-width="80px" class="ee-form">
          <el-form-item label="名称" required><el-input v-model="form.name" placeholder="如：数据分析师、代码助手" /></el-form-item>
          <el-form-item label="角色"><el-input v-model="form.roleTitle" autocomplete="off" placeholder="如：专业数据分析专家" /></el-form-item>
          <el-form-item label="描述">
            <el-input type="textarea" v-model="form.desc" autocomplete="off" :rows="4" placeholder="描述员工的能力、特长和工作方式..." />
          </el-form-item>
        </el-form>
      </div>

      <!-- Step 2: 技能配置 -->
      <div v-if="step === 1" class="ee-panel">
        <h3>选择关联技能</h3>
        <p class="ee-hint">为员工配置技能，增强其专业能力。</p>
        <div class="ee-skills-grid">
           <div v-for="s in availableSkills" :key="s.name" class="ee-skill-chip" :class="{ selected: form.skills.includes(s.name) }" @click="toggleSkill(s.name)" :title="s.description || s.nameCn">
            <span class="ee-skill-icon">{{ (s.name || 'S').charAt(0) }}</span>
            <span>{{ s.nameCn || s.name }}</span>
            <svg v-if="form.skills.includes(s.name)" viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="3"><path d="M20 6L9 17l-5-5"/></svg>
          </div>
          <div v-if="!availableSkills.length" class="ee-empty">暂无可用技能，请先在技能库中添加</div>
        </div>
      </div>

      <!-- Step 3: 预览与发布 -->
      <div v-if="step === 2" class="ee-panel">
        <el-form label-width="100px">
          <el-form-item label="版本号">
            <el-input v-model="form.version" placeholder="1.0.0" style="width:160px" />
          </el-form-item>
        </el-form>
        <div class="ee-preview">
          <h4>员工名片预览</h4>
          <div class="ee-card-preview">
            <div class="ee-card-avatar" :style="{ background: avatarColor }">{{ (form.name || '?').charAt(0) }}</div>
            <div class="ee-card-info">
              <strong>{{ form.name || '未命名' }}</strong>
              <span>{{ form.roleTitle || '未设置角色' }}</span>
            </div>
          </div>
        </div>
      </div>
    </div>
    <span slot="footer" style="display:flex;gap:8px;justify-content:space-between">
      <span>
        <el-button v-if="editingEmployee" type="danger" plain size="small" @click="$emit('delete', editingEmployee)">删除</el-button>
      </span>
      <span>
        <el-button @click="$emit('close')">取消</el-button>
        <el-button v-if="step > 0" @click="step--">上一步</el-button>
        <el-button v-if="step < 2" type="primary" @click="goNextStep">下一步</el-button>
        <el-button v-if="step === 2" @click="saveDraft">存草稿</el-button>
        <el-button v-if="step === 2" type="primary" @click="saveAndPublish">保存并发布</el-button>
      </span>
    </span>
  </el-dialog>
</template>

<script>
import { normalizeEmployeeForForm } from '@/utils/employeeForm'
import { fetchAdminSkills } from '@/api/skill'

const AVATAR_COLORS = ['#7c5cfc', '#10b981', '#f59e0b', '#06b6d4', '#8b5cf6', '#ef4444', '#ec4899', '#f97316']

export default {
  name: 'EmployeeDesigner',
  props: {
    visible: Boolean,
    editingEmployee: Object
  },
  data() {
    return {
      step: 0,
      steps: ['身份信息', '技能配置', '基本信息'],
      form: { name: '', roleTitle: '', desc: '', skills: [], version: '1.0.0' },
      avatarColor: AVATAR_COLORS[0],
      avatarColors: AVATAR_COLORS,
      availableSkills: []
    }
  },
  watch: {
    visible(val) {
      if (val) {
        this.step = 0
        this.loadSkills()
        if (this.editingEmployee) {
          const normalized = normalizeEmployeeForForm({
            ...this.editingEmployee,
            title: this.editingEmployee.title,
            description: this.editingEmployee.description || this.editingEmployee.desc,
          })
          this.form = {
            name: normalized.name,
            roleTitle: normalized.title,
            desc: normalized.desc,
            skills: normalized.skills,
            version: normalized.version,
          }
        } else {
          this.form = { name: '', roleTitle: '', desc: '', skills: [], version: '1.0.0' }
        }
      }
    }
  },
  methods: {
    async loadSkills() {
      try {
        this.availableSkills = await fetchAdminSkills()
      } catch (e) { this.availableSkills = [] }
    },
    toggleSkill(name) {
      const i = this.form.skills.indexOf(name)
      if (i >= 0) this.form.skills.splice(i, 1)
      else this.form.skills.push(name)
    },
    goNextStep() {
      if (this.step === 0 && !(this.form.name || '').trim()) {
        this.$message.warning('请填写员工名称')
        return
      }
      this.step++
    },
    save(action) {
      const name = (this.form.name || '').trim()
      if (!name) {
        this.$message.warning('请填写员工名称')
        return
      }
      const data = {
        name,
        title: (this.form.roleTitle || '').trim(),
        desc: (this.form.desc || '').trim(),
        skills: this.form.skills || [],
        version: this.form.version || '1.0.0',
        action: action || 'draft',
        visibility: 'private',
        avatarColor: this.avatarColor,
      }
      if (this.editingEmployee) {
        if (this.editingEmployee.id) data.id = this.editingEmployee.id
        if (this.editingEmployee.code) data.code = this.editingEmployee.code
      }
      this.$emit('employee-save', data)
    },
    saveAndPublish() { this.save('published') },
    saveDraft() { this.save('draft') }
  }
}
</script>

<style scoped>
.emp-editor { min-height: 400px; }
.ee-steps { display:flex; gap:8px; margin-bottom:24px; border-bottom:1px solid #eee; padding-bottom:16px; }
.ee-steps button { display:flex; align-items:center; gap:8px; border:none; background:none; padding:8px 16px; border-radius:8px; cursor:pointer; font-size:13px; color:#999; transition:all .15s; }
.ee-steps button.active { background:#ede9fe; color:#7c5cfc; font-weight:600; }
.ee-steps button.done { color:#10b981; }
.ee-step-num { width:24px; height:24px; border-radius:50%; background:#f0f0f0; display:flex; align-items:center; justify-content:center; font-size:12px; font-weight:600; }
.ee-steps button.active .ee-step-num { background:#7c5cfc; color:#fff; }
.ee-steps button.done .ee-step-num { background:#10b981; color:#fff; }
.ee-panel { padding:4px 0; }
.ee-avatar-section { display:flex; gap:20px; margin-bottom:24px; align-items:center; }
.ee-avatar { width:72px; height:72px; border-radius:20px; color:#fff; display:flex; align-items:center; justify-content:center; font-size:32px; font-weight:700; flex-shrink:0; }
.ee-avatar-section h3 { margin:0 0 4px; font-size:15px; }
.ee-avatar-section p { margin:0 0 8px; font-size:12px; color:#888; }
.ee-color-pick { display:flex; gap:6px; }
.ee-color-pick span { width:24px; height:24px; border-radius:50%; cursor:pointer; border:2px solid transparent; transition:all .15s; }
.ee-color-pick span.active { border-color:#333; transform:scale(1.2); }
.ee-form { margin-top:8px; }
.ee-editor { min-height:150px; }
.ee-hint { color:#888; font-size:12px; margin:0 0 16px; }
.ee-skills-grid { display:grid; grid-template-columns:repeat(2,1fr); gap:8px; }
.ee-skill-chip { display:flex; align-items:center; gap:10px; padding:12px 16px; border:1px solid #e8e8ec; border-radius:10px; cursor:pointer; transition:all .15s; font-size:14px; }
.ee-skill-chip:hover { border-color:#7c5cfc; }
.ee-skill-chip.selected { border-color:#7c5cfc; background:#f5f3ff; font-weight:500; }
.ee-skill-icon { width:32px; height:32px; border-radius:8px; background:#f0f0f0; display:flex; align-items:center; justify-content:center; font-weight:600; font-size:14px; flex-shrink:0; }
.ee-skill-chip.selected .ee-skill-icon { background:#7c5cfc; color:#fff; }
.ee-skill-chip svg { margin-left:auto; color:#7c5cfc; }
.ee-empty { grid-column:1/-1; text-align:center; color:#ccc; padding:24px; }
.ee-preview { margin-top:24px; padding:16px; background:#f8f8fc; border-radius:12px; }
.ee-preview h4 { margin:0 0 12px; font-size:14px; }
.ee-card-preview { display:flex; align-items:center; gap:14px; }
.ee-card-avatar { width:48px; height:48px; border-radius:14px; color:#fff; display:flex; align-items:center; justify-content:center; font-size:20px; font-weight:700; }
.ee-card-info strong { display:block; font-size:15px; }
.ee-card-info span { font-size:12px; color:#888; }
.ee-card-vis { display:inline-block; margin-top:4px; padding:2px 8px; background:#f0f0f0; border-radius:4px; font-size:11px; }
</style>
