/**
 * Workspace Vuex Module
 * 1:1 对齐原版 workspaceStore (MobX → Vuex)
 *
 * 原版文件：
 *   docs/magic-master/frontend/magic-web/src/pages/superMagic/stores/core/workspace.ts
 *
 * 核心职责：
 *   - workspace 列表的 CRUD 状态管理
 *   - 当前选中工作区跟踪
 *   - 服务状态轮询（对齐 GlobalServiceStatus 的 2 分钟轮询）
 *
 * 当前阶段：localStorage 持久化（后续对接后端 API 替换）
 */

import { apiFetch } from '@/utils/ajaxResult'

const STORAGE_KEY = 'magic_workspaces'
const DEFAULT_WORKSPACE_NAME = '我的工作区'

// 读取 localStorage 中的工作区数据
function loadFromStorage() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    if (raw) {
      const parsed = JSON.parse(raw)
      if (Array.isArray(parsed) && parsed.length > 0) {
        return parsed
      }
    }
  } catch (e) {
    console.warn('[workspace] Failed to load from localStorage:', e)
  }
  return null
}

// 写入 localStorage
function saveToStorage(workspaces) {
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(workspaces))
  } catch (e) {
    console.warn('[workspace] Failed to save to localStorage:', e)
  }
}

// 生成默认工作区列表
function createDefaultWorkspaces() {
  const now = Date.now()
  return [{
    id: 'ws_default',
    name: DEFAULT_WORKSPACE_NAME,
    is_archived: 0,
    is_pinned: false,
    current_topic_id: '',
    current_project_id: null,
    workspace_status: 'FINISHED',
    project_count: 0,
    workspace_type: 'default',
    created_at: now,
  }]
}

function getInitialState() {
  const stored = loadFromStorage()
  const workspaces = stored || createDefaultWorkspaces()
  // 首次加载时写入 localStorage
  if (!stored) {
    saveToStorage(workspaces)
  }
  return {
    workspaces,
    selectedWorkspaceId: workspaces[0] ? workspaces[0].id : '',
    workspaceListFetchInFlight: 0,

    // 服务状态（对齐 GlobalServiceStatus）
    serviceStatus: {
      isOnline: typeof navigator !== 'undefined' ? navigator.onLine : true,
      isMaintenance: false,
      maintenanceDescription: '',
      isWebSocketConnecting: false,
      appVersion: '1.0.0',
      hasNewVersion: false,
    },

    // 轮询定时器 ID（用于清理）
    _pollTimer: null,
  }
}

