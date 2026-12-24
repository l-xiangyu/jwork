import { PRESET_FILE_LABELS } from '@/constants/presetFileTypes'

/**
 * 新建文件下拉菜单项（仅保留常用类型）
 */
export function buildFileMenuItems({ onAddFile } = {}) {
  if (!onAddFile) return []

  return [
    { key: 'txt', label: PRESET_FILE_LABELS.txt, type: 'txt' },
    { key: 'md', label: PRESET_FILE_LABELS.md, type: 'md' },
    { key: 'divider-1', divider: true },
    { key: 'html', label: PRESET_FILE_LABELS.html, type: 'html' },
    { key: 'py', label: PRESET_FILE_LABELS.py, type: 'py' },
  ]
}

export function resolveFileMenuAction(item, { onAddFile } = {}) {
  if (!item || item.divider) return
  onAddFile && onAddFile(item.type)
}
