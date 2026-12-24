/** 员工是否已上架、可在对话中使用 */
export function isEmployeePublished(emp) {
  if (!emp) return false
  const status = emp.publishStatus || emp.status
  return status === 'published'
}

/** 内置员工与自定义员工均需已发布才可用 */
export function isEmployeeUsable(emp) {
  if (!emp) return false
  return isEmployeePublished(emp)
}
