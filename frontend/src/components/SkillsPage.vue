<template>
  <div class="skills-page">
    <!-- 市场模式 -->
    <div v-if="view === 'market'" class="market-view">
      <div class="page-header">
        <div>
          <h1>技能库</h1>
          <p>发现并添加 AI 技能，增强员工能力。</p>
        </div>
        <div class="header-actions">
          <button class="btn-mine" @click="view = 'mine'">我的技能</button>
        </div>
      </div>
      <div class="search-bar">
        <input v-model="searchQuery" placeholder="搜索技能..." @input="onSearchInput" />
        <button @click="doSearch">搜索</button>
      </div>
      <p class="skill-hint">技能是 AI 员工的能力扩展包。添加技能后，员工就能处理更专业的任务。</p>
      <div class="skill-grid" v-if="pagedMarketSkills.length">
        <skill-market-card v-for="sk in pagedMarketSkills" :key="sk.name" :skill="sk" @add="addSkill" @open="openDetail(sk)" />
      </div>
      <el-empty v-else description="没有找到匹配的技能" />
      <div v-if="hasMoreMarket" class="load-more" @click="loadMore">加载更多...</div>
    </div>

    <!-- 我的技能模式 -->
    <div v-else class="mine-view">
      <button class="back-btn" @click="view = 'market'">← 返回技能库</button>
      <div class="page-header">
        <div><h1>我的技能</h1><p>管理已添加与自建的技能。</p></div>
        <div class="header-actions">
          <button class="btn-import" @click="showImportDialog = true">📥 导入</button>
          <button class="btn-export" @click="exportSkills">📤 导出</button>
        </div>
      </div>
      <div class="tab-bar">
        <button v-for="t in myTabs" :key="t.key" :class="{ active: myTab === t.key }" @click="myTab = t.key">{{ t.label }}</button>
      </div>
      <div v-if="filteredMySkills.length" :class="myTab === 'library' ? 'skill-grid' : 'my-skill-grid'">
        <my-skill-card
          v-for="sk in filteredMySkills"
          :key="sk.name"
          :skill="sk"
          :variant="myTab === 'library' ? 'library' : 'owned'"
          @toggle="onToggleSkill"
          @remove="removeSkill"
          @open="openDetail(sk)"
        />
      </div>
      <el-empty v-else description="暂无技能" />
    </div>

    <!-- 导入对话框 -->
    <el-dialog title="导入技能" :visible.sync="showImportDialog" width="520px">
      <p class="import-hint">
        支持 <strong>.md</strong> 或 <strong>.zip</strong>。MD 文件需含 YAML 头，例如：
      </p>
      <pre class="import-example">---
name: my-skill
name-cn: 我的技能
description: 技能描述
---
# 正文...</pre>
      <p class="import-hint">导入后会出现在「我创建的」。</p>
      <el-upload
        drag
        action=""
        :http-request="handleImportUpload"
        :show-file-list="false"
        accept=".zip,.md"
        :multiple="false"
      >
        <i class="el-icon-upload"></i>
        <div>拖拽 ZIP/MD 文件或点击上传</div>
      </el-upload>
      <span slot="footer"><el-button @click="showImportDialog = false">取消</el-button></span>
    </el-dialog>

    <!-- 技能详情弹窗 -->
    <el-dialog :title="detailSkill.nameCn || detailSkill.name" :visible.sync="showDetailDialog" width="640px" top="5vh">
      <div v-if="detailSkill" class="skill-detail">
        <div class="sd-header">
          <div class="sd-icon" :style="{ background: detailSkill.color }">{{ detailSkill.icon }}</div>
          <div>
            <h3>{{ detailSkill.nameCn || detailSkill.name }}</h3>
            <p>{{ detailSkill.publisher || '官方内置' }}</p>
          </div>
        </div>
        <div class="sd-meta-row">
          <span v-if="detailSkill.isAdded" class="badge-added">已添加</span>
          <span v-else class="badge-available">可添加</span>
          <span v-if="detailSkill.isFeatured" class="badge-featured">⭐ 精选</span>
          <span v-if="detailSkill.tags" class="sd-tags">
            <span v-for="t in detailSkill.tags" :key="t" class="sd-tag">{{ t }}</span>
          </span>
        </div>
        <p class="sd-desc">{{ detailSkill.desc || '暂无描述' }}</p>
        <div v-if="detailSkill.body" class="sd-preview">
          <h4>SKILL.md 预览</h4>
          <pre class="sd-preview-content">{{ previewBody }}</pre>
        </div>
      </div>
      <span slot="footer">
        <el-button @click="showDetailDialog = false">关闭</el-button>
        <el-button v-if="!detailSkill.isAdded" type="primary" @click="addSkill(detailSkill); showDetailDialog = false">添加到我的技能</el-button>
      </span>
    </el-dialog>
  </div>
</template>

<script>
import SkillMarketCard from './SkillMarketCard'
import MySkillCard from './MySkillCard'
import {
  fetchUserSkillNames,
  updateUserSkill,
  fetchSkillContent,
  importSkillFile,
  exportMySkills,
} from '@/api/skill'
import { invalidateMentionSkillCache } from '@/services/mention/mentionDataService'

