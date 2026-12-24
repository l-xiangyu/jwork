import { createProjectShare } from '@/api/workspace'
import { ProjectShareType } from '@/constants/projectShare'
import { buildProjectShareUrl, generateSharePassword } from '@/utils/projectShare'

export async function submitFileShare({
  workspace,
  projectFolder,
  shareType,
  password,
  filePaths,
}) {
  let pwd = String(password || '').trim()
  const type = shareType || ProjectShareType.PasswordProtected
  if (type === ProjectShareType.PasswordProtected && !pwd) {
    pwd = generateSharePassword()
  }
  if (type !== ProjectShareType.PasswordProtected) {
    pwd = ''
  }

  const res = await createProjectShare(workspace, projectFolder, {
    shareType: type,
    password: pwd,
    filePaths: filePaths || [],
    shareMode: 'file',
  })

  const code = (res && res.code) || ''
  let shareUrl = (res && res.shareUrl) || ''
  if (!shareUrl || shareUrl.startsWith('/')) {
    shareUrl = buildProjectShareUrl(code)
  }

  return {
    code,
    shareUrl,
    password: type === ProjectShareType.PasswordProtected ? pwd : '',
    shareType: type,
    fileCount: (filePaths || []).length,
    filePaths: filePaths || [],
  }
}
