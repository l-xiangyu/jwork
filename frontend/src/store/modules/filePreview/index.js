/**
 * 文件预览 Store
 * 1:1 对齐原版 stores/chatNew/messagePreview/FilePreviewStore.ts
 *
 * 管理聊天区右侧文件预览面板的打开/关闭状态和预览信息
 *
 * FilePreviewInfo 类型 (对齐原版 types/chat/preview.ts):
 * @typedef {Object} FilePreviewInfo
 * @property {string} [src] - 直接文件 URL（消息附件场景，优先使用）
 * @property {string} [message_id] - 关联消息 ID
 * @property {string} [conversation_id] - 关联对话 ID
 * @property {string} [file_id] - 文件 ID（工作区文件树场景）
 * @property {string} [file_name] - 文件名
 * @property {string} [file_extension] - 文件扩展名
 * @property {number} [file_size] - 文件大小
 * @property {number} [file_type] - 文件类型
 */

import ChatFileService from '@/services/chat/file/ChatFileService'

export default {
  namespaced: true,

  state: {
    /**
     * 预览信息
     * 对齐原版 FilePreviewStore.previewInfo
     * @type {FilePreviewInfo|null}
     */
    previewInfo: null,

    /**
     * 预览窗口是否打开
     * 对齐原版 FilePreviewStore.open
     */
    open: false,

    /**
     * 文件 blob 数据（fetch 后缓存）
     */
    fileData: null,

    /**
     * 是否正在加载文件
     */
    loading: false,

    /**
     * 全屏状态
     */
    isFullscreen: false,
  },

  getters: {
    /**
     * 当前预览文件信息
     */
    previewInfo: (state) => state.previewInfo,

    /**
     * 预览是否打开
     */
    open: (state) => state.open,

    /**
     * 文件数据
     */
    fileData: (state) => state.fileData,

    /**
     * 加载中
     */
    loading: (state) => state.loading,

    /**
     * 是否全屏
     */
    isFullscreen: (state) => state.isFullscreen,

    /**
     * 获取缓存的文件信息（对齐原版 ChatFileService.getFileInfoCache）
     * @returns {Object|null}
     */
    cachedFileInfo: (state) => {
      if (!state.previewInfo) return null
      if (state.previewInfo.src) {
        return {
          download_name: state.previewInfo.file_name || '',
          url: state.previewInfo.src,
          file_extension: state.previewInfo.file_extension,
        }
      }
      if (state.previewInfo.file_id) {
        return ChatFileService.getFileInfoCache(state.previewInfo.file_id) || null
      }
      return null
    },
  },

  mutations: {
    /**
     * 设置预览信息并打开面板
     * 对齐原版 FilePreviewStore.openPreview
     * @param {Object} state
     * @param {FilePreviewInfo} info
     */
    SET_PREVIEW_INFO(state, info) {
      if (info) {
        state.previewInfo = { ...info }
      }
      state.open = true
      state.isFullscreen = false
    },

    /**
     * 清除预览信息并关闭面板
     * 对齐原版 FilePreviewStore.clearPreviewInfo
     */
    CLEAR_PREVIEW_INFO(state) {
      state.previewInfo = null
      state.open = false
      state.fileData = null
      state.loading = false
      state.isFullscreen = false
    },

    /**
     * 设置文件数据
     */
    SET_FILE_DATA(state, data) {
      state.fileData = data
    },

    /**
     * 设置加载状态
     */
    SET_LOADING(state, loading) {
      state.loading = loading
    },

    /**
     * 切换全屏
     */
    TOGGLE_FULLSCREEN(state) {
      state.isFullscreen = !state.isFullscreen
    },

    /**
     * 设置全屏状态
     */
    SET_FULLSCREEN(state, val) {
      state.isFullscreen = val
    },
  },

  actions: {
    /**
     * 打开文件预览
     * 对齐原版 FilePreviewStore.openPreview
     * @param {Object} context
     * @param {FilePreviewInfo} info
     */
    openPreview({ commit }, info) {
      commit('SET_PREVIEW_INFO', info)
    },

    /**
     * 清除文件预览
     * 对齐原版 FilePreviewStore.clearPreviewInfo
     */
    clearPreview({ commit }) {
      commit('CLEAR_PREVIEW_INFO')
    },

    /**
     * 加载文件数据（fetch blob）
     * @param {Object} context
     * @param {string} url - 文件 URL
     */
    async loadFileData({ commit }, url) {
      if (!url) return
      commit('SET_LOADING', true)
      try {
        const response = await fetch(url)
        const blob = await response.blob()
        commit('SET_FILE_DATA', blob)
      } catch (e) {
        console.error('[FilePreview] Failed to load file:', e)
        commit('SET_FILE_DATA', null)
      } finally {
        commit('SET_LOADING', false)
      }
    },

    /**
     * 切换全屏
     */
    toggleFullscreen({ commit, state }) {
      commit('SET_FULLSCREEN', !state.isFullscreen)
    },
  },
}
