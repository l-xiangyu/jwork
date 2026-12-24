/**
 * 话题切换辅助 — 仅保留阅读进度 flush（已取消多话题历史切换）
 */
import { createTopicReadProgressService } from '@/services/chat/topicReadProgressService'

/**
 * 话题 ID 变化时 flush 上一个话题的阅读进度
 */
export async function flushPreviousTopicReadProgress({
  previousTopicId,
  store,
  reason = 'switch-topic',
}) {
  if (!previousTopicId || !store) return
  const readProgressService = createTopicReadProgressService(store)
  await readProgressService.flushTopicReadProgress({
    topicId: previousTopicId,
    reason,
  })
}
