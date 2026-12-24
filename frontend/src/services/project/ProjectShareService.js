import { createProjectShare } from '@/api/workspace'
import { ProjectShareType } from '@/constants/projectShare'
import { buildProjectShareUrl, generateSharePassword } from '@/utils/projectShare'

export function normalizeShareForm(form) {
  const shareType = form.shareType || ProjectShareType.PasswordProtected
  let password = String(form.password || '').trim()
  if (shareType === ProjectShareType.PasswordProtected && !password) {
    password = generateSharePassword()
  }
  if (shareType !== ProjectShareType.PasswordProtected) {
    password = ''
  }
  return { shareType, password }
}

export async function submitProjectShare({
  workspace,
  projectFolder,
  projectName,
  shareType,
  password,
}) {
  const normalized = normalizeShareForm({ shareType, password })
  const res = await createProjectShare(workspace, projectFolder, {
    shareType: normalized.shareType,
    password: normalized.password,
  })
  const code = (res && res.code) || ''
  let shareUrl = (res && res.shareUrl) || ''
  if (!shareUrl || shareUrl.startsWith('/')) {
    shareUrl = buildProjectShareUrl(code)
  }
  return {
    code,
    shareUrl,
    password: normalized.shareType === ProjectShareType.PasswordProtected ? normalized.password : '',
    shareType: normalized.shareType,
    projectName: projectName || '未命名项目',
  }
}
