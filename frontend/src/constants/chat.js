/**
 * 对话模块常量
 * 1:1 对齐原版 constants/chat.ts + ChatSubSider/constants.tsx + ChatSubSider/types.ts
 */

/** 消息接收类型 (对齐原版 types/chat/index.ts MessageReceiveType) */
export const MessageReceiveType = Object.freeze({
  User: 1,
  Group: 2,
  Ai: 3,
})

/** 对话状态 (对齐原版 types/chat/conversation.ts ConversationStatus) */
export const ConversationStatus = Object.freeze({
  Normal: 1,
  Hidden: 2,
  Deleted: 3,
})

/** 侧边栏分段切换键 (对齐原版 ChatSubSider/constants.tsx SegmentedKey) */
export const SegmentedKey = Object.freeze({
  Message: 'message',
  AtMe: 'atMe',
  AiBots: 'AiBots',
})

/** 消息分组键 (对齐原版 ChatSubSider/types.ts MessageGroupKey) */
export const MessageGroupKey = Object.freeze({
  Pinned: 'Pinned',
  Single: 'Single',
  Group: 'Group',
})

/** 对话分组键 — 存储层 (对齐原版 constants/chat.ts ConversationGroupKey) */
export const ConversationGroupKey = Object.freeze({
  Top: 'top',
  Group: 'group',
  AI: 'ai',
  Single: 'single',
  User: 'user',
  Other: 'Other',
})

/** 消息类型 (对齐原版 types/chat/conversation_message.ts ConversationMessageType) */
export const ConversationMessageType = Object.freeze({
  Text: 'text',
  RichText: 'rich_text',
  Markdown: 'markdown',
  MagicSearchCard: 'magic_search_card',
  AggregateAISearchCard: 'aggregate_ai_search_card',
  AggregateAISearchCardV2: 'aggregate_ai_search_card_v2',
  Image: 'image',
  Files: 'files',
  Video: 'video',
  Voice: 'voice',
  RecordingSummary: 'recording_summary',
  AiImage: 'ai_image',
  HDImage: 'hd_image',
})

/** 消息发送状态 */
export const MessageSendStatus = Object.freeze({
  Sending: 'sending',
  Sent: 'sent',
  Failed: 'failed',
})

/** 对话 DOM ID 常量 */
export const ChatDomId = Object.freeze({
  ChatContainer: 'chat-container',
  ChatSubSider: 'chat-sub-sider',
  ChatMessageList: 'chat-message-list',
  ChatMessageEditor: 'chat-message-editor',
})
