/**
 * 编辑器是否可输入 — 任务运行中允许继续输入（排队下一条）
 * @param {{ disabled?: boolean, isSending?: boolean, isTaskRunning?: boolean }} opts
 */
export function isEditorEditable({ disabled = false, isSending = false, isTaskRunning = false } = {}) {
  return !disabled && (!isSending || isTaskRunning)
}
