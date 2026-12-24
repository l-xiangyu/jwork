<template>
  <div class="assistant-sider" data-testid="assistant-sider">
    <div class="assistant-sider__search">
      <input
        v-model="searchValue"
        type="search"
        class="assistant-sider__search-input"
        placeholder="搜索助手"
        data-testid="assistant-search-input"
        @input="onSearchInput"
      />
    </div>

    <div
      v-if="showError"
      class="assistant-sider__error"
      data-testid="assistant-list-error"
    >
      {{ state.error }}
    </div>

    <div
      v-else-if="showInitialLoading"
      class="assistant-sider__initial-loading"
      data-testid="assistant-initial-loading"
    >
      <span class="assistant-sider__spinner assistant-sider__spinner--large" />
    </div>

    <assistant-virtual-list
      v-else-if="state.list.length > 0"
      :items="state.list"
      :item-height="itemHeight"
      @scroll="onListScroll"
    >
      <template #default="{ item }">
        <assistant-list-item
          :agent="item"
          :conversation="getConversation(item)"
          :active="isActive(item)"
          @select="onSelectAgent"
        />
      </template>

      <template #footer>
        <div
          v-if="showLoadingMore"
          class="assistant-sider__loading-more"
          data-testid="assistant-loading-more"
        >
          <span class="assistant-sider__spinner" />
        </div>
        <div
          v-else-if="showNoMore"
          class="assistant-sider__no-more"
          data-testid="assistant-no-more"
        >
          暂无更多数据
        </div>
      </template>
    </assistant-virtual-list>

    <div
      v-else-if="showEmpty"
      class="assistant-sider__empty"
      data-testid="assistant-list-empty"
    >
      <empty-fallback />
      <p class="assistant-sider__empty-text">暂无数据</p>
    </div>
  </div>
</template>

<script>
import { mapState } from 'vuex'
import AssistantVirtualList from '@/components/assistant/AssistantVirtualList.vue'
import AssistantListItem from '@/components/assistant/AssistantListItem.vue'
import EmptyFallback from '@/views/chat/components/ChatSubSider/EmptyFallback.vue'
import {
  ASSISTANT_ITEM_HEIGHT,
  ASSISTANT_SEARCH_DEBOUNCE_MS,
  calcAssistantPageSize,
} from '@/constants/assistantList'
import createAssistantListService from '@/services/assistant/AssistantListService'

