/** @typedef {string|Record<string, string>} LocaleText */

/** @typedef {'guide'|'field'|'demo'} SkillPanelType */

/** @typedef {'grid'|'waterfall'|'text_list'|'capsule'|'dropdown'} OptionViewType */

/**
 * @typedef {Object} OptionItem
 * @property {string} value
 * @property {LocaleText} [label]
 * @property {string} [thumbnail_url]
 * @property {LocaleText} [description]
 * @property {LocaleText} [sub_text]
 * @property {number} [aspect_ratio]
 */

/**
 * @typedef {Object} OptionGroup
 * @property {string} group_key
 * @property {LocaleText} group_name
 * @property {string} [group_icon]
 * @property {OptionItem[]} [children]
 */

/**
 * @typedef {Object} FieldItem
 * @property {string} data_key
 * @property {LocaleText} label
 * @property {string} current_value
 * @property {string} [default_value]
 * @property {OptionViewType} [option_view_type]
 * @property {(OptionGroup|OptionItem)[]} options
 */

/**
 * @typedef {Object} GuideItem
 * @property {string} key
 * @property {LocaleText} title
 * @property {LocaleText} description
 * @property {string} icon
 */

export const SkillPanelType = {
  GUIDE: 'guide',
  FIELD: 'field',
  DEMO: 'demo',
}

export const OptionViewType = {
  GRID: 'grid',
  WATERFALL: 'waterfall',
  TEXT_LIST: 'text_list',
  CAPSULE: 'capsule',
  DROPDOWN: 'dropdown',
}

/** 首页配置面板最小高度 — 对齐原版 SCENE_PANEL_MIN_HEIGHT.HomePage */
export const SCENE_PANEL_MIN_HEIGHT_HOME = 204
