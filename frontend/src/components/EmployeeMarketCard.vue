<template>
  <div class="emp-card-wrap" @click="$emit('open', employee)">
    <div class="emp-card">
      <div class="emp-card-body">
        <span v-if="employee.isFeatured" class="featured-badge" title="精选">
          <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 15l-2 5 2-1 2 1-2-5"/><circle cx="12" cy="8" r="6"/></svg>
        </span>
        <div class="emp-info">
          <h3 class="emp-name">{{ employee.name }}</h3>
          <span v-if="employee.roleTitle" class="emp-role-pill">{{ employee.roleTitle }}</span>
          <p class="emp-desc">{{ employee.desc || '暂无描述' }}</p>
        </div>
        <button type="button" class="emp-chat-btn" @click.stop="$emit('chat', employee)">
          <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/></svg>
          对话
        </button>
      </div>
      <div class="emp-card-footer">
        <span class="footer-publisher">
          <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
          {{ employee.publisher || '官方内置' }}
        </span>
      </div>
    </div>
    <div class="emp-avatar" :style="{ background: employee.color || '#7c5cfc' }">
      {{ employee.avatar || employee.name.charAt(0) }}
    </div>
  </div>
</template>

<script>
export default {
  name: 'EmployeeMarketCard',
  props: {
    employee: { type: Object, required: true },
  },
}
</script>

<style scoped>
.emp-card-wrap {
  position: relative;
  padding-top: 40px;
  cursor: pointer;
  min-width: 0;
}
.emp-card {
  border: 1px solid #e8e8ec;
  border-radius: 12px;
  background: #fff;
  box-shadow: 0 1px 3px rgba(0,0,0,0.04);
  transition: all 0.25s ease;
  overflow: hidden;
}
.emp-card-wrap:hover .emp-card {
  transform: translateY(-4px);
  box-shadow: 0 12px 40px rgba(0,0,0,0.06);
  border-color: #d0d0d8;
}
.emp-avatar {
  position: absolute;
  top: 0;
  left: 50%;
  transform: translateX(-50%);
  width: 80px;
  height: 80px;
  border-radius: 50%;
  border: 4px solid #fff;
  box-shadow: 0 2px 8px rgba(0,0,0,0.08);
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  font-size: 28px;
  font-weight: 600;
  z-index: 2;
  transition: transform 0.25s ease;
}
.emp-card-wrap:hover .emp-avatar {
  transform: translateX(-50%) translateY(-4px);
}
.emp-card-body {
  padding: 52px 20px 16px;
  position: relative;
}
.featured-badge {
  position: absolute;
  top: 12px;
  right: 12px;
  width: 28px;
  height: 28px;
  border-radius: 8px;
  background: rgba(249, 115, 22, 0.1);
  color: #f97316;
  display: flex;
  align-items: center;
  justify-content: center;
}
.emp-info {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  gap: 8px;
  min-height: 120px;
  width: 100%;
  min-width: 0;
}
.emp-name {
  font-size: 18px;
  font-weight: 600;
  color: #1a1a2e;
  margin: 0;
  width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.emp-role-pill {
  display: block;
  width: 100%;
  box-sizing: border-box;
  padding: 2px 10px;
  border-radius: 8px;
  border: 1px solid #ececf1;
  background: #f5f5f7;
  font-size: 12px;
  color: #666;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.emp-desc {
  font-size: 13px;
  line-height: 1.6;
  color: #888;
  margin: 4px 0 0;
  display: -webkit-box;
  -webkit-line-clamp: 3;
  -webkit-box-orient: vertical;
  overflow: hidden;
  width: 100%;
}
.emp-chat-btn {
  width: 100%;
  margin-top: 16px;
  height: 36px;
  border: 1px solid #e8e8ec;
  border-radius: 8px;
  background: #fff;
  color: #333;
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  transition: all 0.15s ease;
}
.emp-chat-btn:hover {
  border-color: #1a1a2e;
  color: #1a1a2e;
}
.emp-card-footer {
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
.footer-publisher svg { color: #7c5cfc; flex-shrink: 0; }
</style>