const COLORS = ['#7c5cfc', '#10b981', '#f59e0b', '#06b6d4', '#8b5cf6', '#ef4444']

export default {
  name: 'SkillsPage',
  components: { SkillMarketCard, MySkillCard },
  props: { skills: { type: Array, default: () => [] } },
  async created() {
    await this.reloadAddedSkills()
  },
  watch: {
    async view(val) {
      if (val === 'mine') await this.reloadAddedSkills()
    },
  },
  data() {
    return {
      view: 'market',
      searchQuery: '',
      searchTimer: null,
      addedSkillNames: [],
      myTab: 'created',
      myTabs: [
        { key: 'created', label: '我创建的' },
        { key: 'library', label: '从技能库添加' }
      ],
      page: 1,
      pageSize: 12,
      showImportDialog: false,
      showDetailDialog: false,
      detailSkill: {},
      sortDialogVisible: false,
    }
  },
  computed: {
    normalizedSkills() {
      return (this.skills || []).map((s, i) => ({
        ...s,
        desc: s.desc || s.description || '',
        icon: (s.nameCn || s.name || 'S').charAt(0).toUpperCase(),
        color: COLORS[i % COLORS.length],
        publisher: s.author || s.publisher || '官方',
        isFeatured: i < 2,
        _enabled: s.status !== 'inactive',
      }))
    },
    marketSkills() {
      return this.normalizedSkills.map(sk => ({ ...sk, isAdded: this.addedSkillNames.includes(sk.name) }))
    },
    searchedMarketSkills() {
      const q = this.searchQuery.trim().toLowerCase()
      if (!q) return this.marketSkills
      return this.marketSkills.filter(sk =>
        sk.name.toLowerCase().includes(q)
        || (sk.nameCn || '').toLowerCase().includes(q)
        || (sk.desc || '').toLowerCase().includes(q)
      )
    },
    pagedMarketSkills() {
      return this.searchedMarketSkills
        .filter(sk => sk.source === 'system' && sk.status !== 'inactive')
        .slice(0, this.page * this.pageSize)
    },
    hasMoreMarket() { return this.pagedMarketSkills.length < this.searchedMarketSkills.length },
    mySkills() { return this.marketSkills.filter(sk => this.addedSkillNames.includes(sk.name)) },
    filteredMySkills() {
      const isEnabled = sk => sk.status !== 'inactive'
      if (this.myTab === 'created') {
        return this.marketSkills.filter(sk => sk.source !== 'system')
      }
      // 从技能库添加：已启用的内置（已添加）+ 已启用的自建
      const systemAdded = this.marketSkills.filter(sk =>
        sk.source === 'system' && isEnabled(sk) && this.addedSkillNames.includes(sk.name)
      )
      const userEnabled = this.marketSkills.filter(sk =>
        sk.source !== 'system' && isEnabled(sk)
      )
      const merged = new Map()
      systemAdded.forEach(sk => merged.set(sk.name, sk))
      userEnabled.forEach(sk => merged.set(sk.name, sk))
      return Array.from(merged.values())
    },
    previewBody() {
      const b = this.detailSkill.body || ''
      return b.length > 2000 ? b.substring(0, 2000) + '\n... (内容过长，仅显示前2000字)' : b
    }
  },
  methods: {
    async reloadAddedSkills() {
      try {
        this.addedSkillNames = await fetchUserSkillNames()
      } catch (e) { /* ignore */ }
    },
    onSearchInput() {
      clearTimeout(this.searchTimer)
      this.searchTimer = setTimeout(() => { this.page = 1 }, 300)
    },
    doSearch() { this.page = 1 },
    loadMore() { this.page++ },
    async addSkill(sk) {
      try {
        await updateUserSkill(sk.name, 'add')
        if (!this.addedSkillNames.includes(sk.name)) {
          this.addedSkillNames.push(sk.name)
        }
        invalidateMentionSkillCache()
        this.$message.success('已添加: ' + (sk.nameCn || sk.name))
      } catch (e) {
        this.$message.error(e.message || '添加失败')
      }
    },
    async removeSkill(sk) {
      try {
        await updateUserSkill(sk.name, 'remove')
        const i = this.addedSkillNames.indexOf(sk.name)
        if (i >= 0) this.addedSkillNames.splice(i, 1)
        invalidateMentionSkillCache()
        this.$message.success('已移除')
      } catch (e) {
        this.$message.error(e.message || '移除失败')
      }
    },
    openDetail(sk) {
      this.detailSkill = { ...sk, body: '', tags: sk.tags || [] }
      this.showDetailDialog = true
      fetchSkillContent(sk.name)
        .then(content => {
          if (content) this.detailSkill.body = content
        })
        .catch(() => {})
    },
    onToggleSkill(sk) { this.$emit('toggle-skill', sk) },
    async exportSkills() {
      try {
        await exportMySkills()
        this.$message.success('导出成功')
      } catch (e) {
        this.$message.error(e.message || '导出失败')
      }
    },
    async handleImportUpload({ file }) {
      try {
        const name = await importSkillFile(file)
        await this.reloadAddedSkills()
        invalidateMentionSkillCache()
        this.$emit('refresh')
        this.view = 'mine'
        this.myTab = 'created'
        this.$message.success('导入成功' + (name ? ': ' + name : ''))
        this.showImportDialog = false
      } catch (e) {
        this.$message.error(e.message || '导入失败')
      }
    },
  }
}
</script>

