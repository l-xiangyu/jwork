<template>
  <div v-if="shouldRender" class="topic-loading-root">
    <div
      v-if="showSpinner"
      class="topic-loading-message"
      data-testid="topic-loading-message"
    >
      <span class="loading-spinner" aria-hidden="true" />
      <span class="loading-text shimmer">{{ loadingText }}</span>
      <span v-if="elapsedLabel" class="loading-timer">{{ elapsedLabel }}</span>
    </div>

    <topic-loading-warning-card
      v-if="showWarning"
      :restart-disabled="restartDisabled"
      :retry-disabled="retryDisabled"
      :restart-loading="restartLoading"
      :retry-loading="retryLoading"
      @restart="onRestart"
      @retry="onRetry"
    />
  </div>
</template>

<script>
import TopicLoadingWarningCard from '@/components/topic/TopicLoadingWarningCard'
import {
  TOPIC_LOADING_WARN_SECONDS,
  TOPIC_LOADING_MAX_SECONDS,
} from '@/constants/topicLoadingTimeout'
import {
  computeLoadingElapsedSeconds,
  resolveLoadingTimeoutState,
} from '@/utils/topicLoadingTimeout'
import { formatTopicLoadingElapsed } from '@/utils/topicMessageFormat'

export default {
  name: 'TopicLoadingMessage',
  components: { TopicLoadingWarningCard },
  props: {
    visible: { type: Boolean, default: false },
    startTime: { type: Number, default: 0 },
    messages: { type: Array, default: () => [] },
    warnSeconds: { type: Number, default: TOPIC_LOADING_WARN_SECONDS },
    maxSeconds: { type: Number, default: TOPIC_LOADING_MAX_SECONDS },
  },
  data() {
    return {
      elapsed: 0,
      timer: null,
      restartDisabled: false,
      retryDisabled: false,
      restartLoading: false,
      retryLoading: false,
      lastMessageKey: '',
    }
  },
  computed: {
    timeoutState() {
      return resolveLoadingTimeoutState(this.elapsed, {
        warnSeconds: this.warnSeconds,
        maxSeconds: this.maxSeconds,
      })
    },
    shouldRender() {
      if (!this.visible) return false
      return !this.timeoutState.shouldHideLoading
    },
    showSpinner() {
      return this.shouldRender
    },
    showWarning() {
      return this.shouldRender && this.timeoutState.showWarning
    },
    elapsedLabel() {
      return formatTopicLoadingElapsed(this.elapsed)
    },
    loadingText() {
      const list = Array.isArray(this.messages) ? this.messages : []
      for (let i = list.length - 1; i >= 0; i--) {
        const m = list[i]
        if (!m || m.role !== 'tool') continue
        const name = (m.tool && m.tool.name) || ''
        const st = (m.tool && m.tool.status) || m.status || ''
        if (st !== 'running' && st !== 'processing') continue
        if (name === 'write_file' || name === 'write_to_file') return '正在生成文件…'
        if (name === 'http_request') return '正在获取数据…'
        if (name === 'query_json_file') return '正在整理数据…'
        return '处理中…'
      }
      return '处理中…'
    },
  },
  watch: {
    visible: {
      immediate: true,
      handler(val) {
        if (val) this.startTimer()
        else this.stopTimer()
      },
    },
    messages: {
      deep: true,
      handler() {
        this.syncMessageKey()
        this.tickElapsed()
      },
    },
    elapsed(val) {
      if (val < this.warnSeconds) {
        this.restartDisabled = false
        this.retryDisabled = false
        this.restartLoading = false
        this.retryLoading = false
      }
      if (this.timeoutState.showWarning && !this._scrolledOnWarn) {
        this._scrolledOnWarn = true
        this.$emit('timeout-scroll')
      }
    },
  },
  beforeDestroy() {
    this.stopTimer()
  },
  methods: {
    syncMessageKey() {
      const list = this.messages || []
      let last = null
      for (let i = list.length - 1; i >= 0; i--) {
        if (list[i] && list[i].send_time) {
          last = list[i]
          break
        }
      }
      if (!last) {
        this.lastMessageKey = ''
        return
      }
      const key = `${last.app_message_id || ''}${last.send_time || ''}`
      if (key !== this.lastMessageKey) {
        this.lastMessageKey = key
        this._scrolledOnWarn = false
        this.restartDisabled = false
        this.retryDisabled = false
        this.restartLoading = false
        this.retryLoading = false
      }
    },
    tickElapsed() {
      if (this.messages && this.messages.length) {
        this.elapsed = computeLoadingElapsedSeconds(this.messages)
        return
      }
      if (this.startTime) {
        this.elapsed = Math.max(0, Math.floor((Date.now() - this.startTime) / 1000))
      } else {
        this.elapsed += 0
      }
    },
    startTimer() {
      this.stopTimer()
      this.syncMessageKey()
      this.tickElapsed()
      this.timer = setInterval(() => {
        this.tickElapsed()
      }, 1000)
    },
    stopTimer() {
      if (this.timer) {
        clearInterval(this.timer)
        this.timer = null
      }
    },
    onRestart() {
      if (this.restartDisabled || this.restartLoading) return
      this.restartDisabled = true
      this.restartLoading = true
      this.$emit('timeout-restart')
    },
    onRetry() {
      if (this.retryDisabled || this.retryLoading) return
      this.retryDisabled = true
      this.retryLoading = true
      this.$emit('timeout-retry')
    },
    resetActionState() {
      this.restartDisabled = false
      this.retryDisabled = false
      this.restartLoading = false
      this.retryLoading = false
    },
  },
}
</script>

<style scoped>
.topic-loading-root {
  display: flex;
  flex-direction: column;
}
.topic-loading-message {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 8px 0 8px 24px;
}
.loading-spinner {
  width: 16px;
  height: 16px;
  border: 2px solid #e5e7eb;
  border-top-color: #7c5cfc;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}
.loading-text {
  font-size: 14px;
  color: #6b7280;
}
.shimmer {
  background: linear-gradient(90deg, #b5b5b5 35%, #374151 50%, #b5b5b5 65%);
  background-size: 200% 100%;
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
  animation: shimmer 1.2s linear infinite;
}
.loading-timer {
  font-size: 12px;
  color: #9ca3af;
}
@keyframes spin { to { transform: rotate(360deg); } }
@keyframes shimmer {
  0% { background-position: 100% 0; }
  100% { background-position: -100% 0; }
}
</style>
