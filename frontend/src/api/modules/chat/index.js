/**
 * ChatAPI 模块导出
 * 1:1 对齐原版 apis/modules/chat/index.ts
 */
export { generateChatApi, EventType, ControlEventMessageType, IntermediateMessageType } from './chat'

// ChatApi 实例占位符 — 由 generateChatApi(http, socket) 创建后赋值
// 其他模块通过 `import { ChatApi } from '@/api/modules/chat'` 引用
export let ChatApi = null
export function setChatApi(instance) {
  ChatApi = instance
}
