<template>
  <div class="video-file-viewer" data-testid="video-file-viewer">
    <!-- Loading -->
    <div v-if="loading" class="viewer-state" data-testid="video-loading">
      <span class="loading-spinner" />
      <span>加载中…</span>
    </div>

    <!-- Error -->
    <div v-else-if="videoError" class="viewer-state" data-testid="video-error">
      <p>视频加载失败</p>
      <p class="hint">{{ videoError }}</p>
    </div>

    <!-- Invalid -->
    <div v-else-if="!src" class="viewer-state" data-testid="video-invalid">
      <p>无效的视频文件</p>
    </div>

    <!-- Player -->
    <video
      v-else
      ref="videoEl"
      :key="src"
      :src="src"
      class="video-player"
      controls
      preload="auto"
      playsinline
      controlslist="nodownload"
      data-testid="video-element"
      @loadeddata="onLoadedData"
      @error="onVideoError"
    >
      您的浏览器不支持视频播放
    </video>
  </div>
</template>

<script>
/**
 * 视频播放器 — 对齐原版 VideoPreview
 * 使用 HTML5 <video> 原生控件（替代 xgplayer）
 * 状态：加载中 / 错误 / 无效文件 / 正常播放
 */
export default {
  name: 'VideoFileViewer',
  props: {
    src: { type: String, default: '' },
  },
  data() {
    return {
      loading: true,
      videoError: '',
    }
  },
  watch: {
    src() {
      this.loading = true
      this.videoError = ''
    },
  },
  methods: {
    onLoadedData() {
      this.loading = false
      this.videoError = ''
    },
    onVideoError() {
      this.loading = false
      const el = this.$refs.videoEl
      if (el && el.error) {
        const codes = { 1: '加载中止', 2: '网络错误', 3: '解码错误', 4: '不支持的格式' }
        this.videoError = codes[el.error.code] || '未知错误'
      } else {
        this.videoError = '视频无法播放'
      }
    },
  },
}
</script>

<style scoped>
.video-file-viewer {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #000;
  position: relative;
}

.viewer-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  height: 100%;
  color: #999;
  font-size: 14px;
  gap: 8px;
}
.viewer-state .hint { font-size: 12px; color: #666; }

.loading-spinner {
  width: 20px;
  height: 20px;
  border: 2px solid rgba(255,255,255,0.15);
  border-top-color: #7c5cfc;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}
@keyframes spin { to { transform: rotate(360deg); } }

.video-player {
  width: 100%;
  height: 100%;
  max-height: 100%;
  outline: none;
}
</style>
