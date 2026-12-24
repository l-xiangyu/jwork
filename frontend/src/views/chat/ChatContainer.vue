<template>
  <!--
    ChatContainer — 聊天容器组件
    1:1 对齐原版 pages/chatNew/components/ChatContainer/index.tsx
    三栏 MagicSplitter 水平布局：
      左：ChatSubSider (200-300px)
      中：MainContent (flex-grow)
      右：ChatFilePreviewPanel (按需显示)
    额外：ChatImagePreviewModal + GroupSeenPanel（群聊）
  -->
  <div class="chat-container" :id="ChatDomId.ChatContainer">
    <magic-splitter ref="splitter" @resizeEnd="handleSiderResize">
      <!-- 左侧栏：对话列表 -->
      <magic-splitter-panel
        :min="siderMinWidth"
        :default-size="siderWidth"
        :size="siderSize"
        :max="siderMaxWidth"
      >
        <slot name="sider">
          <div class="sider-placeholder">
            <span class="placeholder-text">ChatSubSider</span>
          </div>
        </slot>
      </magic-splitter-panel>

      <!-- 中间栏：主内容区 (flex-grow) -->
      <magic-splitter-panel class="main-panel">
        <slot name="main">
          <div class="main-placeholder">
            <span class="placeholder-text">MainContent</span>
          </div>
        </slot>
      </magic-splitter-panel>

      <!-- 右侧栏：文件预览（按需显示） -->
      <magic-splitter-panel
        v-if="filePreviewOpen"
        :max="filePreviewMaxWidth"
        min="20%"
        :size="filePreviewSize"
      >
        <slot name="preview">
          <div class="preview-placeholder">
            <span class="placeholder-text">ChatFilePreviewPanel</span>
          </div>
        </slot>
      </magic-splitter-panel>
    </magic-splitter>

    <!-- 图片预览弹窗 -->
    <slot name="imagePreview" />

    <!-- 群聊已读面板 -->
    <slot name="groupSeen" />
  </div>
</template>

<script>
import { ChatDomId } from '@/constants/chatDomId'
import { LAYOUT_CHAT, CHAT_PANEL_SIZE_KEY } from './constants'
import {
  calculatePanelSizes,
  LAYOUT_CONSTANTS,
  PanelIndex,
} from '@/utils/chatPanelSizeCalculator'

export default {
  name: 'ChatContainer',
  props: {
    /** 侧边栏当前宽度（由父组件管理，用于双向联动） */
    siderWidth: {
      type: Number,
      default: 240,
    },
    /** 是否显示文件预览面板 */
    filePreviewOpen: {
      type: Boolean,
      default: false,
    },
    /** 文件预览面板当前宽度 */
    filePreviewWidth: {
      type: Number,
      default: 0,
    },
    /** 话题面板是否打开（影响主面板最小宽度计算） */
    topicOpen: {
      type: Boolean,
      default: false,
    },
  },
  data() {
    return {
      ChatDomId,
      siderMinWidth: LAYOUT_CHAT.SIDER_MIN_WIDTH,
      siderMaxWidth: LAYOUT_CHAT.SIDER_MAX_WIDTH,
      totalWidth: 0,
      mainMinWidth: LAYOUT_CONSTANTS.MAIN_MIN_WIDTH_WITHOUT_TOPIC,
      sizes: null,
    }
  },
  computed: {
    siderSize() {
      return this.sizes ? this.sizes[PanelIndex.Sider] : this.siderWidth
    },
    filePreviewSize() {
      return this.sizes ? this.sizes[PanelIndex.FilePreview] : this.filePreviewWidth
    },
    filePreviewMaxWidth() {
      return this.totalWidth - this.siderSize - this.mainMinWidth
    },
  },
  watch: {
    topicOpen(val) {
      this.mainMinWidth = calculatePanelSizes.getMainMinWidth(val)
    },
    filePreviewOpen(val) {
      this.recalculateSizes()
    },
  },
  mounted() {
    this.updateTotalWidth()
    this.restorePanelSize()
    window.addEventListener('resize', this.handleWindowResize)
  },
  beforeDestroy() {
    window.removeEventListener('resize', this.handleWindowResize)
  },
  methods: {
    updateTotalWidth() {
      this.totalWidth = window.innerWidth - LAYOUT_CONSTANTS.WINDOW_MARGIN
    },
    handleWindowResize() {
      this.updateTotalWidth()
      this.recalculateSizes()
    },
    handleSiderResize(newSizes) {
      this.sizes = calculatePanelSizes.handleSiderResize(
        this.sizes || [this.siderWidth, this.totalWidth - this.siderWidth],
        newSizes,
        this.totalWidth,
        this.mainMinWidth,
      )
      this.persistPanelSize()
      this.$emit('sider-resize', this.sizes[PanelIndex.Sider])
    },
    recalculateSizes() {
      if (this.filePreviewOpen) {
        this.sizes = calculatePanelSizes.getFilePreviewOpenSizes(
          this.totalWidth,
          this.siderWidth,
        )
      } else {
        this.sizes = calculatePanelSizes.getTwoPanelSizes(
          this.totalWidth,
          this.siderWidth,
        )
      }
    },
    persistPanelSize() {
      try {
        const data = JSON.parse(localStorage.getItem(CHAT_PANEL_SIZE_KEY) || '{}')
        data.chatSiderDefaultWidth = this.sizes[PanelIndex.Sider]
        localStorage.setItem(CHAT_PANEL_SIZE_KEY, JSON.stringify(data))
      } catch (e) { /* ignore */ }
    },
    restorePanelSize() {
      try {
        const raw = localStorage.getItem(CHAT_PANEL_SIZE_KEY)
        if (raw) {
          const data = JSON.parse(raw)
          if (data.chatSiderDefaultWidth) {
            this.$emit('sider-restore', data.chatSiderDefaultWidth)
          }
        }
      } catch (e) { /* ignore */ }
    },
  },
}
</script>

<style scoped>
.chat-container {
  width: 100%;
  height: 100%;
  background: var(--color-bg, #f5f5f7);
  border-radius: 8px;
  border: 1px solid var(--color-border, #e5e5e5);
  overflow: hidden;
  display: flex;
  flex: 1;
}

.main-panel {
  flex-grow: 1 !important;
}

/* 占位样式 */
.sider-placeholder,
.main-placeholder,
.preview-placeholder {
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--color-bg-secondary, #fafafa);
}

.sider-placeholder {
  border-right: 1px solid var(--color-border, #e5e5e5);
}

.preview-placeholder {
  border-left: 1px solid var(--color-border, #e5e5e5);
}

.placeholder-text {
  color: #ccc;
  font-size: 13px;
  font-style: italic;
}
</style>
