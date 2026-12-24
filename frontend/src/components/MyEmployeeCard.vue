<template>
  <div class="my-emp-card-wrap">
    <div class="my-emp-card">
      <div class="my-emp-body">
        <div class="my-emp-name-row">
          <h3 class="my-emp-name">{{ employee.name || '未命名员工' }}</h3>
          <span v-if="employee.publishStatus === 'published'" class="status-badge published">已发布</span>
          <span v-else-if="employee.publishStatus === 'deprecated'" class="status-badge deprecated">已下架</span>
          <span v-else class="status-badge draft">草稿</span>
        </div>
        <div v-if="employee.tags && employee.tags.length" class="my-emp-tags">
          <span v-for="tag in employee.tags" :key="tag" class="tag">{{ tag }}</span>
        </div>
        <p class="my-emp-desc">{{ employee.desc || '暂无描述' }}</p>
        <div class="my-emp-actions">
          <button v-if="employee.publishStatus !== 'published'" type="button" class="btn-publish" @click="$emit('publish', employee)">
            发布
          </button>
          <button v-else type="button" class="btn-deprecate" @click="$emit('deprecate', employee)">
            下架
          </button>
          <button type="button" class="btn-delete" @click="$emit('delete', employee)">
            删除
          </button>
        </div>
      </div>
      <div class="my-emp-footer">
        <span class="footer-label">我创建的</span>
        <span class="footer-version">{{ employee.version ? 'v' + employee.version : '未发布' }}</span>
      </div>
    </div>
    <div class="my-emp-avatar" :style="{ background: employee.color || '#6366f1' }">
      {{ employee.avatar || (employee.name || '?').charAt(0) }}
    </div>
  </div>
</template>

<script>
export default {
  name: 'MyEmployeeCard',
  props: { employee: { type: Object, required: true } }
}
</script>

<style scoped>
.my-emp-card-wrap {
  position: relative;
  padding-top: 36px;
  min-width: 0;
}
.my-emp-card {
  border: 1px solid #e8e8ec;
  border-radius: 8px;
  background: #fff;
  box-shadow: 0 1px 3px rgba(0,0,0,0.04);
  overflow: visible;
}
.my-emp-avatar {
  position: absolute;
  top: 0;
  left: 50%;
  transform: translateX(-50%);
  width: 72px;
  height: 72px;
  border-radius: 50%;
  border: 3px solid #fff;
  box-shadow: 0 2px 8px rgba(0,0,0,0.08);
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  font-size: 24px;
  font-weight: 600;
  z-index: 2;
}
.my-emp-body {
  padding: 44px 16px 14px;
}
.my-emp-name-row {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  margin-bottom: 8px;
  width: 100%;
  min-width: 0;
}
.my-emp-name {
  font-size: 16px;
  font-weight: 600;
  color: #1a1a2e;
  margin: 0;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.status-badge {
  font-size: 10px;
  font-weight: 600;
  padding: 2px 8px;
  border-radius: 10px;
  white-space: nowrap;
}
.status-badge.published { background: #d1fae5; color: #065f46; }
.status-badge.draft { background: #fef3c7; color: #92400e; }
.status-badge.deprecated { background: #fce4ec; color: #c62828; }
.my-emp-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  justify-content: center;
  margin-bottom: 8px;
}
.tag {
  padding: 2px 8px;
  border-radius: 6px;
  border: 1px solid #ececf1;
  background: #f9f9fb;
  font-size: 11px;
  color: #666;
}
.my-emp-desc {
  font-size: 12px;
  color: #999;
  text-align: center;
  margin: 0 0 12px;
  min-height: 36px;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.my-emp-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  justify-content: center;
}
.btn-publish, .btn-deprecate, .btn-delete {
  height: 32px;
  padding: 0 16px;
  border: 1px solid #e8e8ec;
  border-radius: 8px;
  background: #fff;
  font-size: 12px;
  cursor: pointer;
}
.btn-publish { color: #065f46; border-color: #10b981; }
.btn-publish:hover { background: #dcfce7; }
.btn-deprecate { color: #d97706; border-color: #f59e0b; }
.btn-deprecate:hover { background: #fef3c7; }
.btn-delete { color: #ef4444; border-color: #fca5a5; }
.btn-delete:hover { background: #fee2e2; }
.my-emp-footer {
  border-top: 1px solid #f0f0f0;
  background: #f7f7f9;
  padding: 8px 14px;
  border-radius: 0 0 8px 8px;
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.footer-label { font-size: 12px; color: #888; }
.footer-version {
  font-size: 11px;
  font-weight: 600;
  color: #999;
  padding: 2px 8px;
  border-radius: 6px;
  border: 1px solid #ececf1;
  background: #fff;
}
</style>
