<template>
  <div class="deleted-file-viewer" data-testid="deleted-file-viewer">
    <div class="deleted-header">
      <span class="file-icon">📄</span>
      <span class="file-name">{{ fileName }}</span>
      <span class="deleted-badge">已删除</span>
    </div>
    <div class="deleted-body">
      <div class="error-icon">⚠️</div>
      <p class="deleted-message">该文件已被删除，无法预览内容</p>
    </div>
  </div>
</template>

<script>
export default {
  name: 'DeletedFileViewer',
  props: {
    fileName: { type: String, default: '未知文件' },
  },
}
</script>

<style scoped>
.deleted-file-viewer {
  height: 100%;
  display: flex;
  flex-direction: column;
  background: #fff;
}
.deleted-header {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 16px;
  border-bottom: 1px solid #fecaca;
  background: #fff;
}
.file-name {
  font-size: 14px;
  color: #ef4444;
  text-decoration: line-through;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.deleted-badge {
  flex-shrink: 0;
  font-size: 12px;
  color: #ef4444;
}
.deleted-body {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 40px 20px;
}
.error-icon { font-size: 40px; }
.deleted-message {
  margin: 0;
  font-size: 14px;
  color: #6b7280;
  text-align: center;
}
</style>
