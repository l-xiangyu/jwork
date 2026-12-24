/**
 * 话题状态同步 — 已取消 multi-topic / super-agent topics status API
 * 保留空实现，避免对话页调用链断裂。
 */

/**
 * @param {{ store: import('vuex').Store, topicId: string }} params
 */
export async function syncTopicStatusPatch({ store, topicId }) {
  if (!topicId || !store) return
  // no-op：后端无 /api/v1/super-agent/topics/status
}