export default {
  name: 'AssistantSider',
  components: {
    AssistantVirtualList,
    AssistantListItem,
    EmptyFallback,
  },
  props: {
    selectedAgentId: { type: String, default: '' },
    listService: { type: Object, default: null },
  },
  data() {
    return {
      itemHeight: ASSISTANT_ITEM_HEIGHT,
      searchValue: '',
      debouncedSearchValue: '',
      pageSize: calcAssistantPageSize(),
      state: {
        list: [],
        currentPage: 1,
        total: 0,
        hasMore: true,
        loading: false,
        error: null,
      },
      _searchTimer: null,
      _service: null,
    }
  },
  computed: {
    ...mapState('conversation', ['conversations', 'currentConversation']),
    showInitialLoading() {
      return this.state.loading && this.state.list.length === 0 && !this.state.error
    },
    showError() {
      return !!(this.state.error && this.state.list.length === 0)
    },
    showEmpty() {
      return this.state.list.length === 0 && !this.state.loading && !this.state.error
    },
    showLoadingMore() {
      return this.state.loading && this.state.list.length > 0
    },
    showNoMore() {
      return !this.state.hasMore && this.state.list.length > 0 && !this.state.loading
    },
  },
  created() {
    this._service = this.listService || createAssistantListService()
    this.loadData(1, true)
  },
  beforeDestroy() {
    if (this._searchTimer) window.clearTimeout(this._searchTimer)
    if (this._service && this._service.cancel) this._service.cancel()
  },
  methods: {
    onSearchInput() {
      if (this._searchTimer) window.clearTimeout(this._searchTimer)
      this._searchTimer = window.setTimeout(() => {
        this.debouncedSearchValue = (this.searchValue || '').trim()
        this.resetAndReload()
      }, ASSISTANT_SEARCH_DEBOUNCE_MS)
    },
    resetAndReload() {
      this.state = {
        ...this.state,
        currentPage: 1,
        list: [],
        total: 0,
        hasMore: true,
        error: null,
      }
      this.loadData(1, true)
    },
    async loadData(page = 1, reset = false) {
      if (this.state.loading) return
      this.state = { ...this.state, loading: true, error: null }
      try {
        const result = await this._service.load({
          page,
          reset,
          keyword: this.debouncedSearchValue,
          pageSize: this.pageSize,
          state: this.state,
        })
        if (!result) {
          this.state = { ...this.state, loading: false }
          return
        }
        this.state = result
      } catch (err) {
        this.state = {
          ...this.state,
          loading: false,
          error: (err && err.message) || '加载助手列表失败',
        }
      }
    },
    loadNextPage() {
      if (!this.state.hasMore || this.state.loading) return
      this.loadData(this.state.currentPage + 1, false)
    },
    onListScroll(event) {
      const el = event.target
      if (!el) return
      const { scrollTop, scrollHeight, clientHeight } = el
      if (scrollTop + clientHeight >= scrollHeight - 1) {
        this.loadNextPage()
      }
    },
    getConversation(agent) {
      if (!agent || !agent.conversation_id) return null
      return this.conversations[agent.conversation_id] || null
    },
    isActive(agent) {
      if (!agent) return false
      if (this.selectedAgentId && agent.id === this.selectedAgentId) return true
      const conversation = this.getConversation(agent)
      return !!(conversation && this.currentConversation && conversation.id === this.currentConversation.id)
    },
    onSelectAgent(agent) {
      this.$emit('select-agent', agent)
    },
  },
}
</script>

<style scoped>
.assistant-sider {
  display: flex;
  flex-direction: column;
  width: 100%;
  height: 100%;
  background: #fff;
}

.assistant-sider__search {
  padding: 8px;
  flex-shrink: 0;
}

.assistant-sider__search-input {
  width: 100%;
  height: 32px;
  padding: 0 10px;
  border: 1px solid #e5e5e5;
  border-radius: 6px;
  font-size: 13px;
  outline: none;
  transition: border-color 0.2s ease, box-shadow 0.2s ease;
}

.assistant-sider__search-input:hover,
.assistant-sider__search-input:focus {
  border-color: #315cec;
  box-shadow: 0 0 0 2px rgba(49, 92, 236, 0.08);
}

.assistant-sider__initial-loading {
  flex: 1;
  min-height: 0;
  display: flex;
  align-items: center;
  justify-content: center;
}

.assistant-sider__error {
  flex: 1;
  min-height: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  margin: 0 8px 8px;
  padding: 24px;
  color: #ff4d4f;
  font-size: 14px;
  line-height: 1.5;
  text-align: center;
  background: #fff2f0;
  border: 1px solid #ffccc7;
  border-radius: 6px;
}

.assistant-sider__empty {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  padding: 16px 8px;
}

.assistant-sider__empty-text {
  margin: 0;
  color: #999;
  font-size: 14px;
  font-weight: 400;
  line-height: 20px;
  text-align: center;
}

.assistant-sider__loading-more {
  display: flex;
  justify-content: center;
  padding: 16px;
}

.assistant-sider__no-more {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
  font-size: 14px;
  line-height: 20px;
  color: #999;
  opacity: 0.6;
}

.assistant-sider__spinner {
  width: 16px;
  height: 16px;
  border: 2px solid #e5e5e5;
  border-top-color: #315cec;
  border-radius: 50%;
  animation: assistant-spin 0.8s linear infinite;
}

.assistant-sider__spinner--large {
  width: 24px;
  height: 24px;
  border-width: 3px;
}

@keyframes assistant-spin {
  to { transform: rotate(360deg); }
}
</style>
