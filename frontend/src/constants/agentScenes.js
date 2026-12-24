/**
 * 各 AI 员工的场景（playbook）列表
 * 1:1 对齐原版 ModeItem.mode.playbooks / SceneItem
 * 数据来源：原版 crew list API 返回的 playbooks 字段；当前无后端 API，使用静态配置占位
 */

/** @typedef {{ id: string, name: string, desc: string, icon: string, theme_color: string|null }} SceneItem */

/** @type {Record<string, SceneItem[]>} */
export const AGENT_SCENES = {
  magic: [
    { id: 'magic-write', name: '写文章', desc: '撰写各类文档与文章', icon: '✍️', theme_color: '#7c5cfc' },
    { id: 'magic-research', name: '调研报告', desc: '信息检索与深度分析', icon: '🔍', theme_color: '#6366f1' },
    { id: 'magic-web', name: '网页制作', desc: '创建网页与交互页面', icon: '🌐', theme_color: '#3b82f6' },
    { id: 'magic-data', name: '数据处理', desc: '清洗、分析表格数据', icon: '📊', theme_color: '#10b981' },
  ],
  'data-analyst': [
    { id: 'data-clean', name: '数据清洗', desc: '整理与清洗原始数据', icon: '🧹', theme_color: '#10b981' },
    { id: 'data-viz', name: '可视化报告', desc: '生成图表与分析报告', icon: '📈', theme_color: '#059669' },
    { id: 'data-trend', name: '趋势分析', desc: '发现数据规律与趋势', icon: '📉', theme_color: '#14b8a6' },
  ],
  design: [
    { id: 'design-poster', name: '海报设计', desc: '营销海报与宣传物料', icon: '🎨', theme_color: '#8b5cf6' },
    { id: 'design-brand', name: '品牌设计', desc: '品牌视觉与 VI 设计', icon: '💎', theme_color: '#a855f7' },
    { id: 'design-edit', name: '图片编辑', desc: '换背景、调色、风格转换', icon: '🖼️', theme_color: '#7c3aed' },
    { id: 'design-social', name: '社交媒体', desc: '社媒配图与封面', icon: '📱', theme_color: '#9333ea' },
  ],
  slider: [
    { id: 'ppt-business', name: '商务汇报', desc: '商业演示与汇报 PPT', icon: '💼', theme_color: '#f59e0b' },
    { id: 'ppt-teach', name: '教学课件', desc: '教育培训类幻灯片', icon: '📚', theme_color: '#d97706' },
    { id: 'ppt-product', name: '产品发布', desc: '产品路演与发布会', icon: '🚀', theme_color: '#f97316' },
    { id: 'ppt-annual', name: '年度总结', desc: '年终汇报与总结', icon: '📋', theme_color: '#ea580c' },
  ],
}

/**
 * @param {string} agentCode
 * @returns {SceneItem[]}
 */
export function getScenesForAgent(agentCode) {
  return AGENT_SCENES[agentCode] || []
}
