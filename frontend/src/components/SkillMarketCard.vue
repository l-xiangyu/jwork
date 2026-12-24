<template>
  <div class="skill-card" @click="$emit('open', skill)">
    <div class="skill-card-inner">
      <div class="skill-thumb" :style="{ background: skill.color || '#7c5cfc' }">
        {{ skill.icon || (skill.nameCn || skill.name || 'S').charAt(0).toUpperCase() }}
      </div>
      <div class="skill-main">
        <div class="skill-head">
          <h3 class="skill-name">{{ skill.nameCn || skill.name }}</h3>
          <span v-if="skill.isFeatured" class="featured-badge" title="精选">
            <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 15l-2 5 2-1 2 1-2-5"/><circle cx="12" cy="8" r="6"/></svg>
          </span>
        </div>
        <p class="skill-desc">{{ skill.desc || skill.description || '暂无描述' }}</p>
        <button
          type="button"
          class="skill-action-btn"
          :class="{ added: skill.isAdded }"
          @click.stop="$emit(skill.isAdded ? 'open' : 'add', skill)"
        >
          {{ skill.isAdded ? '已添加' : '添加到我的技能' }}
        </button>
      </div>
    </div>
    <div class="skill-footer">
      <span class="footer-publisher">
        <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
        {{ skill.publisher || '官方内置' }}
      </span>
    </div>
  </div>
</template>

<script>
export default {
  name: 'SkillMarketCard',
  props: {
    skill: { type: Object, required: true },
  },
}
</script>

<style scoped>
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
.skill-head {
  display: flex;
  align-items: flex-start;
  gap: 6px;
  margin-bottom: 6px;
}
.skill-name {
  font-size: 16px;
  font-weight: 600;
  color: #1a1a2e;
  margin: 0;
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.featured-badge {
  width: 24px;
  height: 24px;
  border-radius: 6px;
  background: rgba(249, 115, 22, 0.1);
  color: #f97316;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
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
.skill-action-btn:hover { border-color: #1a1a2e; }
.skill-action-btn.added {
  color: #888;
  background: #f5f5f7;
  cursor: default;
}
.skill-footer {
  border-top: 1px solid #f0f0f0;
  background: #fafafa;
  padding: 10px 16px;
  display: flex;
  align-items: center;
  justify-content: space-between;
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
</style>
