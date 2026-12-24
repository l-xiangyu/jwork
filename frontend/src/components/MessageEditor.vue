<template>
    <magic-input-layout
    v-if="visible"
    :theme="theme"
    :class-name="className"
    :min-height="minHeight"
    :bordered="bordered"
    @drop="onDrop"
    @drag-over="onDragOver"
  >
    <!-- Reply / Edit message reference -->
    <template #extra>
      <div v-if="replyMessageId" class="refer-message" @click="handleReferClick">
        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2">
          <path d="M10 15l-3-3 3-3"/><path d="M21 12H7"/><path d="M7 12l-3 3 3 3"/>
        </svg>
        <span class="refer-text">回复消息 #{{ replyMessageId }}</span>
        <button class="refer-close" @click.stop="cancelReply">
          <svg viewBox="0 0 12 12" width="10" height="10" fill="none" stroke="currentColor" stroke-width="2.5">
            <path d="M1 1l10 10M11 1L1 11"/>
          </svg>
        </button>
      </div>
      <div v-if="editMessage" class="refer-message edit-message" @click="handleReferClick">
        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2">
          <path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/>
        </svg>
        <span class="refer-text">正在编辑消息</span>
        <button class="refer-close" @click.stop="cancelEdit">
          <svg viewBox="0 0 12 12" width="10" height="10" fill="none" stroke="currentColor" stroke-width="2.5">
            <path d="M1 1l10 10M11 1L1 11"/>
          </svg>
        </button>
      </div>
    </template>

    <!-- Top bar buttons — 1:1 对齐原版 topBarLeft: [DRAFT_BOX, AT] + topBarRight: [TOKEN_USAGE] -->
    <template #buttons>
      <!-- 编辑器加载骨架屏 — 占位文字行 -->
      <div v-if="editorLoading" class="editor-skeleton">
        <div class="skeleton-lines">
          <div class="skeleton-line" style="width:72%"></div>
          <div class="skeleton-line" style="width:45%"></div>
        </div>
      </div>
      <div v-else class="top-toolbar">
        <div class="top-toolbar-left">
          <!-- @提及按钮 — 1:1 对齐原版 components/At
               "rounded-md border p-1 text-[10px] leading-[14px]"
               AtSign 图标 16px，点击打开提及面板 -->
          <button
            v-if="mentionEnabled"
            type="button"
            class="at-mention-btn"
            title="@提及文件或内容"
            @click="openMentionPanel"
            :class="{ 'at-active': mentionPanelOpen || mentionSuggestion.visible }"
          >
            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2">
              <circle cx="12" cy="12" r="4"/><path d="M16 8v5a3 3 0 0 0 6 0v-1a10 10 0 1 0-4 8"/>
            </svg>
            <!-- 1:1 原版 showText=false，只显示图标 -->
          </button>
        </div>
        <div class="top-toolbar-right"></div>
      </div>
    </template>

    <!-- Attached files -->
    <template #files>
      <input-files
        :files="files"
        @update:files="setFiles"
      />
    </template>

    <!-- Main input: TipTap editor
         1:1 对齐原版 messageEditorContentVariants:
           "min-h-[50px] flex-1 overflow-y-auto"
         minHeight 由外层 MagicInputLayout 传入，默认为 170px（原版 INPUT_CONTAINER_MIN_HEIGHT.HomePage）
         placeholder 采用 TipTap Placeholder 扩展实现，1:1 对齐原版 ProseMirror ::before 伪元素方式 -->
    <template #default="{ className: inputClass }">
      <div
        class="editor-wrapper"
        :class="[inputClass, { 'editor-wrapper--topic': isTopicComposerLayout }]"
        @click="focusEditor"
      >
        <editor-content :editor="editor" class="editor-content" />
        <!-- 保留 overlay placeholder 作为 @tiptap/extension-placeholder 的补充 -->
        <div v-if="isEmpty && editor && !showLoading" class="editor-placeholder">
          {{ placeholder || '描述你的任务…' }}
        </div>
        <div v-if="showLoading && editor" class="editor-placeholder-loading">
          加载中…
        </div>
        <mention-suggestion-panel
          ref="mentionPanel"
          v-if="mentionSuggestion.visible"
          v-show="mentionSuggestion.visible"
          class="mention-suggestion-anchor"
          :style="mentionSuggestionStyle"
          :visible="mentionSuggestion.visible"
          :items="mentionSuggestion.items"
          :selected-index="mentionSuggestion.selectedIndex"
          :loading="mentionSuggestion.loading"
          :navigation-stack="mentionSuggestion.navigationStack"
          :catalog="mentionSuggestion.catalog"
          :selected-items="mentionSuggestion.selectedItems"
          :query="mentionSuggestion.query"
          :multi-mode="mentionSuggestion.multiMode"
          @back="onMentionSuggestionBack"
          @select="onMentionSuggestionSelect"
          @hover="onMentionSuggestionHover"
          @toggle-select="onMentionSuggestionToggleSelect"
          @confirm="onMentionSuggestionConfirm"
          @enable-multi="onMentionEnableMulti"
          @update:query="onMentionSuggestionQuery"
          @search-keydown="onMentionSearchKeydown"
        />
      </div>
    </template>

    <!-- Footer toolbar: model(left) | internet/MCP/upload/| /send(right) -->
    <template #footer>
      <!-- 编辑器加载骨架屏 — 模型选择器 + 操作按钮占位 -->
      <div v-if="editorLoading" class="skeleton-toolbar">
        <div class="skeleton-model-btn"></div>
        <div class="skeleton-toolbar-right">
          <div class="skeleton-btn"></div>
          <div class="skeleton-btn"></div>
          <div class="skeleton-btn"></div>
          <div class="skeleton-divider"></div>
          <div class="skeleton-btn skeleton-btn--send"></div>
        </div>
      </div>
      <div v-else class="editor-footer" :class="{ 'editor-footer--topic': isTopicComposerLayout }">
        <div class="footer-left">
          <!-- 模型选择器 — 1:1 原版 bottomLeft: [MODEL_SWITCH]
               ModelSwitchTriggerContent: 显示标签 + 模型名/图标 + chevron
               加载中显示 Spinner -->
          <button
            type="button"
            class="model-switch-btn"
            :title="modelName || '选择模型'"
            @click="$emit('model-select')"
          >
            <!-- 模型图标 — ModelIcon 渐变圆点组 -->
            <span class="model-dots">
              <span class="model-dot model-dot--purple"></span>
              <span class="model-dot model-dot--yellow"></span>
            </span>
            <!-- 模型名 / 选择占位 -->
            <span v-if="modelName" class="model-name">{{ modelName }}</span>
            <span v-else class="model-name model-name--placeholder">
              <template v-if="modelLoading">加载中…</template>
              <template v-else>选择模型</template>
            </span>
            <!-- 加载中 spinner — 1:1 原版 isLoading 时的 Spinner -->
            <svg v-if="modelLoading" class="model-loading-spinner" viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2">
              <circle cx="12" cy="12" r="10" stroke-opacity="0.2"/>
              <path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor"/>
            </svg>
            <!-- chevron 下拉箭头 -->
            <svg v-else viewBox="0 0 24 24" width="12" height="12" fill="none" stroke="currentColor" stroke-width="2" class="model-chevron">
              <path d="M6 9l6 6 6-6"/>
            </svg>
          </button>
        </div>
        <div class="footer-right">
          <!-- 图片/视频生成开关 — 1:1 原版：当前模式支持时显示 -->
          <button
            v-if="imageGenEnabled"
            type="button"
            class="toolbar-btn"
            :class="{ active: imageGenActive }"
            title="图片生成"
            @click="$emit('update:imageGenActive', !imageGenActive)"
          >
            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="18" height="18" rx="2" ry="2"/><circle cx="8.5" cy="8.5" r="1.5"/><polyline points="21 15 16 10 5 21"/></svg>
          </button>
          <!-- 联网搜索 — 1:1 原版 INTERNET_SEARCH
               Globe 图标(开启，bg-primary) / GlobeX 图标(关闭，bg-fill)
               32px 按钮，8px 圆角 -->
          <button
            type="button"
            class="toolbar-btn internet-btn"
            :class="{ 'internet-active': internetSearch }"
            :title="internetSearch ? '关闭联网搜索' : '开启联网搜索'"
            @click="$emit('update:internetSearch', !internetSearch)"
          >
            <svg v-if="internetSearch" viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><path d="M2 12h20M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z"/></svg>
            <svg v-else viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="2" y1="2" x2="22" y2="22"/><path d="M2 12h20M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z"/></svg>
          </button>
          <!-- MCP 插件 — 1:1 原版 MCP -->
          <button
            type="button"
            class="toolbar-btn"
            title="MCP 插件"
            @click="$emit('mcp-select')"
          >
            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="6" width="20" height="12" rx="2"/><path d="M12 12h.01M8 12h.01M16 12h.01"/></svg>
            <span v-if="mcpCount > 0" class="toolbar-badge">{{ mcpCount }}</span>
          </button>
          <!-- 上传文件 — 1:1 原版 UPLOAD，带文件计数 Badge -->
          <span class="upload-btn-wrapper">
            <upload-button
              :class-name="'toolbar-btn toolbar-btn--upload'"
              :show-label="false"
              :multiple="true"
              @file-change="onFileChange"
            />
            <span v-if="files && files.length > 0" class="upload-badge">{{ files.length }}</span>
          </span>
          <!-- 编辑模式切换 — 1:1 原版 EDITOR_MODE_SWITCH -->
          <button
            v-if="modeSwitchEnabled"
            type="button"
            class="toolbar-btn"
            title="切换编辑模式"
            @click="$emit('mode-switch')"
          >
            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="7" height="7"/><rect x="14" y="3" width="7" height="7"/><rect x="3" y="14" width="7" height="7"/><rect x="14" y="14" width="7" height="7"/></svg>
          </button>
          <!-- 分隔线 — 1:1 原版 DIVIDER -->
          <span class="toolbar-divider"></span>
          <!-- 停止按钮 — 流式输出中且编辑器为空 -->
          <button
            v-if="shouldShowInterrupt"
            type="button"
            class="stop-btn"
            :class="{ loading: stopEventLoading }"
            :disabled="stopEventLoading"
            data-testid="interrupt-button"
            :title="sendButtonTitle"
            @click="$emit('interrupt')"
          >
            <svg v-if="stopEventLoading" class="send-spinner" viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2.5">
              <circle cx="12" cy="12" r="10" stroke-opacity="0.15"/>
              <path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-linecap="round"/>
            </svg>
            <svg v-else viewBox="0 0 24 24" width="16" height="16" fill="currentColor">
              <rect x="6" y="6" width="12" height="12" rx="2"/>
            </svg>
          </button>
          <!-- 发送按钮 — 1:1 原版 SEND_BUTTON -->
          <button
            v-else
            class="send-btn"
            :class="{ disabled: sendDisabled }"
            :disabled="sendDisabled"
            data-testid="send-button"
            @click="handleSend"
            :title="sendButtonTitle"
          >
            <svg v-if="isSending && !isQueueSendMode" class="send-spinner" viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2.5">
              <circle cx="12" cy="12" r="10" stroke-opacity="0.15"/>
              <path d="M12 2a10 10 0 0 1 10 10" stroke="currentColor" stroke-linecap="round"/>
            </svg>
            <svg v-else-if="isQueueSendMode" viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-dasharray="3 2">
              <path d="M12 19V5"/><path d="M5 12l7-7 7 7"/>
            </svg>
            <svg v-else viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2">
              <path d="M12 19V5"/><path d="M5 12l7-7 7 7"/>
            </svg>
          </button>
        </div>
      </div>
    </template>
  </magic-input-layout>
