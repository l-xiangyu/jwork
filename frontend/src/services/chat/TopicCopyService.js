/**
 * 话题复制 — D20 已废弃多话题；保留导出以免旧 UI 立刻炸，调用即失败。
 */
export async function copyTopicFromAssistantMessage() {
  throw new Error('已取消「复制话题」（无话题模型 D20）')
}
