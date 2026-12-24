import { ProjectShareType } from '@/constants/projectShare'

/** 生成 6 位分享密码 — 对齐原版 generateSharePassword */
export function generateSharePassword() {
  const chars = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789'
  let result = ''
  for (let i = 0; i < 6; i++) {
    result += chars.charAt(Math.floor(Math.random() * chars.length))
  }
  return result
}

export function buildProjectShareUrl(code) {
  const base = typeof window !== 'undefined' ? window.location.href.split('#')[0] : ''
  return base + '#/share/project/' + encodeURIComponent(code || '')
}

export function getShareTypeLabel(shareType) {
  switch (shareType) {
    case ProjectShareType.Organization:
      return '组织内分享'
    case ProjectShareType.Public:
      return '公开分享'
    case ProjectShareType.PasswordProtected:
      return '密码保护'
    default:
      return '公开分享'
  }
}

export function buildShareCopyText({ projectName, shareUrl, password, shareType }) {
  const lines = ['项目「' + (projectName || '未命名项目') + '」分享链接：', shareUrl]
  if (shareType === ProjectShareType.PasswordProtected && password) {
    lines.push('访问密码：' + password)
  }
  return lines.join('\n')
}
