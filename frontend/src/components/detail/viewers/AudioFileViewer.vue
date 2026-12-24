<template>
  <div class="audio-file-viewer" data-testid="audio-file-viewer">
    <!-- Loading -->
    <div v-if="loading" class="viewer-state" data-testid="audio-loading">
      <span class="loading-spinner" />
      <span>加载中…</span>
    </div>

    <!-- Error -->
    <div v-else-if="audioError" class="viewer-state" data-testid="audio-error">
      <p>音频加载失败</p>
      <p class="hint">{{ audioError }}</p>
    </div>

    <!-- Invalid -->
    <div v-else-if="!src" class="viewer-state" data-testid="audio-invalid">
      <p>无效的音频文件</p>
    </div>

    <!-- Custom Player UI -->
    <div v-else class="audio-player" data-testid="audio-player-ui">
      <!-- Hidden native audio -->
      <audio
        ref="audioEl"
        :key="src"
        :src="src"
        preload="auto"
        data-testid="audio-element"
        @loadeddata="onLoadedData"
        @error="onAudioError"
        @timeupdate="onTimeUpdate"
        @ended="onEnded"
        @play="onPlay"
        @pause="onPause"
      />

      <!-- Controls -->
      <div class="audio-controls">
        <!-- Left: Play/Pause + progress -->
        <div class="controls-left">
          <!-- Play/Pause -->
          <button
            class="ctrl-btn play-btn"
            data-testid="audio-play-btn"
            @click="togglePlay"
          >
            <span v-if="playing">❚❚</span>
            <span v-else>▶</span>
          </button>

          <!-- Time + Progress -->
          <div class="progress-wrap">
            <span class="time-label" data-testid="audio-current-time">{{ currentTimeText }}</span>
            <div
              class="progress-track"
              data-testid="audio-progress-track"
              @click="onProgressClick"
              @mousedown="onProgressDragStart"
            >
              <div
                class="progress-fill"
                :style="{ width: progressPercent + '%' }"
                data-testid="audio-progress-fill"
              />
              <div
                class="progress-thumb"
                :style="{ left: progressPercent + '%' }"
                @mousedown.stop="onProgressDragStart"
              />
            </div>
            <span class="time-label" data-testid="audio-duration-time">{{ durationText }}</span>
          </div>
        </div>

        <!-- Right: Volume + Download -->
        <div class="controls-right">
          <!-- Mute -->
          <button
            class="ctrl-btn"
            title="静音/取消静音"
            data-testid="audio-mute-btn"
            @click="toggleMute"
          >
            <span v-if="muted || volume === 0">🔇</span>
            <span v-else>🔊</span>
          </button>

          <!-- Volume slider -->
          <div class="volume-wrap">
            <div
              class="volume-track"
              data-testid="audio-volume-track"
              @click="onVolumeClick"
              @mousedown="onVolumeDragStart"
            >
              <div
                class="volume-fill"
                :style="{ width: volumePercent + '%' }"
                data-testid="audio-volume-fill"
              />
              <div
                class="volume-thumb"
                :style="{ left: volumePercent + '%' }"
                @mousedown.stop="onVolumeDragStart"
              />
            </div>
          </div>

          <!-- Download -->
          <button
            v-if="onDownload"
            class="ctrl-btn"
            title="下载"
            data-testid="audio-download-btn"
            @click="onDownload()"
          >⬇</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script>
/**
 * 音频播放器 — 对齐原版 AudioPreview（自定义 UI + HTML5 audio）
 * 功能：播放/暂停 / 进度拖拽seek / 时间HH:MM:SS / 音量拖拽 + 静音切换 / 下载
 */
function formatTime(sec) {
  if (!isFinite(sec) || sec < 0) return '00:00:00'
  const h = Math.floor(sec / 3600)
  const m = Math.floor((sec % 3600) / 60)
  const s = Math.floor(sec % 60)
  return `${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`
}