export default {
  namespaced: true,

  state: getInitialState(),

  getters: {
    /** 当前选中的工作区对象（对齐 workspaceStore.selectedWorkspace） */
    selectedWorkspace(state) {
      return state.workspaces.find(ws => ws.id === state.selectedWorkspaceId) || null
    },

    /** 工作区名称（兜底显示"未命名工作区"） */
    workspaceName(state, getters) {
      return (getters.selectedWorkspace && getters.selectedWorkspace.name) || '未命名工作区'
    },

    /** 工作区标签文本：如 "助手 / 我的工作区" */
    workspaceLabel(state, getters) {
      return `助手 / ${getters.workspaceName}`
    },

    /** 是否离线（对齐 GlobalServiceStatus 优先级 1） */
    isOffline(state) {
      return !state.serviceStatus.isOnline
    },

    /** 是否服务维护中（对齐 GlobalServiceStatus 优先级 2） */
    isServiceMaintenance(state) {
      return state.serviceStatus.isMaintenance
    },

    /** 是否 WebSocket 连接中（对齐 GlobalServiceStatus 优先级 3） */
    isWsConnecting(state) {
      return state.serviceStatus.isWebSocketConnecting
    },

    /** 整体服务正常 */
    isServiceNormal(state, getters) {
      return !getters.isOffline && !getters.isServiceMaintenance && !getters.isWsConnecting
    },
  },

  mutations: {
    SET_WORKSPACES(state, workspaces) {
      state.workspaces = workspaces
      saveToStorage(workspaces)
    },

    SET_SELECTED_WORKSPACE_ID(state, id) {
      state.selectedWorkspaceId = id
    },

    /** 更新单个工作区字段 */
    UPDATE_WORKSPACE(state, { id, updates }) {
      const idx = state.workspaces.findIndex(ws => ws.id === id)
      if (idx !== -1) {
        state.workspaces.splice(idx, 1, { ...state.workspaces[idx], ...updates })
        saveToStorage(state.workspaces)
      }
    },

    ADD_WORKSPACE(state, workspace) {
      state.workspaces.push(workspace)
      saveToStorage(state.workspaces)
    },

    REMOVE_WORKSPACE(state, id) {
      state.workspaces = state.workspaces.filter(ws => ws.id !== id)
      // 如果删除的是当前选中的，自动切到第一个
      if (state.selectedWorkspaceId === id) {
        state.selectedWorkspaceId = (state.workspaces[0] && state.workspaces[0].id) || ''
      }
      saveToStorage(state.workspaces)
    },

    SET_FETCH_IN_FLIGHT(state, delta) {
      state.workspaceListFetchInFlight += delta
    },

    // ── 服务状态 mutations ──
    SET_ONLINE(state, v) { state.serviceStatus.isOnline = v },
    SET_MAINTENANCE(state, { isMaintenance, description }) {
      state.serviceStatus.isMaintenance = isMaintenance
      state.serviceStatus.maintenanceDescription = description || ''
    },
    SET_WS_CONNECTING(state, v) { state.serviceStatus.isWebSocketConnecting = v },
    SET_APP_VERSION(state, v) { state.serviceStatus.appVersion = v },
    SET_HAS_NEW_VERSION(state, v) { state.serviceStatus.hasNewVersion = v },
    SET_POLL_TIMER(state, timer) { state._pollTimer = timer },
  },

  actions: {
    /**
     * 获取工作区列表（对齐 SuperMagicService.workspace.fetchWorkspaces）
     * 当前从 localStorage 读取，后续替换为后端 API 调用
     */
    fetchWorkspaces({ state, commit }) {
      commit('SET_FETCH_IN_FLIGHT', 1)
      return new Promise((resolve) => {
        // 模拟网络延迟（后续替换为真实 API 调用）
        setTimeout(() => {
          commit('SET_FETCH_IN_FLIGHT', -1)
          resolve(state.workspaces)
        }, 100)
      })
    },

    /**
     * 切换工作区（对齐 SuperMagicService.switchWorkspace）
     */
    switchWorkspace({ commit, dispatch }, workspaceId) {
      commit('SET_SELECTED_WORKSPACE_ID', workspaceId)
    },

    /**
     * 重命名工作区（对齐 useWorkspaceRename）
     * 1. 调用后端 PUT /api/ws/rename 同步文件系统
     * 2. 成功后更新 localStorage
     * @param {Object} param0
     * @param {string} param0.id - 工作区 ID
     * @param {string} param0.name - 新名称（最多 100 字）
     */
    async renameWorkspace({ commit, state }, { id, name }) {
      const trimmed = String(name).trim().slice(0, 100)
      if (!trimmed) return Promise.reject(new Error('名称不能为空'))
      // 获取旧名称，用于后端 API 定位目录
      const oldWs = state.workspaces.find(ws => ws.id === id)
      const oldName = (oldWs && oldWs.name) || ''
      // 若新旧名称相同，仅做本地更新
      if (trimmed === oldName) {
        commit('UPDATE_WORKSPACE', { id, updates: { name: trimmed } })
        return Promise.resolve()
      }
      // 调用后端 API 重命名文件系统目录
      try {
        await apiFetch(`/api/ws/rename?workspace=${encodeURIComponent(oldName)}&name=${encodeURIComponent(trimmed)}`, {
          method: 'PUT',
        })
      } catch (e) {
        // API 失败不影响前端状态更新（文件系统可能不存在该目录）
        console.warn('[workspace] 重命名文件系统失败，仅更新本地:', e)
      }
      commit('UPDATE_WORKSPACE', { id, updates: { name: trimmed } })
      return Promise.resolve()
    },

    /**
     * 删除工作区（对齐 useWorkspaceDelete）
     * 1. 调用后端 DELETE /api/ws/delete 删除文件系统目录
     * 2. 成功后更新 localStorage
     */
    async deleteWorkspace({ state, commit }, id) {
      // 至少保留一个工作区
      if (state.workspaces.length <= 1) {
        return Promise.reject(new Error('不能删除最后一个工作区'))
      }
      const targetWs = state.workspaces.find(ws => ws.id === id)
      const wsName = (targetWs && targetWs.name) || ''
      // 调用后端 API 删除文件系统目录
      try {
        await apiFetch(`/api/ws/delete?workspace=${encodeURIComponent(wsName)}`, {
          method: 'DELETE',
        })
      } catch (e) {
        console.warn('[workspace] 删除文件系统目录失败，仅更新本地:', e)
      }
      commit('REMOVE_WORKSPACE', id)
      return Promise.resolve()
    },

    /**
     * 初始化服务状态监听（对齐 GlobalServiceStatus）
     * - 监听浏览器 online/offline 事件
     * - 每 2 分钟轮询全局配置
     */
    initServiceMonitor({ commit, dispatch }) {
      // 监听网络状态变化
      const handleOnline = () => commit('SET_ONLINE', true)
      const handleOffline = () => commit('SET_ONLINE', false)
      window.addEventListener('online', handleOnline)
      window.addEventListener('offline', handleOffline)

      // 初始轮询（后续对接 GET /api/v1/global/config）
      dispatch('pollGlobalConfig')

      // 每 2 分钟轮询一次（对齐 GlobalServiceStatus 的 useInterval(1000*60*2)）
      const timer = setInterval(() => {
        dispatch('pollGlobalConfig')
      }, 1000 * 60 * 2)
      commit('SET_POLL_TIMER', timer)

      // 返回清理函数
      return () => {
        window.removeEventListener('online', handleOnline)
        window.removeEventListener('offline', handleOffline)
        clearInterval(timer)
      }
    },

    /**
     * 轮询全局配置（对齐 GlobalApi.getGlobalConfig()）
     * 当前为模拟实现，后续替换为真实 API 调用
     */
    pollGlobalConfig({ commit }) {
      // TODO: 后续对接 GET /api/v1/global/config
      // 返回 { is_maintenance, maintenance_description }
      // 当前始终返回正常状态
      commit('SET_MAINTENANCE', { isMaintenance: false, description: '' })
    },

    /** 清理轮询定时器 */
    destroyServiceMonitor({ state }) {
      if (state._pollTimer) {
        clearInterval(state._pollTimer)
      }
    },
  },
}