<style scoped>
.skills-page { height:100%; overflow-y:auto; padding:28px 32px 40px; }
.page-header { display:flex; justify-content:space-between; align-items:flex-start; margin-bottom:24px; flex-wrap:wrap; gap:16px; }
.page-header h1 { font-size:28px; font-weight:700; color:#1a1a2e; margin:0 0 4px; }
.page-header p { color:#888; font-size:14px; margin:0; }
.header-actions { display:flex; gap:8px; flex-wrap:wrap; }
.btn-import, .btn-export, .btn-mine { display:inline-flex; align-items:center; gap:6px; padding:8px 18px; border:1px solid #e0e0e0; border-radius:8px; background:#fff; cursor:pointer; font-size:13px; transition:all .15s; }
.btn-import:hover, .btn-export:hover, .btn-mine:hover { border-color:#7c5cfc; color:#7c5cfc; }
.search-bar { display:flex; gap:8px; margin-bottom:20px; }
.search-bar input { flex:1; padding:10px 18px; border:1px solid #e0e0e0; border-radius:10px; font-size:14px; outline:none; }
.search-bar input:focus { border-color:#7c5cfc; }
.search-bar button { padding:10px 20px; background:#7c5cfc; color:#fff; border:none; border-radius:10px; cursor:pointer; font-size:14px; }
.skill-hint { font-size:13px; color:#999; margin:0 0 16px; line-height:1.6; }
.skill-grid { display:grid; grid-template-columns:repeat(3,1fr); gap:16px; }
.my-skill-grid { display:grid; grid-template-columns:repeat(4,1fr); gap:16px; }
@media(max-width:1200px){.skill-grid{grid-template-columns:repeat(2,1fr)}.my-skill-grid{grid-template-columns:repeat(3,1fr)}}
@media(max-width:700px){.skill-grid,.my-skill-grid{grid-template-columns:1fr}}
.load-more { text-align:center; padding:20px; color:#7c5cfc; cursor:pointer; font-size:13px; }
.load-more:hover { text-decoration:underline; }
.back-btn { display:inline-flex; align-items:center; gap:4px; border:1px solid #e0e0e0; border-radius:8px; background:#fff; padding:6px 14px; font-size:13px; color:#666; cursor:pointer; margin-bottom:20px; }
.tab-bar { display:inline-flex; background:#f0f0f3; border-radius:10px; padding:4px; margin-bottom:16px; }
.tab-bar button { padding:8px 24px; border:none; border-radius:8px; background:transparent; font-size:13px; color:#666; cursor:pointer; transition:all .15s; }
.tab-bar button.active { background:#fff; color:#1a1a2e; font-weight:500; box-shadow:0 1px 3px rgba(0,0,0,.06); }
.skill-detail .sd-header { display:flex; align-items:center; gap:16px; margin-bottom:16px; }
.sd-icon { width:56px; height:56px; border-radius:14px; color:#fff; display:flex; align-items:center; justify-content:center; font-size:24px; font-weight:700; }
.sd-header h3 { margin:0 0 4px; font-size:18px; }
.sd-header p { margin:0; color:#888; font-size:13px; }
.sd-desc { color:#555; line-height:1.7; margin-bottom:12px; }
.sd-meta { display:flex; gap:8px; flex-wrap:wrap; }
.badge-added { background:#dcfce7; color:#16a34a; padding:4px 10px; border-radius:6px; font-size:12px; font-weight:500; }
.badge-available { background:#f0f0f0; color:#888; padding:4px 10px; border-radius:6px; font-size:12px; }
.badge-featured { background:#fef3c7; color:#d97706; padding:4px 10px; border-radius:6px; font-size:12px; }
.sd-meta-row { display:flex; gap:8px; align-items:center; flex-wrap:wrap; margin-bottom:12px; }
.sd-tags { display:flex; gap:4px; flex-wrap:wrap; }
.sd-tag { font-size:11px; background:#f0f0f0; padding:2px 8px; border-radius:4px; color:#666; }
.sd-preview { margin-top:16px; }
.sd-preview h4 { font-size:13px; color:#888; margin:0 0 8px; }
.sd-preview-content { background:#f8f8fc; border:1px solid #e8e8ec; border-radius:8px; padding:12px; font-size:12px; line-height:1.6; max-height:300px; overflow-y:auto; white-space:pre-wrap; word-break:break-word; }
.import-hint { font-size:13px; color:#666; line-height:1.6; margin:0 0 8px; }
.import-example { background:#f8f8fc; border:1px solid #e8e8ec; border-radius:8px; padding:10px 12px; font-size:12px; line-height:1.5; margin:0 0 12px; white-space:pre-wrap; }
</style>
