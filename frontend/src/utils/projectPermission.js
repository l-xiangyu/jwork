/**
 * 项目权限工具 — 对齐原版 utils/permission.ts
 */

export const CollaboratorPermission = {
  OWNER: 'owner',
  MANAGE: 'manage',
  WRITE: 'write',
  READONLY: 'readonly',
}

export function canManageProject(role) {
  return role === CollaboratorPermission.OWNER || role === CollaboratorPermission.MANAGE
}

export function isReadOnlyProject(role) {
  return role === CollaboratorPermission.READONLY
}

export function canShareProject(role) {
  return !isReadOnlyProject(role)
}
