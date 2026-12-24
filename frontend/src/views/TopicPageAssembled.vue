<template>
  <app-layout
    active-nav="home"
    :status-text="statusText"
    :status-type="statusType"
    :conversations="conversations"
    :active-conversation="projectId"
    :chat-history-open="chatHistoryOpen"
    @nav-change="onNavChange"
    @go-chat-home="goHome"
    @toggle-chat-history="toggleChatHistory"
    @select-conversation="navigateToProjectFromHistory"
    @delete-conversation="deleteConversationFromHistory"
  >
    <div class="topic-page-assembled" data-testid="topic-page-assembled">
      <topic-assembled-panels
        :show-detail="showDetailPanel"
        :show-project-resize-handle="true"
        :history-panel-open="false"
        :detail-fullscreen="detailFullscreen"
      >
        <template #sidebar>
          <div class="topic-sidebar-shell">
            <project-info-card
              ref="projectInfoCard"
              :project-id="projectId"
              :project-name="projectTitle"
              :is-pinned="isPinned"
              :is-collaboration="isCollaboration"
              :user-role="userRole"
              :project-options="projectOptions"
              :collaborator-text="collaboratorText"
              :rename-loading="topicRenameLoading"
              @workspace-home="goHome"
              @project-switch="onProjectSwitch"
              @rename="onProjectRename"
            />
            <topic-sidebar
              :project-id="projectId"
              :workspace-id="workspaceKey"
              :topic-id="topicId"
              :is-read-only="false"
            >
              <template #topicFiles>
                <chat-file-tree
                  ref="fileTree"
                  :conversation-id="projectId"
                  :workspace-id="workspaceKey"
                  :project-folder="projectFolder"
                  :extra-files="extraFiles"
                  :allow-edit="true"
                  @select-file="onSelectFile"
                />
              </template>
              <template #task>
                <div class="tab-placeholder-content">
                  <p class="tab-placeholder-hint">任务面板（后续实现）</p>
                </div>
              </template>
              <template #longMemory>
                <div class="tab-placeholder-content">
                  <p class="tab-placeholder-hint">长期记忆面板（后续实现）</p>
                </div>
              </template>
              <template #share>
                <div class="tab-placeholder-content">
                  <p class="tab-placeholder-hint">分享管理面板（后续实现）</p>
                </div>
              </template>
            </topic-sidebar>
          </div>
        </template>

        <template #detail>
          <file-detail-viewer
            ref="detailViewer"
            :file="detailFile"
            :project-id="projectId"
            :workspace-id="workspaceKey"
            @close="onDetailAllClosed"
            @tabs-change="hasDetailTabs = $event"
            @fullscreen-change="detailFullscreen = $event"
          />
        </template>

        <template #chat="{ collapsed, toggleCollapse }">
          <topic-chat-column>
            <topic-message-header
              :topic-name="topicTitle"
              :topic-status="topicStatus"
              :detail-panel-visible="showDetailPanel"
              :is-conversation-panel-collapsed="collapsed"
              :share-disabled="true"
              :delete-disabled="!canDeleteTopic"
              :allow-rename="true"
              :rename-loading="topicRenameLoading"
              @toggle-conversation="toggleCollapse"
              @share="onShareTopic"
              @rename="onTopicRename"
              @ai-rename="onAiRenameTopic"
              @delete="onDeleteTopic"
            />

            <topic-message-list
              ref="messageList"
              :messages="messages"
              :loading="isMessagesLoading"
              :topic-mode="topicMode"
              :topic-id="topicId"
              :project-id="projectId"
              :workspace-id="workspaceId"
              :workspace-key="workspaceKey"
              :source-topic-name="topicTitle"
              :copy-loading-message-id="copyLoadingMessageId"
              :show-loading="showMessageLoading"
              :is-streaming="isStreamActive"
              :topic-status="topicStatus"
              :stream-snapshot="streamSnapshot"
              :has-more-history="hasMoreHistory"
              :loading-more-history="isLoadingMoreHistory"
              @example-click="onExampleClick"
              @copy-topic="onCopyTopic"
              @branch-from="onBranchFrom"
              @suggest-click="onSuggestClick"
              @mention-click="onMessageFileMentionClick"
              @attachment-click="onMessageAttachmentClick"
              @citation-click="onCitationClick"
              @messages-change="onMessagesChange"
              @reedit="onReeditMessage"
              @interrupt-if-needed="onInterruptForUndo"
              @load-more-history="loadMoreTopicMessages"
              @timeout-restart="onLoadingTimeoutRestart"
              @timeout-retry="onLoadingTimeoutRetry"
            />

            <ask-user-options-panel
              v-if="askUserPrompt"
              :ask-id="askUserPrompt.askId"
              :question="askUserPrompt.question"
              :options="askUserPrompt.options"
              :multi="askUserPrompt.multi"
              :ask-index="askUserPrompt.askIndex"
              :ask-total="askUserPrompt.askTotal"
              @submit="onAskUserSubmit"
              @cancel="onAskUserCancel"
            />

            <mcp-elicitation-panel
              v-if="mcpElicitPrompt"
              :prompt="mcpElicitPrompt"
              @done="onMcpElicitDone"
            />

            <mcp-sampling-panel
              v-if="mcpSamplingPrompt"
              :prompt="mcpSamplingPrompt"
              @done="onMcpSamplingDone"
            />

            <topic-composer-bottom
              ref="composer"
              :topic-mode.sync="topicMode"
              :agent-code="agentName"
              :messages-length="messagesLength"
              :project-id="projectId"
              :topic-id="topicId"
              :project-folder="projectFolder"
              :workspace-id="workspaceKey"
              :is-task-running="isTaskRunning"
              :is-sending="isSending"
              :stop-event-loading="stopEventLoading"
              :task-steps="taskSteps"
              @send="onComposerSend"
              @interrupt="onComposerInterrupt"
              @mode-change="onModeChange"
              @mention-click="onComposerMentionClick"
              @mcp-context="onMcpContextConfirm"
            />
          </topic-chat-column>
        </template>

      </topic-assembled-panels>
    </div>
  </app-layout>
