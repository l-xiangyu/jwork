import {
  PROJECT_ACTION_MENU_ORDER,
  ProjectActionMenuKey,
} from '@/constants/projectActions'

const LABELS = {
  pin: '置顶项目',
  pinPinned: '取消置顶',
  copyCollaborationLink: '复制协作链接',
  transfer: '转移项目',
  move: '移动项目',
  addCollaborators: '添加协作者',
  cancelWorkspaceShortcut: '取消工作区快捷方式',
  delete: '删除项目',
  rename: '重命名',
}

/**
 * 构建项目卡片「更多操作」菜单项
 * 对齐 README F-4 八项固定列表
 */
export function buildProjectActionMenuItems(project) {
  const isPinned = !!(project && project.is_pinned)
  return PROJECT_ACTION_MENU_ORDER.map((key) => {
    let label = LABELS[key] || key
    if (key === ProjectActionMenuKey.Pin) {
      label = isPinned ? LABELS.pinPinned : LABELS.pin
    }
    return {
      key,
      label,
      danger: key === ProjectActionMenuKey.Delete,
      testId: 'project-action-' + key,
    }
  })
}

export function buildCollaborationLink(projectId) {
  const base = typeof window !== 'undefined' ? window.location.href.split('#')[0] : ''
  return base + '#/project/' + encodeURIComponent(projectId || '')
}
