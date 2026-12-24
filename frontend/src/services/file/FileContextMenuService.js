import { resolveContextMenuActionKey } from '@/utils/fileContextMenuItems'
import { deleteWorkspaceNode, workspaceFileUrl } from '@/services/file/WorkspaceFileApi'

/**
 * 处理文件树右键菜单动作 — 对齐原版 useContextMenu 各 handler
 */
export async function handleFileContextMenuAction(vm, node, payload) {
  const actionKey = resolveContextMenuActionKey(payload.item)
  const key = payload.actionKey || actionKey

  switch (key) {
    case 'open':
      vm.selectFile(node)
      return

    case 'rename':
      vm.startRename(node)
      return

    case 'locateInTree':
      if (typeof vm.exitSearchMode === 'function' && vm.headerMode === 'search') {
        vm.exitSearchMode()
      }
      if (typeof vm.applyLocatePath === 'function') {
        vm.applyLocatePath(node.path)
      }
      return

    case 'moveTo':
      vm.openFileMoveModal([node])
      return

    case 'copyTo':
      vm.openFileCopyModal([node])
      return

    case 'replaceFile':
      vm.$emit('file-replace', node)
      vm.$message.info('请选择要替换的文件')
      return

    case 'addToChat':
      vm.$emit('add-to-chat', node)
      vm.$message.success('已添加到对话引用')
      return

    case 'share':
      vm.openFileShareModal([node])
      return

    case 'selectMultiple':
      vm.enterSelectMode()
      vm.$set(vm.selectedFilePaths, node.path, !node.dir)
      return

    case 'createFolder':
      vm.handleAddFolder(node)
      return

    case 'uploadFile':
      vm.pendingUploadTarget = node
      vm.triggerUpload()
      return

    case 'uploadFolder':
      vm.pendingUploadTarget = node
      vm.triggerUploadFolder()
      return

    case 'importFromOtherProject':
      vm.handleImportFromOtherProject()
      return

    case 'download':
    case 'downloadOriginal':
    case 'downloadFolder':
    case 'downloadImage':
      downloadFile(node)
      vm.$message.success('已开始下载')
      return

    case 'downloadPdfPaginated':
    case 'downloadPdfFullPage':
      vm.$emit('file-export-pdf', { node, mode: key === 'downloadPdfPaginated' ? 'slice' : 'none' })
      vm.$message.info('导出 PDF 将在导出流程中完成')
      return

    case 'downloadPpt':
    case 'downloadPptx':
      vm.$emit('file-export-ppt', { node, format: key === 'downloadPpt' ? 'ppt' : 'pptx' })
      vm.$message.info('导出 PPT 将在导出流程中完成')
      return

    case 'downloadImagePng':
    case 'downloadImageJpeg':
      vm.$emit('file-export-image', { node, format: key === 'downloadImagePng' ? 'png' : 'jpeg' })
      vm.$message.info('导出图片将在导出流程中完成')
      return

    case 'delete':
      await confirmAndDelete(vm, node)
      return

    default:
      if (key.startsWith('createFile:')) {
        const fileType = key.slice('createFile:'.length)
        vm.handleAddFile(fileType, node)
      }
      break
  }
}

function downloadFile(node) {
  if (!node || node.dir || !node.id) return
  const a = document.createElement('a')
  a.href = workspaceFileUrl(node.id, { download: true })
  a.download = node.name || 'download'
  a.style.display = 'none'
  document.body.appendChild(a)
  a.click()
  document.body.removeChild(a)
}

async function confirmAndDelete(vm, node) {
  const isFolder = Boolean(node.dir)
  const title = isFolder ? '删除文件夹' : '删除文件'
  const message = isFolder
    ? `确定删除文件夹「${node.name}」？其中的文件将一并删除。`
    : `确定删除文件「${node.name}」？`

  try {
    if (vm.$confirm) {
      await vm.$confirm(message, title, {
        type: 'warning',
        confirmButtonText: '删除',
        cancelButtonText: '取消',
      })
    }
  } catch {
    return
  }

  try {
    if (!node.id) throw new Error('缺少文件 id')
    await deleteWorkspaceNode(node.id)
    vm.$message.success('已删除')
    if (vm.selectedPath === node.path) {
      vm.selectedPath = ''
    }
    await vm.loadFiles()
    vm.$emit('files-changed')
  } catch (e) {
    vm.$message.error((e && e.message) || '删除失败')
  }
}

/**
 * 批量删除已选文件（多选 / 选择模式）
 * @param {object} vm ChatFileTree 实例
 * @param {Array<{id?: string, path?: string, name?: string, dir?: boolean}>} nodes
 */
export async function confirmAndDeleteBatch(vm, nodes) {
  const files = (nodes || []).filter((n) => n && !n.dir)
  if (!files.length) return

  try {
    if (vm.$confirm) {
      await vm.$confirm(`确定删除已选的 ${files.length} 个文件？`, '删除文件', {
        type: 'warning',
        confirmButtonText: '删除',
        cancelButtonText: '取消',
      })
    }
  } catch {
    return
  }

  let success = 0
  let failed = 0
  let firstError = ''
  for (const node of files) {
    try {
      if (!node.id) throw new Error('缺少文件 id')
      await deleteWorkspaceNode(node.id)
      success += 1
      if (vm.selectedPath === node.path) {
        vm.selectedPath = ''
      }
    } catch (e) {
      failed += 1
      if (!firstError) firstError = (e && e.message) || node.name || '删除失败'
    }
  }

  if (typeof vm.loadFiles === 'function') {
    await vm.loadFiles()
  }
  if (typeof vm.exitSelectMode === 'function') {
    vm.exitSelectMode()
  } else if (typeof vm.clearTransientSelection === 'function') {
    vm.clearTransientSelection()
  }
  vm.$emit('files-changed')

  if (failed === 0) {
    vm.$message.success(`已删除 ${success} 个文件`)
  } else if (success === 0) {
    vm.$message.error(firstError || '删除失败')
  } else {
    vm.$message.warning(`已删除 ${success} 个，失败 ${failed} 个`)
  }
}
