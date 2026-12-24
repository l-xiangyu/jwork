const DEFAULT_LOCALE = 'zh_CN'

/**
 * 解析 LocaleText — 对齐原版 useLocaleText
 * @param {import('@/constants/skillPanelTypes').LocaleText|undefined} text
 * @param {string} [locale]
 * @returns {string}
 */
export function resolveLocaleText(text, locale = DEFAULT_LOCALE) {
  if (text == null) return ''
  if (typeof text === 'string') return text
  return text[locale] || text.default || text.zh_CN || Object.values(text).find(v => typeof v === 'string') || ''
}

/**
 * @param {unknown} option
 * @returns {option is import('@/constants/skillPanelTypes').OptionGroup}
 */
export function isOptionGroup(option) {
  return Boolean(option && typeof option === 'object' && 'group_key' in option)
}