export default {
  name: 'AudioFileViewer',
  props: {
    src: { type: String, default: '' },
    onDownload: { type: Function, default: null },
  },
  data() {
    return {
      loading: true,
      audioError: '',
      playing: false,
      currentTime: 0,
      duration: 0,
      volume: 1,
      muted: false,
      // Drag tracking
      dragProgress: null,   // local progress value while dragging
      dragVolume: null,     // local volume value while dragging
      isDraggingProgress: false,
      isDraggingVolume: false,
      rafId: null,
    }
  },
  computed: {
    currentTimeText() {
      const t = this.isDraggingProgress ? this.dragProgress : this.currentTime
      return formatTime(t)
    },
    durationText() {
      return formatTime(this.duration)
    },
    displayProgress() {
      return this.isDraggingProgress ? this.dragProgress : this.currentTime
    },
    progressPercent() {
      if (this.duration <= 0) return 0
      return (this.displayProgress / this.duration) * 100
    },
    displayVolume() {
      return this.isDraggingVolume ? this.dragVolume : (this.muted ? 0 : this.volume)
    },
    volumePercent() {
      return (this.muted ? 0 : this.displayVolume) * 100
    },
  },
  beforeDestroy() {
    this.unbindDrag()
    if (this.rafId) cancelAnimationFrame(this.rafId)
  },
  methods: {
    /* ---- Playback ---- */
    togglePlay() {
      const el = this.$refs.audioEl
      if (!el) return
      if (el.paused) {
        el.play().catch(() => {})
      } else {
        el.pause()
      }
    },
    onPlay() { this.playing = true },
    onPause() { this.playing = false },
    onEnded() { this.playing = false },

    /* ---- Time ---- */
    onTimeUpdate() {
      if (this.isDraggingProgress) return
      const el = this.$refs.audioEl
      if (el) this.currentTime = el.currentTime
    },
    onLoadedData() {
      this.loading = false
      this.audioError = ''
      const el = this.$refs.audioEl
      if (el) this.duration = el.duration
    },
    onAudioError() {
      this.loading = false
      const el = this.$refs.audioEl
      if (el && el.error) {
        const codes = { 1: '加载中止', 2: '网络错误', 3: '解码错误', 4: '不支持的格式' }
        this.audioError = codes[el.error.code] || '未知错误'
      } else {
        this.audioError = '音频无法播放'
      }
    },

    /* ---- Progress seek ---- */
    calcProgressFromClientX(clientX, trackEl) {
      if (this.duration <= 0) return 0
      const rect = trackEl.getBoundingClientRect()
      const ratio = Math.max(0, Math.min(1, (clientX - rect.left) / rect.width))
      return ratio * this.duration
    },
    onProgressClick(e) {
      const newTime = this.calcProgressFromClientX(e.clientX, e.currentTarget)
      this.seek(newTime)
    },
    onProgressDragStart(e) {
      e.preventDefault()
      this.isDraggingProgress = true
      this.dragProgress = this.calcProgressFromClientX(e.clientX, e.currentTarget)
      this.bindDrag()
    },

    /* ---- Volume ---- */
    calcVolumeFromClientX(clientX, trackEl) {
      const rect = trackEl.getBoundingClientRect()
      return Math.max(0, Math.min(1, (clientX - rect.left) / rect.width))
    },
    toggleMute() {
      const el = this.$refs.audioEl
      if (!el) return
      this.muted = !this.muted
      el.muted = this.muted
    },
    onVolumeClick(e) {
      const newVol = this.calcVolumeFromClientX(e.clientX, e.currentTarget)
      this.setVolume(newVol)
    },
    onVolumeDragStart(e) {
      e.preventDefault()
      this.isDraggingVolume = true
      this.dragVolume = this.calcVolumeFromClientX(e.clientX, e.currentTarget)
      this.bindDrag()
    },
    setVolume(v) {
      this.volume = v
      this.muted = false
      const el = this.$refs.audioEl
      if (el) {
        el.volume = v
        el.muted = false
      }
    },
    seek(time) {
      const el = this.$refs.audioEl
      if (el) {
        el.currentTime = Math.max(0, Math.min(time, this.duration || 0))
        this.currentTime = el.currentTime
        this.dragProgress = null
      }
    },

    /* ---- Global drag ---- */
    bindDrag() {
      document.addEventListener('mousemove', this.onGlobalMouseMove, { passive: true })
      document.addEventListener('mouseup', this.onGlobalMouseUp)
    },
    unbindDrag() {
      document.removeEventListener('mousemove', this.onGlobalMouseMove)
      document.removeEventListener('mouseup', this.onGlobalMouseUp)
    },
    onGlobalMouseMove(e) {
      if (this.rafId) return // throttle with RAF
      this.rafId = requestAnimationFrame(() => {
        if (this.isDraggingProgress) {
          const track = this.$el && this.$el.querySelector('[data-testid="audio-progress-track"]')
          if (track) this.dragProgress = this.calcProgressFromClientX(e.clientX, track)
        }
        if (this.isDraggingVolume) {
          const track = this.$el && this.$el.querySelector('[data-testid="audio-volume-track"]')
          if (track) this.dragVolume = this.calcVolumeFromClientX(e.clientX, track)
        }
        this.rafId = null
      })
    },
    onGlobalMouseUp() {
      if (this.rafId) { cancelAnimationFrame(this.rafId); this.rafId = null }
      if (this.isDraggingProgress) {
        this.seek(this.dragProgress)
        this.isDraggingProgress = false
      }
      if (this.isDraggingVolume) {
        this.setVolume(this.dragVolume != null ? this.dragVolume : this.volume)
        this.isDraggingVolume = false
      }
      this.unbindDrag()
    },
  },
}
</script>

