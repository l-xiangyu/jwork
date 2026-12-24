/**
 * 话题删除 — D20 已废弃多话题。
 */

export function canDeleteTopic() {
  return false
}

export async function confirmDeleteTopic(params) {
  const message = params && params.message
  if (message && message.error) {
    message.error('已取消「删除话题」（无话题模型 D20）')
  }
  return false
}

export async function deleteTopicAndNavigate() {
  throw new Error('已取消「删除话题」（无话题模型 D20）')
}
