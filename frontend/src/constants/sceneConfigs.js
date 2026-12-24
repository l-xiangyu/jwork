/**
 * 场景技能配置静态数据 — 对齐原版 SceneConfigStore + PlaybookItem.config.scenes_config
 * 后续可替换为 SuperMagicApi.getSceneConfig(playbookId) 返回
 */

/** @type {Record<string, import('@/constants/skillPanelTypes').SkillConfig>} */
export const SCENE_SKILL_CONFIGS = {
  'ppt-business': {
    placeholder: '描述你想要生成的 PPT 主题和内容...',
    panels: [
      {
        type: 'guide',
        title: '使用说明',
        expandable: true,
        default_expanded: false,
        guide: {
          items: [
            {
              key: 'describe',
              title: '描述主题',
              description: '在输入框中描述 PPT 的主题、目的和受众',
              icon: '✍️',
            },
            {
              key: 'select_template',
              title: '选择模板',
              description: '从下方模板库中选择一个符合场景的设计风格',
              icon: '📋',
            },
            {
              key: 'generate',
              title: '一键生成',
              description: '点击发送，AI 将自动生成完整 PPT 文件',
              icon: '✨',
            },
          ],
        },
      },
      {
        type: 'field',
        title: '参数设置',
        expandable: true,
        default_expanded: true,
        field: {
          items: [
            {
              data_key: 'language',
              label: '语言',
              current_value: 'zh',
              default_value: 'zh',
              option_view_type: 'capsule',
              options: [
                { value: 'zh', label: '中文' },
                { value: 'en', label: '英文' },
              ],
            },
            {
              data_key: 'slide_count',
              label: '页数',
              current_value: '10',
              default_value: '10',
              option_view_type: 'capsule',
              options: [
                { value: '5', label: '5 页' },
                { value: '10', label: '10 页' },
                { value: '20', label: '20 页' },
              ],
            },
          ],
        },
      },
      {
        type: 'demo',
        title: '选择模板风格',
        expandable: true,
        default_expanded: true,
        demo: {
          view_type: 'grid',
          default_selected_group_key: 'business',
          default_selected_template_key: 'clean_business',
          groups: [
            {
              group_key: 'business',
              group_name: '商务',
              children: [
                {
                  value: 'clean_business',
                  label: '简洁商务',
                  thumbnail_url: '',
                  description: '干净利落的商务风格',
                  sub_text: '推荐',
                  aspect_ratio: 1.778,
                },
                {
                  value: 'annual_report',
                  label: '年度报告',
                  description: '简洁大气的年度汇报模板',
                  aspect_ratio: 1.778,
                },
              ],
            },
            {
              group_key: 'creative',
              group_name: '创意',
              children: [
                {
                  value: 'gradient_modern',
                  label: '渐变现代',
                  description: '充满活力的渐变配色风格',
                  aspect_ratio: 1.778,
                },
              ],
            },
          ],
        },
      },
    ],
  },
  'design-poster': {
    placeholder: '描述你想要设计的海报主题和风格...',
    panels: [
      {
        type: 'field',
        title: '设计参数',
        field: {
          items: [
            {
              data_key: 'style',
              label: '风格',
              current_value: 'realistic',
              default_value: 'realistic',
              option_view_type: 'capsule',
              options: [
                { value: 'realistic', label: '写实' },
                { value: 'cartoon', label: '卡通' },
                { value: 'sketch', label: '素描' },
              ],
            },
            {
              data_key: 'ratio',
              label: '尺寸',
              current_value: '16:9',
              default_value: '16:9',
              option_view_type: 'capsule',
              options: [
                { value: '16:9', label: '横版 16:9' },
                { value: '9:16', label: '竖版 9:16' },
                { value: '1:1', label: '方形 1:1' },
              ],
            },
          ],
        },
      },
      {
        type: 'guide',
        title: '设计指南',
        guide: {
          items: [
            {
              key: 'inspiration',
              title: '提供灵感',
              description: '上传参考图或描述你想要的视觉风格',
              icon: '🎨',
            },
            {
              key: 'content',
              title: '明确内容',
              description: '说明海报上的标题、副标题和关键信息',
              icon: '📝',
            },
          ],
        },
      },
    ],
  },
  'magic-write': {
    placeholder: '描述你想要撰写的文章主题和风格...',
    panels: [
      {
        type: 'field',
        title: '写作设置',
        field: {
          items: [
            {
              data_key: 'tone',
              label: '语气',
              current_value: 'professional',
              default_value: 'professional',
              option_view_type: 'capsule',
              options: [
                { value: 'professional', label: '专业' },
                { value: 'casual', label: '轻松' },
                { value: 'creative', label: '创意' },
              ],
            },
            {
              data_key: 'length',
              label: '篇幅',
              current_value: 'medium',
              default_value: 'medium',
              option_view_type: 'capsule',
              options: [
                { value: 'short', label: '短篇' },
                { value: 'medium', label: '中篇' },
                { value: 'long', label: '长篇' },
              ],
            },
          ],
        },
      },
    ],
  },
}

/** 默认配置 — 无专属配置的场景使用 */
export const DEFAULT_SCENE_CONFIG = {
  placeholder: undefined,
  panels: [
    {
      type: 'guide',
      title: '快速开始',
      guide: {
        items: [
          {
            key: 'describe',
            title: '描述你的目标',
            description: '在输入框中用自然语言描述你希望完成的任务',
            icon: '🎯',
          },
          {
            key: 'send',
            title: '发送消息',
            description: '点击发送，AI 将根据你的描述生成结果',
            icon: '🚀',
          },
        ],
      },
    },
  ],
}
