const STORAGE_KEY = 'magic/mcp_plugin_tips_ever_added'

export function readMcpPluginTipsEverAdded() {
  try {
    return localStorage.getItem(STORAGE_KEY) === '1'
  } catch (e) {
    return false
  }
}

export function writeMcpPluginTipsEverAdded() {
  try {
    localStorage.setItem(STORAGE_KEY, '1')
  } catch (e) {
    /* ignore quota errors */
  }
}

/**
 * @param {Array<{id?: string, name?: string, icon?: string}>} servers
 * @param {boolean} initialized
 * @returns {{ hasMcp: boolean, hasEverAddedMcp: boolean, shouldShowPluginTips: boolean }}
 */
export function resolvePluginTipsState(servers, initialized, selectedScene) {
  const list = servers || []
  const hasMcp = list.length > 0
  const hasEverAddedMcp = readMcpPluginTipsEverAdded() || hasMcp
  if (hasMcp && !readMcpPluginTipsEverAdded()) writeMcpPluginTipsEverAdded()
  const shouldShowPluginTips = Boolean(
    !selectedScene && initialized && !hasMcp && !hasEverAddedMcp
  )
  return { hasMcp, hasEverAddedMcp, shouldShowPluginTips }
}
