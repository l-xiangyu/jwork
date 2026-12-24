/** AI 助手列表行高 — 对齐原版 Assistant/components/Sider/config.ts */
export const ASSISTANT_ITEM_HEIGHT = 60

/** 搜索防抖 — 对齐原版 useSearchValue debounceWait=500 */
export const ASSISTANT_SEARCH_DEBOUNCE_MS = 500

/** 根据视口高度计算分页大小 — 对齐原版 Sider PAGE_SIZE */
export function calcAssistantPageSize(viewportHeight = window.innerHeight) {
  return Math.max(Math.floor(viewportHeight / ASSISTANT_ITEM_HEIGHT), 1)
}
