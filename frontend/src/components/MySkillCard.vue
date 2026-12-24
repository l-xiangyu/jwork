<template>
  <!-- 从技能库添加：与技能市场卡片同版式 -->
  <div v-if="variant === 'library'" class="skill-card" @click="$emit('open', skill)">
    <div class="skill-card-inner">
      <div class="skill-thumb" :style="{ background: skill.color || '#7c5cfc' }">
        {{ skill.icon || (skill.nameCn || skill.name || 'S').charAt(0).toUpperCase() }}
      </div>
      <div class="skill-main">
        <h3 class="skill-name">{{ skill.nameCn || skill.name }}</h3>
        <p class="skill-desc">{{ skill.desc || skill.description || '暂无描述' }}</p>
        <button type="button" class="skill-action-btn remove-btn" @click.stop="onRemove">移除</button>
      </div>
    </div>
    <div class="skill-footer">
      <span class="footer-publisher">
        <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
        {{ skill.publisher || (skill.source === 'system' ? '官方内置' : '我创建的') }}
      </span>
    </div>
  </div>

  <!-- 我创建的 -->
  <div v-else class="my-skill-card" @click="$emit('open', skill)">
    <div class="card-head">
      <div class="skill-thumb owned-thumb" :style="{ background: skill.color || '#6366f1' }">
        {{ skill.icon || (skill.nameCn || skill.name || 'S').charAt(0).toUpperCase() }}
      </div>
    </div>
    <div class="card-body">
      <h3 class="owned-name">{{ skill.nameCn || skill.name }}</h3>
      <p class="owned-desc">{{ skill.desc || skill.description || '暂无描述' }}</p>
      <div class="owned-actions" @click.stop>
        <button type="button" class="btn-toggle" @click="onToggle">
          {{ skill.status !== 'inactive' ? '停用' : '启用' }}
        </button>
        <button type="button" class="btn-remove" @click="onRemove">移除</button>
      </div>
    </div>
    <div class="card-footer">
      <span class="footer-label">我创建的</span>
    </div>
  </div>
</template>

<script>
export default {
  name: 'MySkillCard',
  props: {
    skill: { type: Object, required: true },
    /** library=从技能库添加（市场同版式）；owned=我创建的 */
    variant: { type: String, default: 'owned' },
  },
  methods: {
    onToggle() {
      this.$emit('toggle', this.skill)
    },
    onRemove() {
      this.$emit('remove', this.skill)
    },
  },
}
</script>

<style scoped>
/* —— 从技能库添加：与 SkillMarketCard 一致 —— */
.skill-card {
  border: 1px solid #e8e8ec;
  border-radius: 12px;
  background: #fff;
  box-shadow: 0 1px 3px rgba(0,0,0,0.04);
  overflow: hidden;
  cursor: pointer;
  transition: all 0.25s ease;
  display: flex;
  flex-direction: column;
}
.skill-card:hover {
  transform: translateY(-4px);
  box-shadow: 0 12px 40px rgba(0,0,0,0.06);
  border-color: #d0d0d8;
}
.skill-card-inner {
  display: flex;
  gap: 14px;
  padding: 20px;
  flex: 1;
}
.skill-thumb {
  width: 56px;
  height: 56px;
  border-radius: 12px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  font-size: 22px;
  font-weight: 600;
  border: 1px solid rgba(0,0,0,0.06);
}
.skill-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}
.skill-name {
  font-size: 16px;
  font-weight: 600;
  color: #1a1a2e;
  margin: 0 0 6px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.skill-desc {
  font-size: 13px;
  line-height: 1.55;
  color: #888;
  margin: 0 0 12px;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  flex: 1;
}
.skill-action-btn {
  width: 100%;
  height: 34px;
  border: 1px solid #e8e8ec;
  border-radius: 8px;
  background: #fff;
  color: #333;
  font-size: 12px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.15s ease;
}
.skill-action-btn.remove-btn:hover {
  border-color: #ef4444;
  color: #ef4444;
  background: #fef2f2;
}
.skill-footer {
  border-top: 1px solid #f0f0f0;
  background: #fafafa;
  padding: 10px 16px;
  display: flex;
  align-items: center;
}
.footer-publisher {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: #888;
  font-weight: 500;
}
.footer-publisher svg { color: #7c5cfc; }

/* —— 我创建的 —— */
.my-skill-card {
  border: 1px solid #e8e8ec;
  border-radius: 12px;
  background: #fff;
  box-shadow: 0 1px 3px rgba(0,0,0,0.04);
  overflow: hidden;
  transition: all 0.25s ease;
  cursor: pointer;
}
.my-skill-card:hover {
  border-color: #d0d0d8;
  box-shadow: 0 8px 24px rgba(0,0,0,0.05);
}
.card-head {
  padding: 16px 16px 0;
}
.owned-thumb {
  width: 48px;
  height: 48px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  font-size: 20px;
  font-weight: 600;
  flex-shrink: 0;
}
.card-body {
  padding: 12px 16px 16px;
}
.owned-name {
  font-size: 15px;
  font-weight: 600;
  color: #1a1a2e;
  margin: 0 0 6px;
}
.owned-desc {
  font-size: 12px;
  line-height: 1.5;
  color: #888;
  margin: 0 0 12px;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.owned-actions {
  display: flex;
  gap: 8px;
}
.btn-toggle, .btn-remove {
  flex: 1;
  height: 32px;
  border: 1px solid #e8e8ec;
  border-radius: 8px;
  background: #fff;
  font-size: 12px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.15s ease;
}
.btn-toggle:hover { border-color: #e6a23c; color: #e6a23c; }
.btn-remove:hover { border-color: #ef4444; color: #ef4444; background: #fef2f2; }
.card-footer {
  border-top: 1px solid #f0f0f0;
  background: #fafafa;
  padding: 8px 16px;
}
.footer-label { font-size: 12px; color: #888; }
</style>
