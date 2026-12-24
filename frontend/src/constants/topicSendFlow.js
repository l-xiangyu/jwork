/** 发送后滚动延迟 — 对齐 README 3.3 发送消息第 2 步 */
export const SEND_SCROLL_DELAY_MS = 200

/** 任务完成后自动消费下一条队列消息的延迟 — 对齐原版 useMessageQueue */
export const TASK_COMPLETE_QUEUE_DELAY_MS = 500

/** 工作区/项目状态延迟刷新 */
export const PROJECT_REFRESH_DELAY_MS = 800

export const TOPIC_STATUS = {
  WAITING: 'waiting',
  RUNNING: 'running',
  PROCESSING: 'processing',
  FINISHED: 'finished',
  SUSPENDED: 'suspended',
  ERROR: 'error',
}

/** 中断按钮防抖 — 对齐原版 SUPER_MAGIC_INTERRUPT_DEBOUNCE_MS */
export const TOPIC_INTERRUPT_DEBOUNCE_MS = 3000