</template>

<script>
import { Editor, EditorContent } from '@tiptap/vue-2'
import StarterKit from '@tiptap/starter-kit'
import HardBreak from '@tiptap/extension-hard-break'
import Image from '@tiptap/extension-image'
import TextAlign from '@tiptap/extension-text-align'
// 1:1 对齐原版 messageEditorContentPlaceholderClasses — ProseMirror ::before 伪元素占位
import Placeholder from '@tiptap/extension-placeholder'
import { mapState } from 'vuex'
import configureMention, { MentionTriggerTracker } from '@/extensions/mentionExtension'
import { createMentionSuggestion } from '@/components/mention/createMentionSuggestion'
import MentionSuggestionPanel from '@/components/mention/MentionSuggestionPanel'
import { extractMentionsFromContent } from '@/utils/mentionEditor'
import { isEditorEditable as resolveEditorEditable } from '@/utils/editorEditable'
import { setup } from '@vue/composition-api'

import MagicInputLayout from './MagicInputLayout'
import InputFiles from './InputFiles'
import EmojiButton from './EmojiButton'
import UploadButton from './UploadButton'

import { useFileUpload } from '@/composables/useFileUpload'
import { useMessageSend } from '@/composables/useMessageSend'
import DraftService from '@/services/chat/editor/DraftService'
import { HOME_DRAFT_CONVERSATION_ID, HOME_DRAFT_TOPIC_ID } from '@/constants/homeDraft'
// ChatApi 由 generateChatApi(http, socket) 工厂实例化，WebSocket 就绪后可用
// 未就绪时降级为空操作，避免阻塞消息发送
let ChatApi
try {
  ChatApi = require('@/api/modules/chat').ChatApi
} catch (e) { /* ChatApi 未实例化，消息发送降级处理 */ }

