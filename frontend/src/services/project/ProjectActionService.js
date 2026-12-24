import { ProjectActionMenuKey } from '@/constants/projectActions'
import { buildCollaborationLink } from '@/utils/projectActionMenu'

function notify(vm, type, message) {
  if (vm.$message && vm.$message[type]) {
    vm.$message[type](message)
    return
  }
  if (type === 'success') {
    console.info(message)
  } else {
    console.warn(message)
  }
}

export async function copyCollaborationLink(vm, projectId) {
  const link = buildCollaborationLink(projectId)
  if (navigator.clipboard && navigator.clipboard.writeText) {
    await navigator.clipboard.writeText(link)
  } else {
    const input = document.createElement('textarea')
    input.value = link
    document.body.appendChild(input)
    input.select()
    document.execCommand('copy')
    document.body.removeChild(input)
  }
  notify(vm, 'success', '协作链接已复制')
}

export function toggleProjectPin(store, projectId, isPinned) {
  return store.dispatch('conversation/updateTopStatus', {
    conversationId: projectId,
    isTop: isPinned ? 0 : 1,
  })
}

export function confirmDeleteProject(vm, projectName) {
  const title = projectName || '未命名项目'
  if (vm.$confirm) {
    return vm.$confirm('确定删除项目「' + title + '」？删除后无法恢复。', '删除项目', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
    })
  }
  return Promise.resolve(window.confirm('确定删除项目「' + title + '」？'))
}

export async function deleteProject(vm, store, router, projectId) {
  await store.dispatch('conversation/removeConversation', projectId)
  notify(vm, 'success', '项目已删除')
  if (router) {
    router.push('/').catch(() => {})
  }
}

/**
 * 处理项目更多操作菜单点击
 */
export async function handleProjectAction(vm, { store, router, projectId, projectName, isPinned, key }) {
  switch (key) {
    case ProjectActionMenuKey.Pin:
      await toggleProjectPin(store, projectId, isPinned)
      notify(vm, 'success', isPinned ? '已取消置顶' : '项目已置顶')
      return { handled: true }

    case ProjectActionMenuKey.CopyCollaborationLink:
      await copyCollaborationLink(vm, projectId)
      return { handled: true }

    case ProjectActionMenuKey.Delete: {
      try {
        await confirmDeleteProject(vm, projectName)
      } catch (e) {
        return { handled: true, cancelled: true }
      }
      await deleteProject(vm, store, router, projectId)
      return { handled: true }
    }

    case ProjectActionMenuKey.Rename:
      return { handled: true, startRename: true }

    case ProjectActionMenuKey.Transfer:
      notify(vm, 'info', '转移项目功能将在后续任务实现')
      return { handled: true }

    case ProjectActionMenuKey.Move:
      notify(vm, 'info', '移动项目功能将在后续任务实现')
      return { handled: true }

    case ProjectActionMenuKey.AddCollaborators:
      notify(vm, 'info', '添加协作者功能将在后续任务实现')
      return { handled: true }

    case ProjectActionMenuKey.CancelWorkspaceShortcut:
      notify(vm, 'success', '已取消工作区快捷方式')
      return { handled: true }

    default:
      return { handled: false }
  }
}

export { renameProject } from '@/services/project/ProjectRenameService'
