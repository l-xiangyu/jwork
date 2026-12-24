<template>
  <div class="self-media-file-viewer" data-testid="self-media-file-viewer">
    <div v-if="loading" class="viewer-state" data-testid="self-media-loading">
      <span class="loading-spinner" />
      <span>加载自媒体项目中…</span>
    </div>
    <template v-else>
      <div v-if="availablePlatforms.length > 1" class="platform-tabs" data-testid="platform-tabs">
        <button
          v-for="platform in availablePlatforms"
          :key="platform.id"
          type="button"
          class="platform-tab"
          :class="{ active: platform.id === activePlatform }"
          @click="activePlatform = platform.id"
        >
          <span class="platform-icon">{{ platform.icon }}</span>
          <span>{{ platform.label }}</span>
        </button>
      </div>

      <div v-if="!availablePlatforms.length" class="viewer-empty" data-testid="self-media-empty">
        <span class="empty-icon">📱</span>
        <p>暂无自媒体帖子</p>
        <p class="hint">AI 生成帖子后将在此展示</p>
      </div>

      <div v-else class="posts-panel">
        <div class="panel-header">
          <span class="platform-icon-lg">{{ currentPlatformMeta.icon }}</span>
          <span class="panel-title">{{ currentPlatformMeta.label }}</span>
          <span class="post-count">{{ currentPosts.length }} 篇帖子</span>
        </div>
        <div class="posts-list">
          <article
            v-for="post in currentPosts"
            :key="post.id"
            class="post-card"
            data-testid="self-media-post-card"
          >
            <div class="post-icon">{{ currentPlatformMeta.icon }}</div>
            <div class="post-body">
              <div class="post-title">{{ post.title }}</div>
              <div class="post-meta">
                <span v-if="post.status" class="post-status">{{ post.status }}</span>
                <span v-if="post.updated_at" class="post-time">{{ post.updated_at }}</span>
              </div>
            </div>
          </article>
        </div>
      </div>
    </template>
  </div>
</template>

<script>
import { SELF_MEDIA_PLATFORMS } from '@/utils/specialFilePreview'

export default {
  name: 'SelfMediaFileViewer',
  props: {
    data: { type: Object, default: () => ({ platforms: [], postsByPlatform: {} }) },
    loading: { type: Boolean, default: false },
  },
  data() {
    return {
      activePlatform: '',
    }
  },
  computed: {
    availablePlatforms() {
      const ids = (this.data && this.data.platforms) || []
      return SELF_MEDIA_PLATFORMS.filter((p) => ids.includes(p.id))
    },
    currentPlatformMeta() {
      const found = SELF_MEDIA_PLATFORMS.find((p) => p.id === this.activePlatform)
      return found || SELF_MEDIA_PLATFORMS[0] || { id: '', label: '', icon: '📱' }
    },
    currentPosts() {
      const map = (this.data && this.data.postsByPlatform) || {}
      return map[this.activePlatform] || []
    },
  },
  watch: {
    availablePlatforms: {
      immediate: true,
      handler(platforms) {
        if (!platforms.length) {
          this.activePlatform = ''
          return
        }
        if (!platforms.find((p) => p.id === this.activePlatform)) {
          this.activePlatform = platforms[0].id
        }
      },
    },
  },
}
</script>

<style scoped>
.self-media-file-viewer {
  height: 100%;
  display: flex;
  flex-direction: column;
  min-height: 0;
  background: #fff;
}
.viewer-state,
.viewer-empty {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  color: #6b7280;
  font-size: 13px;
}
.loading-spinner {
  width: 20px;
  height: 20px;
  border: 2px solid #e5e7eb;
  border-top-color: #7c5cfc;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}
@keyframes spin { to { transform: rotate(360deg); } }
.empty-icon { font-size: 36px; }
.viewer-empty .hint { font-size: 12px; color: #d1d5db; }
.platform-tabs {
  display: flex;
  gap: 8px;
  padding: 12px 16px;
  border-bottom: 1px solid #e5e7eb;
  overflow-x: auto;
}
.platform-tab {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 6px 12px;
  border-radius: 999px;
  border: 1px solid #e5e7eb;
  background: #fff;
  font-size: 12px;
  color: #374151;
  cursor: pointer;
  white-space: nowrap;
}
.platform-tab.active {
  border-color: #7c5cfc;
  background: #f5f3ff;
  color: #6d28d9;
  font-weight: 600;
}
.platform-icon { font-size: 14px; }
.posts-panel {
  flex: 1;
  overflow: auto;
  padding: 16px;
}
.panel-header {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;
}
.platform-icon-lg { font-size: 20px; }
.panel-title {
  font-size: 15px;
  font-weight: 600;
  color: #111827;
}
.post-count {
  margin-left: auto;
  font-size: 12px;
  color: #9ca3af;
}
.posts-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.post-card {
  display: flex;
  gap: 12px;
  padding: 12px;
  border: 1px solid #e5e7eb;
  border-radius: 10px;
  background: #fafafa;
}
.post-icon {
  width: 36px;
  height: 36px;
  border-radius: 8px;
  background: #fff;
  border: 1px solid #e5e7eb;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 18px;
  flex-shrink: 0;
}
.post-title {
  font-size: 14px;
  font-weight: 500;
  color: #111827;
}
.post-meta {
  display: flex;
  gap: 8px;
  margin-top: 4px;
  font-size: 12px;
  color: #9ca3af;
}
.post-status {
  padding: 1px 6px;
  border-radius: 4px;
  background: #ecfdf5;
  color: #059669;
}
</style>
