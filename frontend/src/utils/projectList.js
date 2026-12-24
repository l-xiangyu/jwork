/**
 * 从 conversation store 构建项目切换列表
 */

export function buildProjectOptions(conversations, workspaceKey) {
  const wsKey = workspaceKey || 'default'
  return Object.values(conversations || {})
    .filter((conv) => {
      const extra = conv.extra || {}
      const ws = extra.workspace || 'default'
      return ws === wsKey
    })
    .map((conv) => {
      const extra = conv.extra || {}
      return {
        id: conv.id,
        project_name: extra.title || extra.projectName || '未命名项目',
        is_pinned: !!conv.is_top,
        is_collaboration: !!extra.isCollaboration,
        user_role: extra.user_role || 'owner',
      }
    })
    .sort((a, b) => {
      if (a.is_pinned !== b.is_pinned) return a.is_pinned ? -1 : 1
      return String(a.project_name).localeCompare(String(b.project_name), 'zh-CN')
    })
}
