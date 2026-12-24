/**
 * AI 助手列表数据服务
 * 对齐原版 superMagic/pages/Assistant/components/Sider/index.tsx
 */
import { ChatApi } from '@/api/modules/chat'
import { calcAssistantPageSize } from '@/constants/assistantList'

export function uniqAssistantById(list) {
  const seen = new Set()
  return (list || []).filter((item) => {
    if (!item || !item.id || seen.has(item.id)) return false
    seen.add(item.id)
    return true
  })
}

export function mergeAssistantList(prevList, nextList, reset) {
  return uniqAssistantById(reset ? nextList : [...(prevList || []), ...(nextList || [])])
}

export function calcAssistantHasMore(listLength, total) {
  return listLength < (total || 0)
}

export function getVirtualVisibleRange({
  scrollTop,
  clientHeight,
  itemHeight,
  totalCount,
  buffer = 3,
}) {
  const safeItemHeight = itemHeight > 0 ? itemHeight : 1
  const safeCount = Math.max(totalCount, 0)
  const start = Math.max(0, Math.floor(scrollTop / safeItemHeight) - buffer)
  const visibleCount = Math.ceil(clientHeight / safeItemHeight) + buffer * 2
  const end = Math.min(safeCount, start + visibleCount)
  return { start, end }
}

/**
 * @param {{ getApi?: () => typeof ChatApi }} [options]
 */
export function createAssistantListService(options = {}) {
  const getApi = options.getApi || (() => ChatApi)
  let loading = false
  let abortController = null

  async function loadPage({ page, pageSize, keyword, signal }) {
    const api = getApi()
    if (!api || typeof api.getAssistantAvailableList !== 'function') {
      throw new Error('ChatApi 未初始化')
    }
    return api.getAssistantAvailableList({
      page,
      pageSize,
      keyword,
      signal,
    })
  }

  return {
    isLoading() {
      return loading
    },

    cancel() {
      if (abortController) {
        abortController.abort()
        abortController = null
      }
    },

    /**
     * @param {object} params
     * @param {number} params.page
     * @param {boolean} [params.reset]
     * @param {string} [params.keyword]
     * @param {number} [params.pageSize]
     * @param {{ list: any[], total: number, hasMore: boolean }} [params.state]
     */
    async load({
      page = 1,
      reset = false,
      keyword = '',
      pageSize = calcAssistantPageSize(),
      state = { list: [], total: 0, hasMore: true },
    } = {}) {
      if (loading || (!state.hasMore && !reset)) {
        return null
      }

      loading = true
      if (abortController) abortController.abort()
      abortController = typeof AbortController !== 'undefined' ? new AbortController() : null

      try {
        const res = await loadPage({
          page,
          pageSize,
          keyword,
          signal: abortController ? abortController.signal : undefined,
        })
        const list = mergeAssistantList(state.list, res.list || [], reset)
        const total = res.total || 0
        return {
          currentPage: page,
          total,
          hasMore: calcAssistantHasMore(list.length, total),
          loading: false,
          error: null,
          list,
        }
      } catch (err) {
        if (err && err.name === 'AbortError') return null
        throw err
      } finally {
        loading = false
      }
    },
  }
}

export default createAssistantListService()
