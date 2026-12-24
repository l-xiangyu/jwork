/**
 * 同名文件处理 — 对齐原版 duplicateFileHandler utils
 */

export function getBaseName(fileName) {
  const name = String(fileName || '')
  const dot = name.lastIndexOf('.')
  if (dot <= 0) return { stem: name, ext: '' }
  return { stem: name.slice(0, dot), ext: name.slice(dot) }
}

/** 生成「保留两者」时的唯一文件名 */
export function generateKeepBothName(fileName, existingNames) {
  const set = new Set((existingNames || []).map((n) => String(n).toLowerCase()))
  if (!set.has(String(fileName).toLowerCase())) return fileName

  const { stem, ext } = getBaseName(fileName)
  let index = 1
  let candidate = `${stem} (${index})${ext}`
  while (set.has(candidate.toLowerCase())) {
    index += 1
    candidate = `${stem} (${index})${ext}`
  }
  return candidate
}

/** 从目录条目检测与待处理文件名冲突的项 */
export function findDuplicateNames(fileNames, directoryEntries) {
  const existing = new Set(
    (directoryEntries || []).map((e) => String(e.name || '').toLowerCase()),
  )
  return (fileNames || []).filter((name) => existing.has(String(name).toLowerCase()))
}

export function resolveTargetFileName(fileName, choice, existingNames) {
  if (choice === 'replace') return fileName
  if (choice === 'keepBoth') return generateKeepBothName(fileName, existingNames)
  return null
}
