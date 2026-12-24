<template>
  <app-layout
    active-nav="home"
    :status-text="statusText"
    :status-type="statusType"
    :conversations="conversations"
    :active-conversation="''"
    :chat-history-open="false"
    :suppress-chat-history="true"
    @nav-change="onNavChange"
    @go-chat-home="goHome"
  >
    <div class="assistant-page" data-testid="assistant-page">
      <assistant-breadcrumb @workspace-home="goHome" />

      <div class="assistant-body">
        <chat-container
          :sider-width="siderWidth"
          :file-preview-open="filePreviewOpen"
          :file-preview-width="filePreviewWidth"
          :topic-open="false"
          data-testid="assistant-chat-container"
          @sider-resize="onSiderResize"
          @sider-restore="onSiderRestore"
        >
          <template #sider>
            <div class="assistant-panel assistant-sider" data-testid="assistant-sider-panel">
              <assistant-sider
                :selected-agent-id="selectedAgentId"
                @select-agent="onSelectAgent"
              />
            </div>
          </template>

          <template #main>
            <div class="assistant-panel assistant-main" data-testid="assistant-main">
              <p class="panel-placeholder">对话区域（O-1 起实现）</p>
            </div>
          </template>

          <template v-if="filePreviewOpen" #preview>
            <div class="assistant-panel assistant-preview" data-testid="assistant-file-preview">
              <p class="panel-placeholder">文件预览（P-2 起实现）</p>
            </div>
          </template>
        </chat-container>
      </div>
    </div>
  </app-layout>
</template>

<script>
/**
 * AI 助手对话页 — N-1 三栏布局与面包屑
 * 对齐原版 superMagic/pages/Assistant/index.tsx
 */
import AppLayout from '@/components/AppLayout'
import AssistantBreadcrumb from '@/components/assistant/AssistantBreadcrumb'
import AssistantSider from '@/components/assistant/AssistantSider'
import ChatContainer from '@/views/chat/ChatContainer'
import { LAYOUT_CHAT, CHAT_PANEL_SIZE_KEY } from '@/views/chat/constants'
import { mapGetters, mapState } from 'vuex'

const MOBILE_MAX_WIDTH = 767

export default {
  name: 'AssistantPage',
  components: {
    AppLayout,
    AssistantBreadcrumb,
    AssistantSider,
    ChatContainer,
  },
  data() {
    return {
      conversations: [],
      siderWidth: LAYOUT_CHAT.SIDER_DEFAULT_WIDTH,
      filePreviewWidth: 0,
      selectedAgentId: '',
    }
  },
  computed: {
    ...mapState('workspace', ['serviceStatus']),
    ...mapGetters('filePreview', ['open']),
    filePreviewOpen() {
      return this.open
    },
    statusText() {
      const s = this.serviceStatus || {}
      if (!s.isOnline) return '离线'
      if (s.isMaintenance) return s.maintenanceDescription || '维护中'
      if (s.isWebSocketConnecting) return '连接中…'
      return '服务正常'
    },
    statusType() {
      const s = this.serviceStatus || {}
      if (!s.isOnline) return 'offline'
      if (s.isMaintenance) return 'maintenance'
      if (s.isWebSocketConnecting) return 'connecting'
      return 'online'
    },
  },
  created() {
    this.restorePanelSizes()
    this.redirectMobileIfNeeded()
  },
  mounted() {
    this._mobileMedia = window.matchMedia(`(max-width: ${MOBILE_MAX_WIDTH}px)`)
    this._onMobileChange = () => this.redirectMobileIfNeeded()
    if (this._mobileMedia.addEventListener) {
      this._mobileMedia.addEventListener('change', this._onMobileChange)
    } else if (this._mobileMedia.addListener) {
      this._mobileMedia.addListener(this._onMobileChange)
    }
  },
  beforeDestroy() {
    if (!this._mobileMedia || !this._onMobileChange) return
    if (this._mobileMedia.removeEventListener) {
      this._mobileMedia.removeEventListener('change', this._onMobileChange)
    } else if (this._mobileMedia.removeListener) {
      this._mobileMedia.removeListener(this._onMobileChange)
    }
  },
  methods: {
    redirectMobileIfNeeded() {
      if (window.innerWidth <= MOBILE_MAX_WIDTH) {
        this.$router.replace('/').catch(() => {})
      }
    },
    restorePanelSizes() {
      try {
        const raw = localStorage.getItem(CHAT_PANEL_SIZE_KEY)
        if (!raw) return
        const data = JSON.parse(raw)
        if (data.chatSiderDefaultWidth) {
          this.siderWidth = data.chatSiderDefaultWidth
        }
      } catch (e) { /* ignore */ }
    },
    onSiderResize(width) {
      this.siderWidth = width
    },
    onSiderRestore(width) {
      if (width) this.siderWidth = width
    },
    onNavChange(nav) {
      if (nav === 'home') {
        this.goHome()
        return
      }
      this.$router.push('/?tab=' + nav).catch(() => {})
    },
    goHome() {
      this.$router.push('/').catch(() => {})
    },
    onSelectAgent(agent) {
      this.selectedAgentId = agent && agent.id ? agent.id : ''
    },
  },
}
</script>

<style scoped>
.assistant-page {
  display: flex;
  flex-direction: column;
  width: 100%;
  height: 100%;
  min-width: 375px;
  overflow: hidden;
}

.assistant-body {
  flex: 1;
  min-height: 0;
  display: flex;
  padding: 0 12px 12px;
}

.assistant-panel {
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--color-bg-secondary, #fafafa);
}

.assistant-sider {
  border-right: 1px solid var(--color-border, #e5e5e5);
  align-items: stretch;
  justify-content: flex-start;
}

.assistant-main {
  flex: 1;
}

.panel-placeholder {
  margin: 0;
  color: #999;
  font-size: 13px;
  font-style: italic;
}
</style>
