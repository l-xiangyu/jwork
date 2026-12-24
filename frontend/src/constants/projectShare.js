/** 分享类型 — 对齐原版 ShareType */
export const ProjectShareType = {
  Organization: 2,
  Public: 4,
  PasswordProtected: 5,
}

export const PROJECT_SHARE_TYPE_OPTIONS = [
  { value: ProjectShareType.PasswordProtected, label: '密码保护' },
  { value: ProjectShareType.Public, label: '公开分享' },
  { value: ProjectShareType.Organization, label: '组织内分享' },
]