</template>

<script>
/**
 * 话题对话页 — 组装版入口
 * 不修改原有 TopicPage / 子组件，通过新布局把零件拼成可用页面
 */
import AppLayout from '@/components/AppLayout'
import ProjectInfoCard from '@/components/ProjectInfoCard'
import TopicSidebar from '@/components/topic/TopicSidebar'
import FileDetailViewer from '@/components/detail/FileDetailViewer'
import ChatFileTree from '@/components/ChatFileTree'
import TopicMessageHeader from '@/components/topic/TopicMessageHeader'
import TopicComposerBottom from '@/components/topic/TopicComposerBottom'
import AskUserOptionsPanel from '@/components/topic/AskUserOptionsPanel'
import McpElicitationPanel from '@/components/topic/McpElicitationPanel'
import McpSamplingPanel from '@/components/topic/McpSamplingPanel'
import TopicMessageList from '@/components/topic/TopicMessageList'
import TopicAssembledPanels from '@/components/topic/assembled/TopicAssembledPanels'
import TopicChatColumn from '@/components/topic/assembled/TopicChatColumn'
import topicPageControllerMixin from '@/mixins/topicPageControllerMixin'

export default {
  name: 'TopicPageAssembled',
  mixins: [topicPageControllerMixin],
  components: {
    AppLayout,
    ProjectInfoCard,
    TopicAssembledPanels,
    TopicChatColumn,
    TopicSidebar,
    ChatFileTree,
    FileDetailViewer,
    TopicMessageHeader,
    TopicComposerBottom,
    AskUserOptionsPanel,
    McpElicitationPanel,
    McpSamplingPanel,
    TopicMessageList,
  },
}
</script>

<style scoped>
.topic-page-assembled {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  height: 100%;
}
.topic-sidebar-shell {
  display: flex;
  flex-direction: column;
  gap: 8px;
  height: 100%;
  min-height: 0;
  padding: 8px;
}
.tab-placeholder-hint {
  margin: 0;
  font-size: 13px;
  color: #9ca3af;
  padding: 16px;
}
</style>