// Helper: check if TipTap JSON is plain text only (no images, etc.)
function isOnlyTextJSON(json) {
  if (!json) return true
  if (json.type === 'text') return true
  if (json.type === 'image') return false
  if (json.content && Array.isArray(json.content)) {
    for (var i = 0; i < json.content.length; i++) {
      if (!isOnlyTextJSON(json.content[i])) return false
    }
    return true
  }
  return true
}

function isWindows() {
  var p = typeof navigator !== 'undefined' ? navigator.platform : ''
  return p.indexOf('Win') !== -1
}

export default {
  name: 'MessageEditor',
  components: {
    EditorContent,
    MagicInputLayout,
    InputFiles,
    EmojiButton,
    UploadButton,
    MentionSuggestionPanel,
  },
  props: {
    visible: { type: Boolean, default: true },
    disabled: { type: Boolean, default: false },
    theme: { type: String, default: 'modern' },
    sendWhenEnter: { type: Boolean, default: true },
    clearAfterSend: { type: Boolean, default: true },
    placeholder: { type: String, default: '' },
    className: { type: String, default: '' },
    beforeSendCreateTopic: { type: Boolean, default: false },
    internetSearch: { type: Boolean, default: false },
    mcpCount: { type: Number, default: 0 },
    /** 编辑器区域最小高度（px）— 1:1 对齐原版 INPUT_CONTAINER_MIN_HEIGHT.HomePage = 170 */
    minHeight: { type: Number, default: 170 },
    /** 外部加载中状态 — 为 true 时 placeholder 显示"加载中…"，1:1 对齐原版 showLoading */
    showLoading: { type: Boolean, default: false },
    /** 是否显示边框 — false 时编辑器为无边框样式，用于包裹在外层卡片内 */
    bordered: { type: Boolean, default: true },
    /** 当前选中的模型名称 — 1:1 原版 ModelSwitchTriggerContent 模型名显示 */
    modelName: { type: String, default: '' },
    /** 模型列表是否加载中 — 1:1 原版 isLoading */
    modelLoading: { type: Boolean, default: false },
    /** @提及功能是否启用 — 1:1 原版 shouldEnableMention */
    mentionEnabled: { type: Boolean, default: true },
    /** 提及数据源：项目 ID */
    mentionProjectId: { type: String, default: '' },
    /** 提及数据源：项目目录名 */
    mentionProjectFolder: { type: String, default: '' },
    /** 提及数据源：工作区 */
    mentionWorkspaceId: { type: String, default: 'default' },
    /** 编辑模式切换按钮是否显示 — 1:1 原版 EDITOR_MODE_SWITCH */
    modeSwitchEnabled: { type: Boolean, default: false },
    /** 图片/视频生成开关是否可用 — 当前模式支持时显示 */
    imageGenEnabled: { type: Boolean, default: false },
    /** 图片/视频生成开关当前状态 */
    imageGenActive: { type: Boolean, default: false },
    /** 发送中状态 — 为 true 时发送按钮显示旋转加载动画，编辑器禁用 */
    isSending: { type: Boolean, default: false },
    /** 任务流式运行中 — 编辑器为空时显示停止按钮，对齐原版 isTaskRunning */
    isTaskRunning: { type: Boolean, default: false },
    /** 停止/中断请求进行中 */
    stopEventLoading: { type: Boolean, default: false },
    /** 正在编辑队列中的消息 */
    isEditingQueueItem: { type: Boolean, default: false },
    /** 编辑器加载中骨架屏 — 为 true 时显示占位骨架，1:1 原版编辑器加载中 */
    editorLoading: { type: Boolean, default: false },
    /** 首页空态草稿 — 无活跃对话时使用固定 draft 键持久化输入 */
    homeDraft: { type: Boolean, default: false },
  },
  emits: [
    'send',
    'upload',
    'model-select',
    'mcp-select',
    'create-topic',
    'update:internetSearch',
    'mention-click',
    'mention-insert',
    'mention-suggestion-back',
    'mention-suggestion-select',
    'mention-suggestion-hover',
    'mode-switch',
    'update:imageGenActive',
    'interrupt',
  ],
  setup: function (props, context) {
    var uploadMeta = {}

    var uploadHook = useFileUpload({
      maxUploadCount: 20,
      onFilesChange: function () {},
      editorRef: uploadMeta,
    })

    return {
      files: uploadHook.files,
      setFiles: uploadHook.setFiles,
      uploading: uploadHook.uploading,
      uploadFilesForSend: uploadHook.uploadFilesForSend,
      onFileChange: uploadHook.onFileChange,
      handlePasteFileFail: uploadHook.handlePasteFileFail,
      onDrop: uploadHook.onDrop,
      onDragOver: uploadHook.onDragOver,
      _uploadMeta: uploadMeta,
    }
  },
  data: function () {
    return {
      editor: null,
      editorReady: false,
      isEmpty: true,
      isWindows: isWindows(),
      settingContent: false,
      _getEditorJSON: null,
      _handleSend: null,
      _handleSendWithoutCheck: null,
      _writeCurrentDraft: null,
      _draftTimer: null,
      mentionSuggestion: {
        visible: false,
        items: [],
        selectedIndex: 0,
        loading: false,
        query: '',
        catalog: 'default',
        navigationStack: [],
        command: null,
        clientRect: null,
        selectedItems: [],
        openMode: 'typed',
        multiMode: false,
      },
      _mentionSuggestionFactory: null,
      mentionPanelOpen: false,
    }
  },
  computed: Object.assign({}, mapState('conversation', {
    conversationId: function (state) {
      var c = state.currentConversation
      return c ? c.id : null
    },
    topicId: function (state) {
      var c = state.currentConversation
      return c ? c.current_topic_id : null
    },
    isAiConversation: function (state) {
      var c = state.currentConversation
      return c ? c.isAiConversation : false
    },
  }), mapState('reply', ['replyMessageId']), mapState('edit', ['editMessage']), {
    sendDisabled: function () {
      if (this.shouldShowInterrupt) return true
      var empty = this.isEmpty && (!this.files || this.files.length === 0)
      // 附件未全部 ready（含上传中 / 失败）时禁止发送
      var filesNotReady = false
      var list = this.files || []
      for (var i = 0; i < list.length; i++) {
        if (list[i] && list[i].status !== 'done') {
          filesNotReady = true
          break
        }
      }
      if (this.isQueueSendMode) {
        return empty || this.uploading || filesNotReady
      }
      return empty || this.uploading || filesNotReady || this.isSending
    },
    /** 流式输出中且编辑器为空 — 显示停止按钮，对齐原版 buttonRenderer SEND_BUTTON */
    shouldShowInterrupt: function () {
      return this.isTaskRunning && this.isEmpty && (!this.files || this.files.length === 0)
    },
    /** 任务运行中且有内容 — 加入队列（虚线箭头），对齐原版 showLoading 态 */
    isQueueSendMode: function () {
      return this.isTaskRunning && !this.isEmpty
    },
    sendButtonTitle: function () {
      if (this.shouldShowInterrupt) return '停止'
      if (this.uploading) return '文件上传中…'
      var list = this.files || []
      for (var i = 0; i < list.length; i++) {
        if (list[i] && list[i].status === 'error') return '有文件上传失败，请移除后重试'
        if (list[i] && list[i].status !== 'done') return '文件上传中…'
      }
      if (this.isQueueSendMode) {
        return this.isEditingQueueItem ? '更新队列消息' : '加入任务队列'
      }
      if (this.isSending) return '发送中…'
      return '发送'
    },
    /** 草稿持久化用的会话 ID（首页空态用固定键） */
    effectiveConversationId: function () {
      if (this.homeDraft) return HOME_DRAFT_CONVERSATION_ID
      return this.conversationId || ''
    },
    effectiveTopicId: function () {
      if (this.homeDraft) return HOME_DRAFT_TOPIC_ID
      return this.topicId || ''
    },
    isTopicComposerLayout: function () {
      return String(this.className || '').indexOf('topic-composer-editor') !== -1
    },
    mentionSuggestionStyle: function () {
      const rect = this.mentionSuggestion.clientRect
      if (rect && typeof rect === 'function') {
        const box = rect()
        if (box) {
          return {
            position: 'fixed',
            top: `${Math.round(box.bottom + 4)}px`,
            left: `${Math.round(box.left)}px`,
            zIndex: 5000,
          }
        }
      }
      const wrapper = this.$el && this.$el.querySelector('.editor-wrapper')
      if (wrapper) {
        const box = wrapper.getBoundingClientRect()
        return {
          position: 'fixed',
          top: `${Math.round(box.bottom + 4)}px`,
          left: `${Math.round(box.left)}px`,
          zIndex: 5000,
        }
      }
      return {
        position: 'fixed',
        top: '50%',
        left: '50%',
        transform: 'translate(-50%, -50%)',
        zIndex: 5000,
      }
    },
  }),
  watch: {
    files: {
      deep: true,
      handler: function () {
        if (this._writeCurrentDraft) this._writeCurrentDraft()
      },
    },
    '$store.state.conversation.selectText': function (text) {
      if (text && this.editorReady && !this.settingContent) {
        this.settingContent = true
        if (this.editor) this.editor.commands.setContent(text, { emitUpdate: true })
        this.focusEditor()
        this.isEmpty = false
        this.$store.commit('conversation/SET_SELECT_TEXT', '')
        this.settingContent = false
      }
    },
    replyMessageId: function () {
      if (this.replyMessageId) this.focusEditor()
    },
    disabled: function () {
      this.syncEditorEditable()
    },
    isSending: function () {
      this.syncEditorEditable()
    },
    isTaskRunning: function () {
      this.syncEditorEditable()
    },
    // 当 placeholder prop 变化时，更新编辑器的 placeholder 属性
    // 1:1 对齐原版 DefaultMessageEditorContainer 中 placeholder 的动态计算
    placeholder: function (val) {
      if (this.editor && !this.editor.isDestroyed) {
        try {
          this.editor.extensionStorage.placeholder.placeholder = val || '描述你的任务…'
        } catch (e) { /* 扩展未初始化时忽略 */ }
      }
    },
    showLoading: function (val) {
      // showLoading 为 true 时显示"加载中…"，placeholder 区域由模板中的 v-if 控制
    },
  },
  methods: {
    /** 任务运行中允许继续输入（排队下一条）；仅首次发送准备阶段禁用 */
    isEditorEditable: function () {
      return resolveEditorEditable({
        disabled: this.disabled,
        isSending: this.isSending,
        isTaskRunning: this.isTaskRunning,
      })
    },
    syncEditorEditable: function () {
      if (this.editor && !this.editor.isDestroyed) {
        this.editor.setEditable(this.isEditorEditable())
      }
    },
    initEditor: function () {
      var self = this
      try {
        var emptyContent = { type: 'doc', content: [{ type: 'paragraph' }] }

      // 对齐原版 MagicRichEditor：Enter 发送、Shift+Enter 硬换行
      var starterKit = StarterKit.configure({
        heading: { levels: [1, 2, 3] },
        hardBreak: false,
        link: { openOnClick: false, HTMLAttributes: { class: 'editor-link' } },
      }).extend({
        addKeyboardShortcuts: function () {
          return {
            Enter: function () { return self.sendWhenEnter },
          }
        },
      })

      var extensions = [
        starterKit,
        HardBreak,
        Image.configure({ inline: true, allowBase64: true }),
        TextAlign.configure({ types: ['heading', 'paragraph'] }),
        // 1:1 对齐原版 ProseMirror ::before 伪元素 placeholder
        Placeholder.configure({
          placeholder: self.placeholder || '描述你的任务…',
        }),
      ]

      if (self.mentionEnabled) {
        try {
          if (!self._mentionSuggestionFactory) {
            self._mentionSuggestionFactory = createMentionSuggestion(self)
          }
          extensions.push(configureMention(self._mentionSuggestionFactory))
          extensions.push(MentionTriggerTracker)
        } catch (e) {
          console.warn('Mention setup failed, @mention disabled:', e)
        }
      }

      var draft = DraftService.getDraft(self.effectiveConversationId, self.effectiveTopicId)
      var initContent = (draft && draft.content) ? draft.content : emptyContent

      self.editor = new Editor({
        extensions: extensions,
        content: initContent,
        editable: self.isEditorEditable(),
        editorProps: {
          handleKeyDown: function (_view, event) {
            if (self.mentionSuggestion.visible) {
              if (self._mentionSuggestionHandlers && self._mentionSuggestionHandlers.onEditorKeyDown) {
                return self._mentionSuggestionHandlers.onEditorKeyDown(event)
              }
              return true
            }
            if (self.sendWhenEnter && event.key === 'Enter' && !event.shiftKey) {
              event.preventDefault()
              self.handleSend()
              return true
            }
            return false
          },
        },
        onUpdate: function (context) {
          if (self.settingContent) return
          try {
            var e = context.editor
            var json = e.getJSON()
            var text = e.getText() || ''
            if (self._mentionSuggestionHandlers && self._mentionSuggestionHandlers.onEditorDocChange) {
              self._mentionSuggestionHandlers.onEditorDocChange(e)
            }
            if (json && typeof json === 'object' && 'type' in json) {
              self.$store.dispatch('editor/setValue', json)
              if (self._writeCurrentDraft) self._writeCurrentDraft()
              self.isEmpty = !text
            }
          } catch (error) {
            console.error('Error updating editor content:', error)
          }
        },
        onCreate: function (context) {
          self.editorReady = true
          var text = context.editor.getText() || ''
          self.isEmpty = !text.trim()
        },
      })

      // Update file upload editor ref
      if (self._uploadMeta) {
        self._uploadMeta.editorRef = { value: { editor: self.editor } }
      }

      self.setupSendAndDraft()
      } catch (e) {
        // 测试环境（jsdom + 无 @vue/composition-api 插件）中可能初始化失败，
        // 此时编辑器降级为空 editor，组件仍可正常渲染 props/样式
        console.warn('MessageEditor initEditor failed, editor will be null:', e.message)
        self.editor = null
        self.editorReady = false
      }
    },

    setupSendAndDraft: function () {
      var self = this

      var getEditorJSON = function () {
        try {
          var editor = self.editor
          var json = editor ? editor.getJSON() : null
          if (!json || typeof json !== 'object' || !('type' in json)) {
            return { json: { type: 'doc', content: [{ type: 'paragraph' }] }, onlyText: true }
          }
          return { json: json, onlyText: isOnlyTextJSON(json) }
        } catch (error) {
          return { json: { type: 'doc', content: [{ type: 'paragraph' }] }, onlyText: true }
        }
      }

      var onAfterSend = function () {
        self.applyAfterSendCleanup()
      }

      var onBeforeSend = function () {
        if (self.beforeSendCreateTopic && self.conversationId) {
          return ChatApi.createTopic(undefined, self.conversationId).then(function (res) {
            var tid = res && res.data && res.data.seq && res.data.seq.message && res.data.seq.message.create_topic
              ? res.data.seq.message.create_topic.id
              : null
            if (tid) {
              self.$store.dispatch('conversation/updateConversationCurrentTopicId', {
                conversationId: self.conversationId,
                topicId: tid,
              })
            }
          }).catch(function (error) {
            console.error('Error before send:', error)
          })
        }
        return Promise.resolve()
      }

      var sendHook = useMessageSend({
        sendDisabled: function () { return self.sendDisabled },
        getEditorJSON: getEditorJSON,
        uploadFilesForSend: self.uploadFilesForSend,
        onAfterSend: onAfterSend,
        onBeforeSend: onBeforeSend,
      })

      self._getEditorJSON = getEditorJSON
      self._handleSend = sendHook.handleSend
      self._handleSendWithoutCheck = sendHook.handleSendWithoutCheck
      self._writeCurrentDraft = this.createDraftWriter()
    },

    // ====== Draft Management ======
    createDraftWriter: function () {
      var self = this
      return function () {
        if (self._draftTimer) clearTimeout(self._draftTimer)
        if (!self.effectiveConversationId) return
        self._draftTimer = setTimeout(function () {
          var content = self.editor ? self.editor.getJSON() : {}
          var fileData = (self.files || []).map(function (f) {
            var clean = { id: f.id, name: f.name, file: f.file, size: f.size, status: f.status, progress: f.progress, result: f.result }
            return clean
          })
          DraftService.writeDraft(self.effectiveConversationId, self.effectiveTopicId, {
            content: content,
            files: fileData,
          })
        }, 1000)
      }
    },

    loadDraft: function (convId, topicId) {
      var self = this
      if (!self.editorReady || self.settingContent) return

      self.settingContent = true
      try {
        if (DraftService.hasDraft(convId, topicId || '')) {
          var draft = DraftService.getDraft(convId, topicId || '')
          if (self.editor) self.editor.commands.setContent((draft && draft.content) || '', { emitUpdate: true })
          self.$store.dispatch('editor/setValue', draft ? draft.content : undefined)

          var draftFiles = ((draft && draft.files) || [])
            .filter(function (f) { return f.file !== null })
            .map(function (f) { return Object.assign({}, f, { file: f.file }) })
          self.setFiles(draftFiles)

          var text = self.editor ? self.editor.getText() : ''
          self.isEmpty = !text
        } else {
          if (self.editor) self.editor.chain().clearContent().run()
          self.isEmpty = true
          self.$store.dispatch('editor/setValue', undefined)
          self.setFiles([])
        }
      } catch (error) {
        console.error('Error loading draft:', error)
        if (self.editor) self.editor.chain().clearContent().run()
        self.isEmpty = true
        self.$store.dispatch('editor/setValue', undefined)
        self.setFiles([])
      } finally {
        self.settingContent = false
      }
    },

    // ====== Emoji ======
    onAddEmoji: function (emoji) {
      try {
        if (this.editor) {
          this.editor.chain().focus().insertContent(emoji.emoji || emoji.name || '😊').run()
        }
      } catch (error) {
        console.debug('Add emoji focus skipped')
      }
    },

    applyAfterSendCleanup: function () {
      if (!this.clearAfterSend) return
      this.isEmpty = true
      if (this.editor) this.editor.chain().clearContent().run()
      if (this.effectiveConversationId) {
        DraftService.deleteDraft(this.effectiveConversationId, this.effectiveTopicId)
      }
      this.setFiles([])
      this.$store.dispatch('reply/reset')
      this.$store.dispatch('edit/reset')
      this.$store.dispatch('editor/setValue', undefined)
    },

    // ====== Send ======
    closeMentionSuggestion: function () {
      this.mentionSuggestion.visible = false
      this.mentionSuggestion.items = []
      this.mentionSuggestion.selectedIndex = 0
      this.mentionSuggestion.loading = false
      this.mentionSuggestion.query = ''
      this.mentionSuggestion.catalog = 'default'
      this.mentionSuggestion.navigationStack = []
      this.mentionSuggestion.command = null
      this.mentionSuggestion.clientRect = null
      this.mentionSuggestion.selectedItems = []
      this.mentionSuggestion.openMode = 'typed'
      this.mentionSuggestion.multiMode = false
    },
    focusMentionSearch: function () {
      const panel = this.$refs.mentionPanel
      if (panel && typeof panel.focusSearch === 'function') {
        panel.focusSearch()
      }
    },
    onMentionSuggestionBack: function () {
      if (this._mentionSuggestionHandlers && this._mentionSuggestionHandlers.back) {
        this._mentionSuggestionHandlers.back()
      }
    },
    onMentionSuggestionSelect: function (item, event) {
      if (this._mentionSuggestionHandlers && this._mentionSuggestionHandlers.select) {
        this._mentionSuggestionHandlers.select(item, event)
      }
    },
    onMentionSuggestionHover: function (index) {
      if (this._mentionSuggestionHandlers && this._mentionSuggestionHandlers.hover) {
        this._mentionSuggestionHandlers.hover(index)
      }
    },
    onMentionSuggestionToggleSelect: function (item) {
      if (this._mentionSuggestionHandlers && this._mentionSuggestionHandlers.toggleSelect) {
        this._mentionSuggestionHandlers.toggleSelect(item)
      }
    },
    onMentionSuggestionConfirm: function () {
      if (this._mentionSuggestionHandlers && this._mentionSuggestionHandlers.confirm) {
        this._mentionSuggestionHandlers.confirm()
      }
    },
    onMentionEnableMulti: function () {
      if (this._mentionSuggestionHandlers && this._mentionSuggestionHandlers.enableMultiMode) {
        this._mentionSuggestionHandlers.enableMultiMode()
      }
    },
    onMentionSuggestionQuery: function (query) {
      if (this._mentionSuggestionHandlers && this._mentionSuggestionHandlers.setQuery) {
        this._mentionSuggestionHandlers.setQuery(query)
      } else {
        this.mentionSuggestion.query = query || ''
      }
    },
    onMentionSearchKeydown: function (event) {
      if (this._mentionSuggestionHandlers && this._mentionSuggestionHandlers.onEditorKeyDown) {
        this._mentionSuggestionHandlers.onEditorKeyDown(event)
      }
    },
    openMentionPanel: function () {
      if (!this.editor || !this.mentionEnabled) return
      if (this._mentionSuggestionHandlers && this._mentionSuggestionHandlers.openManual) {
        this._mentionSuggestionHandlers.openManual()
        return
      }
      // 兜底：工厂未就绪时仍尝试聚焦编辑器
      this.editor.chain().focus().run()
    },
    handleSend: function () {
      if (this.sendDisabled) return
      var editorContent = this._getEditorJSON ? this._getEditorJSON() : { json: null, onlyText: true }
      var mentions = extractMentionsFromContent(editorContent.json)
      var sendData = {
        jsonValue: editorContent.json,
        normalValue: this.editor ? this.editor.getText() || '' : '',
        files: this.files || [],
        onlyTextContent: editorContent.onlyText,
        mentions: mentions,
      }
      var hasSendListener = this.$listeners && this.$listeners.send
      if (hasSendListener) {
        var self = this
        var emitSend = function (payload) {
          self.$emit('send', payload)
          self.applyAfterSendCleanup()
        }
        if (this.uploadFilesForSend) {
          this.uploadFilesForSend(editorContent.json)
            .then(function (result) {
              var reported = (result && Array.isArray(result.reportedFiles))
                ? result.reportedFiles
                : []
              // D26：后端暂存按 file_key 落盘（含后缀）；只传 file_id 会 404
              var attachments = reported.map(function (r) {
                return {
                  file_id: r.file_id || '',
                  file_key: r.file_key || '',
                  file_name: r.file_name || '',
                  file_size: r.file_size || 0,
                }
              })
              emitSend({
                jsonValue: (result && result.transformedJsonContent) || editorContent.json,
                normalValue: self.editor ? self.editor.getText() || '' : '',
                files: self.files || [],
                attachments: attachments,
                onlyTextContent: editorContent.onlyText,
                mentions: mentions,
              })
            })
            .catch(function (err) {
              if (self.$message) {
                self.$message.error((err && err.message) || '文件上传失败')
              }
            })
          return
        }
        emitSend(sendData)
        return
      }
      if (this._handleSend) {
        this._handleSend(sendData.jsonValue, sendData.onlyTextContent)
      }
    },

    // ====== Reply/Edit ======
    handleReferClick: function () {
      // TODO: Scroll to referenced/edited message — part of 子功能 7
    },

    cancelReply: function () {
      this.$store.dispatch('reply/reset')
    },

    cancelEdit: function () {
      this.$store.dispatch('edit/reset')
      if (this.editor) this.editor.commands.setContent('', { emitUpdate: true })
      this.setFiles([])
      this.isEmpty = true
    },

    clear: function () {
      if (this.editor) this.editor.commands.setContent('', { emitUpdate: true })
      this.setFiles([])
      this.isEmpty = true
    },

    setContent: function (content) {
      var value = content
      if (typeof content === 'string') {
        value = content
      } else if (content && content.type) {
        value = content
      }
      if (this.editor) {
        this.editor.commands.setContent(value || '', { emitUpdate: true })
        this.isEmpty = !value
      }
    },

    // ====== Focus ======
    focusEditor: function () {
      try {
        if (this.editor) this.editor.chain().focus().run()
      } catch (error) {
        console.debug('Editor focus skipped')
      }
    },
  },
  mounted: function () {
    var self = this
    var initPromise = DraftService.initDrafts()
    if (initPromise && typeof initPromise.then === 'function') {
      initPromise.then(function () {
        self.initEditor()
      })
    } else {
      self.initEditor()
    }
  },
  beforeDestroy: function () {
    if (!this.editor || this.editor.isDestroyed) {
      this.editor = null
      return
    }
    try {
      if (this.editor.view) {
        var content = this.editor.getJSON() || {}
        var fileData = (this.files || []).map(function (f) {
          var clean = { id: f.id, name: f.name, file: f.file, size: f.size, status: f.status, progress: f.progress, result: f.result }
          return clean
        })
        if (this.effectiveConversationId) {
          DraftService.writeDraft(this.effectiveConversationId, this.effectiveTopicId, {
            content: content,
            files: fileData,
          })
        }
      }
      this.editor.destroy()
    } catch (e) {
      console.warn('[MessageEditor] destroy skipped:', e && e.message ? e.message : e)
    }
    this.editor = null
  },
}
</script>

