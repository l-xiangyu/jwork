/**
 * 聊天模块常量
 * 1:1 对齐原版 pages/chatNew/constants.ts + interfaceStore 默认值
 */
export const LAYOUT_CHAT = {
  /** 聊天侧边栏默认宽度 */
  SIDER_DEFAULT_WIDTH: 240,
  /** 聊天侧边栏最小宽度 */
  SIDER_MIN_WIDTH: 200,
  /** 聊天侧边栏最大宽度 */
  SIDER_MAX_WIDTH: 300,
  /** 聊天输入框默认高度 */
  INPUT_DEFAULT_HEIGHT: 240,
  /** 聊天输入框最小高度 */
  INPUT_MIN_HEIGHT: 200,
  /** Header 高度（固定） */
  HEADER_HEIGHT: 60,
  /** 话题/Topic 面板宽度 */
  EXTRA_PANEL_WIDTH: 240,
}

/** localStorage key for chat panel sizes */
export const CHAT_PANEL_SIZE_KEY = 'magic_chat_panel_v1'
