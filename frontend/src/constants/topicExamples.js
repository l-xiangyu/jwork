/**
 * 话题示例数据 — 对齐原版 CDN cases/new_task_example.json 结构（静态占位）
 * @typedef {{ id: number, title: { zh_CN: string }, content: { zh_CN: string|object } }} TopicExampleItem
 */

/** @type {Record<string, TopicExampleItem[]>} */
export const TOPIC_EXAMPLES = {
  magic: [
    { id: 0, title: { zh_CN: '帮我写一份产品发布会的演讲稿' }, content: { zh_CN: '帮我写一份产品发布会的演讲稿，面向科技媒体，语气专业但易懂。' } },
    { id: 1, title: { zh_CN: '整理本周工作周报' }, content: { zh_CN: '根据我本周完成的需求开发、Bug 修复和会议记录，整理一份工作周报。' } },
    { id: 2, title: { zh_CN: '分析这份数据并给出建议' }, content: { zh_CN: '分析附件中的销售数据，找出增长趋势并给出下月运营建议。' } },
    { id: 3, title: { zh_CN: '制定旅行计划' }, content: { zh_CN: '帮我制定一份 5 天 4 晚的京都旅行计划，包含景点、美食和交通。' } },
    { id: 4, title: { zh_CN: '撰写创意营销口号' }, content: { zh_CN: '为一款 AI 办公助手产品撰写 5 条创意营销口号。' } },
  ],
  'data-analyst': [
    { id: 0, title: { zh_CN: '清洗并分析销售数据' }, content: { zh_CN: '清洗附件 Excel 中的销售数据，生成可视化分析报告。' } },
    { id: 1, title: { zh_CN: '用户留存趋势分析' }, content: { zh_CN: '分析近 3 个月用户留存数据，找出流失关键节点。' } },
    { id: 2, title: { zh_CN: '竞品数据对比' }, content: { zh_CN: '对比我们和主要竞品的核心指标，输出对比表格。' } },
  ],
  design: [
    { id: 0, title: { zh_CN: '设计一张活动海报' }, content: { zh_CN: '为双十二促销活动设计一张电商海报，风格年轻活泼。' } },
    { id: 1, title: { zh_CN: '品牌 VI 色彩方案' }, content: { zh_CN: '为一家咖啡品牌设计 VI 主色和辅助色方案。' } },
    { id: 2, title: { zh_CN: '社交媒体配图' }, content: { zh_CN: '为新品发布制作一组社交媒体配图。' } },
  ],
  slider: [
    { id: 0, title: { zh_CN: '制作季度汇报 PPT' }, content: { zh_CN: '根据附件数据制作 Q4 季度业务汇报 PPT，约 15 页。' } },
    { id: 1, title: { zh_CN: '产品路演幻灯片' }, content: { zh_CN: '为 AI 产品路演制作幻灯片，突出核心功能与商业模式。' } },
    { id: 2, title: { zh_CN: '教学课件制作' }, content: { zh_CN: '制作一份 Python 入门教学课件，适合零基础学员。' } },
  ],
}

/** 建议卡片配色 — 对齐原版 TopicExampleCards CARD_THEMES */
export const TOPIC_EXAMPLE_CARD_THEMES = [
  { bg: '#fff7ed', hover: '#ffedd5', arrow: '#f97316' },
  { bg: '#eff6ff', hover: '#dbeafe', arrow: '#3b82f6' },
  { bg: '#f0fdf4', hover: '#dcfce7', arrow: '#22c55e' },
  { bg: '#faf5ff', hover: '#f3e8ff', arrow: '#a855f7' },
  { bg: '#fdf2f8', hover: '#fce7f3', arrow: '#ec4899' },
]
