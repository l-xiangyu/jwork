/**
 * 从后端 role 字段解析用户填写的「角色」文案。
 * role 格式：你是{name}，{title}。 或 你是{name}。
 */
export function parseRoleTitle(role, name) {
  if (!role || !name) return ''
  const prefix = `你是${name}，`
  if (role.startsWith(prefix) && role.endsWith('。')) {
    return role.slice(prefix.length, -1)
  }
  return ''
}

/**
 * 是否为系统生成的 role 文案（非用户自定义描述）。
 */
export function isGeneratedRole(role, name) {
  if (!role || !name) return false
  return role === `你是${name}。` || role.startsWith(`你是${name}，`)
}

/**
 * 是否为系统默认描述文案。
 */
export function isDefaultDescription(desc, name) {
  if (!desc || !name) return false
  return desc === `你是一个${name}，请根据用户需求提供帮助。`
}

/**
 * 规范化列表/编辑用的员工表单字段。
 */
export function normalizeEmployeeForForm(item) {
  if (!item) {
    return { name: '', title: '', desc: '', skills: [], version: '1.0.0' }
  }
  const name = item.name || ''
  const title = item.title || parseRoleTitle(item.role, name)
  let desc = item.description || item.desc || ''
  if (desc === item.role && isGeneratedRole(item.role, name)) {
    desc = ''
  }
  if (isDefaultDescription(desc, name)) {
    desc = ''
  }
  return {
    name,
    title,
    desc,
    skills: item.skills || [],
    version: item.version || '1.0.0',
  }
}

/**
 * 规范化「我创建的」列表展示数据。
 */
export function mapCreatedEmployeeItem(item) {
  const name = item.name || ''
  const title = item.title || parseRoleTitle(item.role, name)
  let desc = item.description || item.desc || ''
  if (desc === item.role && isGeneratedRole(item.role, name)) {
    desc = ''
  }
  if (isDefaultDescription(desc, name)) {
    desc = ''
  }
  return {
    id: item.id,
    code: item.agentCode,
    name,
    title,
    role: item.role,
    desc,
    description: desc,
    version: item.version,
    skills: item.skills || [],
    status: item.status,
    publishStatus: item.status,
    publisher: 'custom',
    isCustom: true,
    builtin: false,
  }
}
