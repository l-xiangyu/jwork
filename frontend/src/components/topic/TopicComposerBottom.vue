<template>
  <div class="topic-composer-bottom" data-testid="topic-composer-bottom">
    <div
      class="composer-card"
      :class="{ focused: isFocused }"
    >
      <!-- 任务进度条 + 消息队列（输入框上方） -->
      <div v-if="showTaskBar || queue.length" class="composer-top-nodes">
        <task-progress-bar v-if="showTaskBar" :tasks="taskSteps" />
        <message-queue-panel
          v-if="queue.length"
          :queue="queue"
          :editing-id="editingQueueId"
          @remove="onRemoveQueue"
          @start-edit="onStartEditQueue"
          @cancel-edit="onCancelEditQueue"
          @send-now="onSendQueueNow"
        />
      </div>

      <!-- 模式切换 + 场景徽章 -->
      <div class="composer-controls-row">
        <topic-mode-toggle
          :value="topicMode"
          :allow-change-mode="allowChangeMode"
          @input="onModeChange"
          @create-topic-with-mode="$emit('create-topic-with-mode', $event)"
        />
        <span v-if="shouldShowSceneControls" class="controls-divider" />
        <selected-scene-badge
          v-if="shouldShowCurrentSceneBadge && currentScene"
          :scene="currentScene"
          @close="onSceneClose"
        />
        <scene-switcher
          v-else-if="shouldShowSceneControls && !currentScene"
          class="scene-switcher-inline"
          :scenes="scenes"
          @select="onSceneSelect"
        />
        <el-button
          type="text"
          size="mini"
          class="mcp-ctx-btn"
          @click="mcpContextVisible = true"
        >MCP 上下文</el-button>
      </div>

      <!-- 富文本编辑器 -->
      <div class="composer-editor-wrap">
        <message-editor
          ref="editor"
          :visible="true"
          :bordered="false"
          :min-height="editorMinHeight"
          :placeholder="editorPlaceholder"
          :mention-enabled="true"
          :mention-project-id="projectId"
          :mention-project-folder="projectFolder"
          :mention-workspace-id="workspaceId"
          :is-sending="isSending"
          :is-task-running="isTaskRunning"
          :stop-event-loading="stopEventLoading"
          :is-editing-queue-item="!!editingQueueId"
          :disabled="isSending && !isTaskRunning"
          :internet-search="internetSearch"
          :mcp-count="mcpCount"
          :model-name="modelName"
          :model-loading="modelLoading"
          send-when-enter
          :clear-after-send="!isTaskRunning"
          class-name="topic-composer-editor"
          @send="onEditorSend"
          @interrupt="onInterrupt"
          @mention-click="$emit('mention-click')"
          @model-select="showModelSelector"
          @mcp-select="showMCPSelector"
          @update:internetSearch="internetSearch = $event"
          @focus="isFocused = true"
          @blur="isFocused = false"
        />
      </div>

      <mcp-selector-dialog
        :visible="mcpSelectorVisible"
        v-model="selectedMcpServers"
        @close="mcpSelectorVisible = false"
        @change="onMcpSelectionChange"
      />

      <mcp-context-dialog
        :visible.sync="mcpContextVisible"
        @confirm="onMcpContextConfirm"
      />

      <model-selector-dialog
        :visible="modelSelectorVisible"
        v-model="selectedModelName"
        @close="modelSelectorVisible = false"
        @change="onModelSelectionChange"
      />

      <!-- 技能配置面板 -->
      <div
        v-if="currentScene"
        class="scene-config-wrap"
        :style="{ minHeight: scenePanelMinHeight + 'px' }"
      >
        <scene-config-panel
          :panels="sceneConfigPanels"
          :loading="sceneConfigLoading"
          variant="topic"
          :field-values="sceneFieldValues"
          :selected-template-key="selectedTemplateKey"
          @field-change="onSceneFieldChange"
          @template-select="onSceneTemplateSelect"
          @guide-click="onSceneGuideClick"
        />
      </div>
    </div>
  </div>
</template>

<script>
import MessageEditor from '@/components/MessageEditor'
import McpSelectorDialog from '@/components/McpSelectorDialog'
import McpContextDialog from '@/components/McpContextDialog'
import ModelSelectorDialog from '@/components/ModelSelectorDialog'
import SelectedSceneBadge from '@/components/SelectedSceneBadge'
import SceneConfigPanel from '@/components/SceneConfigPanel'
import TopicModeToggle from '@/components/topic/TopicModeToggle'
import TaskProgressBar from '@/components/topic/TaskProgressBar'
import MessageQueuePanel from '@/components/topic/MessageQueuePanel'
import { INPUT_CONTAINER_MIN_HEIGHT } from '@/constants/topicComposer'
import { getScenesForAgent } from '@/constants/agentScenes'
import { fetchSceneSkillConfig } from '@/services/sceneConfigService'
import { resolveTopicSceneControls, canChangeTopicMode } from '@/utils/topicSceneControls'
import {
  createQueuedMessage,
  queueMessagePreview,
  removeQueueMessage,
  patchQueueMessage,
} from '@/utils/messageQueue'
import {
  fetchAvailableModels,
  formatModelLabel,
  getSelectedModelName,
  resolveSelectedModelName,
} from '@/services/chat/modelSelectionService'
import { INTERNET_SEARCH_DEFAULT } from '@/utils/env'