<style scoped>
/* ── 顶部工具栏 — 1:1 对齐原版 topBarLeft / topBarRight ── */
.top-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  min-height: 22px;
}
.top-toolbar-left,
.top-toolbar-right {
  display: flex;
  align-items: center;
  gap: 4px;
}

/* @提及按钮 — 1:1 对齐原版 At 组件
   "rounded-md border p-1 text-[10px] leading-[14px]"
   hover:bg-secondary active:bg-muted */
.at-mention-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  cursor: pointer;
  border: 1px solid #e5e5ea;
  border-radius: 6px;
  background: transparent;
  color: #666;
  padding: 4px;
  transition: all 0.15s;
  width: fit-content;
  font-size: 10px;
  line-height: 14px;
}
.at-mention-btn:hover {
  background: #f5f5f5;
  color: #7c5cfc;
}
.at-mention-btn.at-active {
  background: #ede9fe;
  color: #7c5cfc;
  border-color: #7c5cfc;
}

/* 通用小按钮 */
.editor-btn {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  border: none;
  background: transparent;
  color: #888;
  cursor: pointer;
  padding: 4px 6px;
  border-radius: 6px;
  transition: all 0.15s;
  font-size: 13px;
}
.editor-btn:hover { background: #f5f5f5; color: #555; }
.editor-btn.active { background: #ede9fe; color: #7c5cfc; }
.btn-label { font-size: 12px; }

/* ── 编辑器内容区
   1:1 对齐原版 messageEditorContentVariants:
     "min-h-[50px] flex-1 overflow-y-auto text-sm leading-5"
   min-height 由外层 MagicInputLayout.input-main 下放，这里 flex-1 撑满可用空间
   最大高度 max(50vh, 170px) 确保内容多时滚动 ── */
.editor-wrapper {
  position: relative;
  flex: 1 1 auto;
  width: 100%;
  min-height: 0;
  height: 100%;
  overflow-y: auto;
  overflow-x: hidden;
  scrollbar-width: thin;
  padding: 2px 0;
  cursor: text;
  display: flex;
  flex-direction: column;
  box-sizing: border-box;
}
.editor-wrapper::-webkit-scrollbar {
  width: 4px;
}
.editor-wrapper::-webkit-scrollbar-thumb {
  background: rgba(0, 0, 0, 0.15);
  border-radius: 4px;
}
.editor-content {
  outline: none;
  font-size: 15px;
  line-height: 1.5;
  color: #333;
  /* 铺满外层高度，避免只上半截能点、下半截点到空 div */
  flex: 1 1 auto;
  width: 100%;
  min-height: 100%;
  display: flex;
  flex-direction: column;
  box-sizing: border-box;
}
.editor-placeholder {
  position: absolute;
  top: 4px;
  left: 0;
  color: #bbb;
  font-size: 15px;
  line-height: 1.5;
  pointer-events: none;
  user-select: none;
}
/* 加载中占位文字 — 1:1 对齐原版 t("messageEditor.placeholderLoading") */
.editor-placeholder-loading {
  position: absolute;
  top: 4px;
  left: 0;
  color: #999;
  font-size: 15px;
  line-height: 1.5;
  pointer-events: none;
  user-select: none;
}

.editor-footer--topic {
  padding: 6px 10px 8px;
  width: 100%;
  box-sizing: border-box;
  position: relative;
  z-index: 2;
}
.editor-footer--topic .footer-left {
  min-width: 0;
  overflow: hidden;
}
.editor-footer--topic .footer-right {
  flex-shrink: 0;
}
.editor-wrapper--topic {
  flex: 1 1 auto;
  max-height: 120px;
  min-height: 40px;
}

.editor-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 14px 10px;
  flex-shrink: 0;
}
.footer-left { flex: 1; display: flex; align-items: center; min-width: 0; }
.footer-right { display: flex; align-items: center; gap: 4px; flex-shrink: 0; }

/* ── 模型选择器按钮
   1:1 对齐原版 ModelSwitchTriggerContent:
     "inline-flex items-center gap-1 text-xs font-normal leading-4 text-secondary-foreground"
   ── */
.model-switch-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 28px;
  padding: 0 8px;
  border: none;
  border-radius: 6px;
  background: #f5f5f7;
  color: #555;
  cursor: pointer;
  font-size: 12px;
  font-weight: 400;
  line-height: 16px;
  transition: all 0.15s;
  white-space: nowrap;
}
.model-switch-btn:hover { background: #ececf0; color: #333; }
/* 模型名显示 */
.model-name {
  font-size: 12px;
  line-height: 16px;
  color: #555;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 100px;
}
.model-name--placeholder {
  color: #999;
}
/* 模型加载 spinner 旋转动画 */
.model-loading-spinner {
  animation: modelSpin 1s linear infinite;
  flex-shrink: 0;
  color: #999;
}
@keyframes modelSpin {
  from { transform: rotate(0deg); }
  to { transform: rotate(360deg); }
}
.model-dots {
  display: flex;
  align-items: center;
  gap: 3px;
}
.model-dot {
  width: 14px; height: 14px;
  border-radius: 3px;
  flex-shrink: 0;
}
.model-dot--purple {
  background: linear-gradient(149deg, rgb(38,31,70) 33%, rgb(36,26,214) 66%, rgb(165,23,253) 100%);
}
.model-dot--yellow {
  background: #ffdb0f;
}
.model-chevron { flex-shrink: 0; opacity: 0.5; }

/* ── 底部工具栏按钮（联网/MCP/上传/模式/图片生成） ── */
.toolbar-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px; height: 32px;
  border: none;
  border-radius: 8px;
  background: transparent;
  cursor: pointer;
  color: #888;
  transition: all 0.15s;
  position: relative;
}
.toolbar-btn:hover { background: #f5f5f5; color: #555; }
.toolbar-btn.active { background: #ede9fe; color: #7c5cfc; }

/* 联网搜索按钮 — 1:1 原版 INTERNET_SEARCH
   启用态：bg-primary text-white
   禁用态：bg-[#f5f5f5] text-foreground */
.internet-btn.internet-active {
  background: #7c5cfc;
  color: #fff;
}
.internet-btn.internet-active:hover {
  background: #6b4ce0;
  color: #fff;
}

/* 上传按钮包装器 — 为 badge 提供 relative 定位上下文 */
.upload-btn-wrapper {
  position: relative;
  display: inline-flex;
}

/* 上传文件计数 Badge — 1:1 原版 Badge 显示文件数 */
.upload-badge {
  position: absolute;
  top: -2px;
  right: -6px;
  min-width: 16px;
  height: 16px;
  border-radius: 8px;
  background: #7c5cfc;
  color: #fff;
  font-size: 10px;
  font-weight: 600;
  line-height: 16px;
  text-align: center;
  padding: 0 4px;
  pointer-events: none;
}

/* 由于 upload-badge 需要相对 positioning，在 editor-footer .footer-right 中通过 gap 调整 */
.toolbar-btn--upload {
  position: relative;
}
.toolbar-badge {
  position: absolute; top: 1px; right: 1px;
  min-width: 14px; height: 14px;
  border-radius: 7px;
  background: #7c5cfc; color: #fff;
  font-size: 9px; font-weight: 600;
  display: flex; align-items: center; justify-content: center;
  padding: 0 3px;
}
.toolbar-divider {
  width: 1px; height: 16px;
  background: #e5e5ea;
  margin: 0 2px;
}

/* ── 发送按钮
   1:1 对齐原版 SEND_BUTTON:
     "rounded-[8px] bg-foreground text-background"
     禁用: "cursor-not-allowed bg-fill text-muted-foreground opacity-70"
     发送中: Spinner 旋转动画 ── */
.send-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px; height: 32px;
  border: none;
  border-radius: 8px;
  background: #7c5cfc;
  color: #fff;
  cursor: pointer;
  transition: all 0.15s;
  flex-shrink: 0;
}
.send-btn:hover { background: #6b4ce0; }
.send-btn.disabled,
.send-btn:disabled {
  background: #e8e8ed;
  color: #bbb;
  cursor: not-allowed;
}

.stop-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px; height: 32px;
  border: none;
  border-radius: 8px;
  background: #111;
  color: #fff;
  cursor: pointer;
  transition: all 0.15s;
  flex-shrink: 0;
}
.stop-btn:hover { opacity: 0.9; }
.stop-btn.loading,
.stop-btn:disabled {
  opacity: 0.7;
  cursor: not-allowed;
}

/* 发送中旋转动画 — 1:1 原版 Spinner animate-spin */
.send-spinner {
  animation: sendSpin 1s linear infinite;
}
@keyframes sendSpin {
  from { transform: rotate(0deg); }
  to { transform: rotate(360deg); }
}

.refer-message {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 4px 0;
  color: #7c5cfc;
  font-size: 13px;
  cursor: pointer;
}
.refer-message.edit-message { color: #f59e0b; }
.refer-text { flex: 1; }
.refer-close {
  border: none;
  background: none;
  color: #999;
  cursor: pointer;
  padding: 2px;
  display: flex;
}
.refer-close:hover { color: #555; }

/* ProseMirror — 1:1 对齐原版 messageEditorContentEditorClasses:
     "m-0 h-full min-h-[40px] break-words border-none bg-transparent font-normal text-inherit outline-none"
   高度由 .editor-wrapper 约束，内容多时编辑器自然扩展，底部发送栏始终可见 */
>>> .ProseMirror {
  outline: none;
  flex: 1 1 auto;
  width: 100%;
  min-height: 100%;
  height: 100%;
  overflow: visible;
  max-height: none;
  caret-color: #333;
  margin: 0;
  border: none;
  background: transparent;
  word-break: break-word;
  cursor: text;
  box-sizing: border-box;
}
>>> .ProseMirror:focus,
>>> .ProseMirror:focus-visible {
  outline: none;
  box-shadow: none;
}
>>> .ProseMirror p {
  margin: 0;
  padding: 0;
  line-height: 1.5;
  min-height: 1.5em;
  position: relative;
}
>>> .editor-content img { max-width: 100%; border-radius: 6px; }
>>> .editor-link { color: #7c5cfc; text-decoration: underline; }
/* 1:1 对齐原版 messageEditorContentMentionClasses:
     "mx-0.5 inline cursor-pointer overflow-hidden text-ellipsis rounded bg-primary/10 px-1 py-0.5 align-top text-xs font-normal leading-5 text-primary" */
>>> .editor-mention {
  display: inline;
  cursor: pointer;
  overflow: hidden;
  text-overflow: ellipsis;
  border-radius: 4px;
  background: rgba(124, 92, 252, 0.1);
  color: #7c5cfc;
  padding: 2px 4px;
  vertical-align: top;
  font-size: 12px;
  font-weight: 400;
  line-height: 1.5;
  margin: 0 2px;
}

/* ── 编辑器加载骨架屏
   1:1 对齐原版编辑器加载中：占位文字行 + 模型选择器骨架 + 操作按钮骨架
   使用 CSS 脉冲动画模拟 content loading ── */
.editor-skeleton {
  padding: 10px 0;
}
.skeleton-lines {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 8px 0;
}
.skeleton-line {
  height: 14px;
  border-radius: 6px;
  background: linear-gradient(90deg, #eee 25%, #f5f5f5 50%, #eee 75%);
  background-size: 200% 100%;
  animation: skeletonShimmer 1.5s ease-in-out infinite;
}
.skeleton-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 0 4px;
}
.skeleton-model-btn {
  width: 90px;
  height: 28px;
  border-radius: 6px;
  background: linear-gradient(90deg, #eee 25%, #f5f5f5 50%, #eee 75%);
  background-size: 200% 100%;
  animation: skeletonShimmer 1.5s ease-in-out infinite;
}
.skeleton-toolbar-right {
  display: flex;
  align-items: center;
  gap: 8px;
}
.skeleton-btn {
  width: 32px;
  height: 32px;
  border-radius: 8px;
  background: linear-gradient(90deg, #eee 25%, #f5f5f5 50%, #eee 75%);
  background-size: 200% 100%;
  animation: skeletonShimmer 1.5s ease-in-out infinite;
}
.skeleton-btn--send {
  width: 32px;
}
.skeleton-divider {
  width: 1px;
  height: 16px;
  background: #e5e5ea;
  margin: 0 2px;
}

@keyframes skeletonShimmer {
  0% { background-position: 200% 0; }
  100% { background-position: -200% 0; }
}
</style>
