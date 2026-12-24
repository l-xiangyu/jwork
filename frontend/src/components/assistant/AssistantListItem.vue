<template>
  <button
    type="button"
    class="assistant-list-item"
    :class="{ 'is-active': active }"
    data-testid="assistant-list-item"
    @click="$emit('select', agent)"
  >
    <div class="assistant-list-item__avatar">
      <img v-if="agent.agent_avatar" :src="agent.agent_avatar" :alt="displayName" />
      <span v-else class="assistant-list-item__avatar-fallback">{{ avatarFallback }}</span>
    </div>
    <div class="assistant-list-item__body">
      <div class="assistant-list-item__top">
        <span class="assistant-list-item__name" :title="displayName">{{ displayName }}</span>
        <span v-if="timeText" class="assistant-list-item__time">{{ timeText }}</span>
      </div>
      <last-message-render
        v-if="lastMessage"
        :message="lastMessage"
        class="assistant-list-item__desc"
      />
      <span v-else-if="description" class="assistant-list-item__desc assistant-list-item__desc--plain">
        {{ description }}
      </span>
    </div>
  </button>
</template>

<script>
import LastMessageRender from '@/views/chat/components/ChatSubSider/LastMessageRender.vue'
import { formatRelativeTime } from '@/utils/chat'

export default {
  name: 'AssistantListItem',
  components: { LastMessageRender },
  props: {
    agent: { type: Object, required: true },
    conversation: { type: Object, default: null },
    active: { type: Boolean, default: false },
  },
  computed: {
    displayName() {
      return (this.agent && (this.agent.agent_name || this.agent.robot_name)) || '未命名助手'
    },
    description() {
      return (this.agent && (this.agent.agent_description || this.agent.robot_description)) || ''
    },
    lastMessage() {
      return this.conversation && this.conversation.last_receive_message
    },
    timeText() {
      const timestamp = this.conversation && this.conversation.last_receive_message_time
      return timestamp ? formatRelativeTime(timestamp) : ''
    },
    avatarFallback() {
      return this.displayName.slice(0, 1).toUpperCase()
    },
  },
}
</script>

<style scoped>
.assistant-list-item {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  height: 60px;
  padding: 10px;
  margin: 0 0 2px;
  border: none;
  border-radius: 6px;
  background: transparent;
  cursor: pointer;
  text-align: left;
  transition: background-color 0.15s ease;
}

.assistant-list-item:hover {
  background: rgba(0, 0, 0, 0.04);
}

.assistant-list-item.is-active,
.assistant-list-item.is-active:hover {
  background: rgba(49, 92, 236, 0.08);
}

.assistant-list-item__avatar {
  width: 32px;
  height: 32px;
  border-radius: 50%;
  overflow: hidden;
  flex-shrink: 0;
  background: linear-gradient(135deg, #315cec, #1e40af);
  display: flex;
  align-items: center;
  justify-content: center;
}

.assistant-list-item__avatar img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.assistant-list-item__avatar-fallback {
  color: #fff;
  font-size: 14px;
  font-weight: 500;
}

.assistant-list-item__body {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.assistant-list-item__top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 4px;
  min-width: 0;
}

.assistant-list-item__name {
  flex: 1;
  min-width: 0;
  font-size: 14px;
  font-weight: 600;
  line-height: 20px;
  color: rgba(0, 0, 0, 0.85);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.assistant-list-item__time {
  flex-shrink: 0;
  font-size: 12px;
  line-height: 16px;
  color: rgba(0, 0, 0, 0.35);
  white-space: nowrap;
}

.assistant-list-item__desc {
  max-height: 18px;
  font-size: 12px;
  line-height: 16px;
  color: #999;
}

.assistant-list-item__desc--plain {
  display: block;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
</style>
