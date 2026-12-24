/**
 * 聊天面板尺寸计算工具
 * 1:1 对齐原版 pages/chatNew/utils/panelSizeCalculator.ts
 */

// 布局常量
export const LAYOUT_CONSTANTS = {
  MAIN_MIN_WIDTH_WITH_TOPIC: 600,
  MAIN_MIN_WIDTH_WITHOUT_TOPIC: 400,
  FILE_PREVIEW_RATIO: 0.4,
  MAIN_PANEL_RATIO: 0.6,
  WINDOW_MARGIN: 100,
}

// 面板索引枚举
export const PanelIndex = {
  Sider: 0,
  Main: 1,
  FilePreview: 2,
}

// 计算面板尺寸的工具函数
export const calculatePanelSizes = {
  /**
   * 计算主面板最小宽度
   * @param {boolean} hasTopicOpen 话题面板是否打开
   * @returns {number}
   */
  getMainMinWidth(hasTopicOpen) {
    return hasTopicOpen
      ? LAYOUT_CONSTANTS.MAIN_MIN_WIDTH_WITH_TOPIC
      : LAYOUT_CONSTANTS.MAIN_MIN_WIDTH_WITHOUT_TOPIC
  },

  /**
   * 计算两面板布局
   * @param {number} totalWidth 总宽度
   * @param {number} siderWidth 侧边栏宽度
   * @returns {[number, number]}
   */
  getTwoPanelSizes(totalWidth, siderWidth) {
    return [siderWidth, totalWidth - siderWidth]
  },

  /**
   * 计算三面板布局（包含文件预览）
   * @param {number} totalWidth 总宽度
   * @param {number} siderWidth 侧边栏宽度
   * @param {number} filePreviewWidth 文件预览宽度
   * @param {number} mainMinWidth 主面板最小宽度
   * @returns {[number, number, number]}
   */
  getThreePanelSizes(totalWidth, siderWidth, filePreviewWidth, mainMinWidth) {
    const remainingWidth = totalWidth - siderWidth
    const adjustedMainWidth = Math.max(remainingWidth - filePreviewWidth, mainMinWidth)
    const adjustedFilePreviewWidth = totalWidth - siderWidth - adjustedMainWidth
    return [siderWidth, adjustedMainWidth, adjustedFilePreviewWidth]
  },

  /**
   * 计算文件预览打开时的默认布局
   * @param {number} totalWidth 总宽度
   * @param {number} siderWidth 侧边栏宽度
   * @returns {[number, number, number]}
   */
  getFilePreviewOpenSizes(totalWidth, siderWidth) {
    const availableWidth = totalWidth - siderWidth
    const mainWidth = availableWidth * LAYOUT_CONSTANTS.MAIN_PANEL_RATIO
    const filePreviewWidth = availableWidth * LAYOUT_CONSTANTS.FILE_PREVIEW_RATIO
    return [siderWidth, mainWidth, filePreviewWidth]
  },

  /**
   * 处理侧边栏调整时的尺寸重计算
   * @param {(number|undefined)[]} prevSizes 之前的尺寸
   * @param {number[]} newSizes 新尺寸
   * @param {number} totalWidth 总宽度
   * @param {number} mainMinWidth 主面板最小宽度
   * @returns {(number|undefined)[]}
   */
  handleSiderResize(prevSizes, newSizes, totalWidth, mainMinWidth) {
    // 两面板模式
    if (newSizes.length === 2) {
      return newSizes
    }

    // 三面板模式
    if (newSizes.length === 3) {
      const [newSiderWidth, , newFilePreviewWidth] = newSizes
      return calculatePanelSizes.getThreePanelSizes(
        totalWidth,
        newSiderWidth,
        newFilePreviewWidth,
        mainMinWidth,
      )
    }

    return prevSizes
  },
}

export default calculatePanelSizes