export default {
  name: 'TopicComposerBottom',
  components: {
    MessageEditor,
    McpSelectorDialog,
    McpContextDialog,
    ModelSelectorDialog,
    SelectedSceneBadge,
    SceneConfigPanel,
    TopicModeToggle,
    TaskProgressBar,
    MessageQueuePanel,
  },
  props: {
    topicMode: { type: String, default: '' },
    agentCode: { type: String, default: '' },
    messagesLength: { type: Number, default: 0 },
    projectId: { type: String, default: '' },
    topicId: { type: String, default: '' },
    projectFolder: { type: String, default: '' },
    workspaceId: { type: String, default: 'default' },
    isTaskRunning: { type: Boolean, default: false },
    isSending: { type: Boolean, default: false },
    stopEventLoading: { type: Boolean, default: false },
    taskSteps: { type: Array, default: () => [] },
    placeholder: { type: String, default: '' },
  },
  data() {
    return {
      isFocused: false,
      currentScene: null,
      queue: [],
      editingQueueId: '',
      sceneConfigPanels: [],
      sceneConfigLoading: false,
      sceneFieldValues: {},
      selectedTemplateKey: '',
      scenePanelMinHeight: 0,
      internetSearch: INTERNET_SEARCH_DEFAULT,
      mcpSelectorVisible: false,
      mcpContextVisible: false,
      selectedMcpServers: [],
      mcpCount: 0,
      modelLoading: false,
      modelSelectorVisible: false,
      selectedModelName: '',
    }
  },
  computed: {
    modelName() {
      return formatModelLabel(this.selectedModelName)
    },
    editorMinHeight() {
      return INPUT_CONTAINER_MIN_HEIGHT.TopicPage
    },
    scenes() {
      return getScenesForAgent(this.agentCode || this.topicMode)
    },
    sceneControls() {
      return resolveTopicSceneControls(this.scenes, this.currentScene)
    },
    shouldShowSceneControls() {
      // 有消息后隐藏场景快捷按钮，给消息区让出空间
      if (this.messagesLength > 0) return false
      return this.sceneControls.shouldShowSceneControls
    },
    shouldShowCurrentSceneBadge() {
      return this.sceneControls.shouldShowCurrentSceneBadge
    },
    allowChangeMode() {
      return canChangeTopicMode(this.messagesLength)
    },
    showTaskBar() {
      return this.taskSteps && this.taskSteps.length > 0 && this.messagesLength > 0
    },
    editorPlaceholder() {
      if (this.placeholder) return this.placeholder
      return '描述你的任务… (@ 提及项目文件)'
    },
  },
  watch: {
    agentCode: {
      immediate: true,
      handler() {
        this.syncSceneSelection()
      },
    },
    scenes: {
      immediate: true,
      handler() {
        this.syncSceneSelection()
      },
    },
    currentScene(val) {
      if (val) {
        this.loadSceneConfig(val.id)
      } else {
        this.sceneConfigPanels = []
        this.scenePanelMinHeight = 0
      }
    },
    projectId() {
      this.resetQueueForTopicChange()
    },
    topicId() {
      this.resetQueueForTopicChange()
    },
  },
  mounted() {
    void this.bootstrapModelSelection()
  },
  methods: {
    async bootstrapModelSelection() {
      this.modelLoading = true
      try {
        const models = await fetchAvailableModels()
        this.selectedModelName = resolveSelectedModelName(models)
      } catch {
        this.selectedModelName = getSelectedModelName()
      } finally {
        this.modelLoading = false
      }
    },
    syncSceneSelection() {
      const { currentScene } = resolveTopicSceneControls(this.scenes, this.currentScene)
      this.currentScene = currentScene
    },
    async loadSceneConfig(sceneId) {
      this.sceneConfigLoading = true
      this.scenePanelMinHeight = 120
      try {
        const config = await fetchSceneSkillConfig(sceneId)
        this.sceneConfigPanels = config.panels || []
      } finally {
        this.sceneConfigLoading = false
      }
    },
    onModeChange(code) {
      this.$emit('update:topicMode', code)
      this.$emit('mode-change', code)
    },
    onSceneSelect(scene) {
      this.currentScene = scene
      this.$emit('scene-change', scene)
    },
    onSceneClose() {
      this.currentScene = null
      this.$emit('scene-change', null)
    },
    onSceneFieldChange(payload) {
      this.sceneFieldValues = { ...this.sceneFieldValues, [payload.key]: payload.value }
    },
    onSceneTemplateSelect(key) {
      this.selectedTemplateKey = key
    },
    onSceneGuideClick(item) {
      this.$emit('guide-click', item)
    },
    onEditorSend(payload) {
      const text = payload.normalValue || queueMessagePreview(payload.jsonValue)
      if (this.editingQueueId) {
        this.queue = this.queue.map((m) =>
          m.id === this.editingQueueId
            ? { ...m, text, jsonContent: payload.jsonValue, isEditingLoading: false }
            : m,
        )
        this.editingQueueId = ''
        this.$refs.editor && this.$refs.editor.clear && this.$refs.editor.clear()
        return
      }
      if (this.isTaskRunning) {
        this.queue = [...this.queue, createQueuedMessage(text, payload.jsonValue, payload.files)]
        this.$refs.editor && this.$refs.editor.clear && this.$refs.editor.clear()
        return
      }
      this.$emit('send', {
        ...payload,
        mentions: payload.mentions || [],
        internetSearch: !!this.internetSearch,
      })
    },
    onInterrupt() {
      this.$emit('interrupt')
    },
    onRemoveQueue(id) {
      this.queue = patchQueueMessage(this.queue, id, { isDeletingLoading: true })
      setTimeout(() => {
        this.queue = removeQueueMessage(this.queue, id)
      }, 150)
    },
    onStartEditQueue(id) {
      const item = this.queue.find((m) => m.id === id)
      if (!item) return
      this.editingQueueId = id
      this.$refs.editor && this.$refs.editor.setContent && this.$refs.editor.setContent(item.jsonContent || item.text)
    },
    onCancelEditQueue() {
      this.editingQueueId = ''
      this.$refs.editor && this.$refs.editor.clear && this.$refs.editor.clear()
    },
    onSendQueueNow(id) {
      const item = this.queue.find((m) => m.id === id)
      if (!item || item.status !== 'pending') return
      if (this.isTaskRunning) return
      this.queue = patchQueueMessage(this.queue, id, { isSendingLoading: true, status: 'processing' })
      this.$emit('send', {
        jsonValue: item.jsonContent,
        normalValue: item.text,
        files: item.files || [],
        onlyTextContent: true,
        fromQueue: true,
        queueId: id,
        internetSearch: !!this.internetSearch,
      })
      this.queue = removeQueueMessage(this.queue, id)
      this.editingQueueId = this.editingQueueId === id ? '' : this.editingQueueId
    },
    processNextInQueue() {
      if (this.isTaskRunning) return
      const next = this.queue.find((m) => m.status === 'pending')
      if (next) {
        this.onSendQueueNow(next.id)
      }
    },
    resetQueueForTopicChange() {
      this.queue = []
      this.editingQueueId = ''
    },
    /** 供外部回填（重新编辑撤回消息） */
    setEditorContent(content) {
      if (this.$refs.editor && this.$refs.editor.setContent) {
        this.$refs.editor.setContent(content)
      }
    },
    showModelSelector() {
      this.modelSelectorVisible = true
    },
    onModelSelectionChange(name) {
      this.selectedModelName = name || ''
    },
    showMCPSelector() {
      this.mcpSelectorVisible = true
    },
    onMcpContextConfirm(ctx) {
      this.$emit('mcp-context', ctx)
    },
    onMcpSelectionChange(ids) {
      this.selectedMcpServers = ids
      this.mcpCount = ids.length
    },
  },
}
</script>

<style scoped>
.topic-composer-bottom {
  flex-shrink: 0;
  padding: 0 12px 8px;
  position: relative;
  z-index: 30;
}
.composer-card {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 6px 8px;
  border-radius: 16px;
  border: 1px solid var(--border-color, #e5e7eb);
  background: var(--sidebar-bg, #fafafa);
  max-width: 768px;
  margin: 0 auto;
  width: 100%;
  box-sizing: border-box;
  overflow: visible;
}
.composer-card.focused {
  border-color: #3b82f6;
}
.composer-top-nodes {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.composer-top-nodes:empty { display: none; }
.composer-controls-row {
  display: flex;
  align-items: center;
  gap: 8px;
  /* 不可 hidden：否则 TopicModeToggle 向上弹出的员工列表会被裁切 */
  overflow: visible;
  min-height: 24px;
}
.controls-divider {
  width: 1px;
  height: 18px;
  background: var(--border-color, #e5e7eb);
  flex-shrink: 0;
}
.scene-switcher-inline {
  flex: 1;
  min-width: 0;
  overflow: hidden;
}
.composer-editor-wrap {
  width: 100%;
  min-width: 0;
  overflow: visible;
}
.scene-config-wrap {
  overflow: hidden;
}
</style>