<style scoped>
.audio-file-viewer {
  width: 100%;
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  background: #1a1a2e;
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

/* ---- Player UI ---- */
.audio-player {
  width: 100%;
  max-width: 560px;
  padding: 24px;
}

.audio-controls {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 12px 16px;
  background: rgba(255,255,255,0.08);
  border-radius: 10px;
  border: 1px solid rgba(255,255,255,0.1);
  flex-wrap: wrap;
}

.controls-left {
  display: flex;
  align-items: center;
  gap: 10px;
  flex: 1;
  min-width: 0;
}
.controls-right {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

/* ---- Buttons ---- */
.ctrl-btn {
  width: 32px;
  height: 32px;
  border: none;
  background: rgba(255,255,255,0.1);
  color: #fff;
  border-radius: 6px;
  font-size: 12px;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.ctrl-btn:hover { background: rgba(255,255,255,0.2); }
.ctrl-btn:active { background: rgba(255,255,255,0.3); }
.play-btn { width: 36px; height: 36px; font-size: 14px; }

/* ---- Progress ---- */
.progress-wrap {
  display: flex;
  align-items: center;
  gap: 8px;
  flex: 1;
  min-width: 0;
}
.time-label {
  color: #ccc;
  font-size: 11px;
  min-width: 52px;
  text-align: center;
  font-variant-numeric: tabular-nums;
  flex-shrink: 0;
}
.progress-track {
  flex: 1;
  height: 6px;
  background: rgba(255,255,255,0.15);
  border-radius: 3px;
  cursor: pointer;
  position: relative;
  min-width: 40px;
}
.progress-track:hover { height: 8px; }
.progress-fill {
  height: 100%;
  background: #7c5cfc;
  border-radius: 3px;
  transition: width 0.05s linear;
}
.progress-thumb {
  position: absolute;
  top: 50%;
  width: 12px;
  height: 12px;
  background: #fff;
  border-radius: 50%;
  transform: translate(-50%, -50%);
  box-shadow: 0 1px 3px rgba(0,0,0,0.3);
  opacity: 0;
  transition: opacity 0.15s;
}
.progress-track:hover .progress-thumb { opacity: 1; }

/* ---- Volume ---- */
.volume-wrap {
  width: 64px;
  flex-shrink: 0;
}
.volume-track {
  width: 100%;
  height: 4px;
  background: rgba(255,255,255,0.15);
  border-radius: 2px;
  cursor: pointer;
  position: relative;
}
.volume-track:hover { height: 6px; }
.volume-fill {
  height: 100%;
  background: rgba(255,255,255,0.6);
  border-radius: 2px;
  transition: width 0.05s linear;
}
.volume-thumb {
  position: absolute;
  top: 50%;
  width: 10px;
  height: 10px;
  background: #fff;
  border-radius: 50%;
  transform: translate(-50%, -50%);
  opacity: 0;
  transition: opacity 0.15s;
}
.volume-track:hover .volume-thumb { opacity: 1; }
</style>
