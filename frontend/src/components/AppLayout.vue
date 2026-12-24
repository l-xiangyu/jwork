<template>
  <div class="app-layout">
    <aside class="sidebar" :class="{ collapsed: sidebarCollapsed }">
      <div class="brand" @click="onGoChatHome">
        <img src="/logo.png" class="brand-icon" alt="JAI">
        <span class="brand-name" v-show="!sidebarCollapsed">JAI</span>
      </div>

      <nav class="nav-menu">
        <template v-for="item in navItems">
          <div v-if="item.id === 'home'" :key="item.id" class="nav-home-wrap">
            <div class="nav-home-row" :class="{ active: activeNav === 'home' }">
              <button
                type="button"
                class="nav-item nav-item-main"
                :class="{ active: activeNav === 'home' }"
                @click="onGoChatHome"
                :title="sidebarCollapsed ? item.label : ''"
              >
                <span class="nav-icon" v-html="item.icon"></span>
                <span class="nav-label" v-show="!sidebarCollapsed">{{ item.label }}</span>
              </button>
              <button
                ref="historyExpandBtn"
                v-show="!sidebarCollapsed"
                type="button"
                class="nav-expand-btn"
                :class="{ open: chatHistoryOpen }"
                title="对话历史"
                @click.stop="$emit('toggle-chat-history')"
              >
                <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 18l6-6-6-6"/></svg>
              </button>
            </div>
          </div>
          <button
            v-else
            :key="item.id"
            class="nav-item"
            :class="{ active: activeNav === item.id }"
            @click="$emit('nav-change', item.id)"
            :title="sidebarCollapsed ? item.label : ''"
          >
            <span class="nav-icon" v-html="item.icon"></span>
            <span class="nav-label" v-show="!sidebarCollapsed">{{ item.label }}</span>
          </button>
        </template>
      </nav>

      <div class="sidebar-footer">
        <user-account-menu :collapsed="sidebarCollapsed" @nav-change="$emit('nav-change', $event)" />
      </div>

      <button class="collapse-btn" @click="sidebarCollapsed = !sidebarCollapsed" :title="sidebarCollapsed ? '展开' : '收起'">
        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2">
          <path v-if="!sidebarCollapsed" d="M17 8l-4 4 4 4M7 6v12"/>
          <path v-else d="M7 8l4 4-4 4M17 6v12"/>
        </svg>
      </button>
    </aside>

    <!-- 对话历史悬浮面板（右侧气泡式） -->
    <transition name="history-fade">
      <div
        v-if="chatHistoryOpen && !sidebarCollapsed && !suppressChatHistory"
        ref="chatHistoryFloat"
        class="chat-history-float"
        data-testid="chat-history-float"
      >
        <div class="history-float-header">
          <span>对话历史</span>
          <button class="history-float-close" @click="$emit('toggle-chat-history')">
            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 6L6 18M6 6l12 12"/></svg>
          </button>
        </div>
        <button type="button" class="history-new" data-testid="chat-history-new-btn" @click="onNewConversation">
          <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 5v14M5 12h14"/></svg>
          + 新对话
        </button>
        <div class="history-search-wrap">
          <input
            v-model="historySearchInput"
            type="search"
            class="history-search-input"
            placeholder="搜索对话标题"
            data-testid="chat-history-search"
            @input="onHistorySearchInput"
          >
        </div>
        <div class="history-body">
          <div v-if="showHistoryInitialLoading" class="history-loading" data-testid="chat-history-loading">
            加载中…
          </div>
          <chat-history-empty-state v-else-if="!historyList.length" />
          <div
            v-else
            class="history-float-list"
            data-testid="chat-history-list"
            @scroll="onHistoryListScroll"
          >
            <div
              v-for="conv in historyList"
              :key="conv.id"
              class="history-item-wrap"
              :class="{ active: activeConversation === conv.id }"
            >
              <button
                type="button"
                class="history-item"
                @click="$emit('select-conversation', conv.id)"
              >
                <span class="history-name">{{ conv.title || '未命名对话' }}</span>
                <span v-if="conv.timeLabel" class="history-time">{{ conv.timeLabel }}</span>
              </button>
              <button
                type="button"
                class="history-item-delete"
                title="删除对话"
                @click.stop="onDeleteHistoryItem(conv.id)"
              >
                <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
              </button>
            </div>
            <div v-if="historyLoadingMore" class="history-load-more" data-testid="chat-history-loading-more">
              加载更多…
            </div>
            <div v-else-if="!historyHasMore && historyList.length" class="history-load-more history-load-more--done">
              没有更多了
            </div>
          </div>
        </div>
      </div>
    </transition>

    <main class="main-area">
      <div class="main-container">
        <slot />
      </div>
    </main>
  </div>
</template>

<script>
import ChatHistoryEmptyState from '@/components/ChatHistoryEmptyState'
import UserAccountMenu from '@/components/UserAccountMenu'
import {
  loadSidebarConversationsPage,
  SIDEBAR_HISTORY_PAGE_SIZE,
  SIDEBAR_HISTORY_SEARCH_DEBOUNCE_MS,
} from '@/services/chat/sidebarChatHistoryService'

export default {
  name: 'AppLayout',
  components: {
    ChatHistoryEmptyState,
    UserAccountMenu,
  },
  props: {
    activeNav: { type: String, default: 'home' },
    statusText: { type: String, default: '运行中' },
    statusType: { type: String, default: 'success' },
    /** @deprecated 浮层已自管分页列表；保留以免父组件传参报错 */
    conversations: { type: Array, default: () => [] },
    activeConversation: { type: String, default: '' },
    chatHistoryOpen: { type: Boolean, default: false },
    /** @deprecated 浮层自管 loading */
    chatHistoryLoading: { type: Boolean, default: false },
    /** 进入对话后隐藏「对话历史」浮层（已有 ChatSubSider 列表） */
    suppressChatHistory: { type: Boolean, default: false },
  },
  data() {
    return {
      sidebarCollapsed: false,
      historyList: [],
      historyPageNum: 1,
      historyTotal: 0,
      historyHasMore: true,
      historyLoading: false,
      historyLoadingMore: false,
      historySearchInput: '',
      historySearchName: '',
      historySearchTimer: null,
      historyLoadSeq: 0,
    }
  },
  computed: {
    navItems() {
      return [
        { id: 'home', label: '对话', icon: '<svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/></svg>' },
        { id: 'market', label: '员工', icon: '<svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M16 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="8.5" cy="7" r="4"/><path d="M20 8v6M23 11h-6"/></svg>' },
        { id: 'skills', label: '技能', icon: '<svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M22 10v6M2 10l10-5 10 5-10 5z"/><path d="M6 12v5c3 3 9 3 12 0v-5"/></svg>' },
        { id: 'mcp', label: 'MCP', icon: '<svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="2" y="2" width="8" height="8" rx="2"/><rect x="14" y="2" width="8" height="8" rx="2"/><rect x="2" y="14" width="8" height="8" rx="2"/><rect x="14" y="14" width="8" height="8" rx="2"/></svg>' },
        { id: 'users', label: '用户', icon: '<svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>' },
        { id: 'recycle', label: '回收站', icon: '<svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>' },
      ]
    },
    statusClass() {
      return 'status-' + this.statusType
    },
    showHistoryPanel() {
      return this.chatHistoryOpen && !this.sidebarCollapsed && !this.suppressChatHistory
    },
    showHistoryInitialLoading() {
      return this.historyLoading && this.historyList.length === 0
    },
  },
  watch: {
    showHistoryPanel(open) {
      if (open) {
        this.resetAndLoadHistory()
      } else {
        this.clearHistorySearchTimer()
      }
    },
  },
  mounted() {
    document.addEventListener('mousedown', this.onDocumentMouseDown, true)
  },
  beforeDestroy() {
    document.removeEventListener('mousedown', this.onDocumentMouseDown, true)
    this.clearHistorySearchTimer()
  },
  methods: {
    onGoChatHome() {
      this.$emit('go-chat-home')
      this.$emit('nav-change', 'home')
    },
    onNewConversation() {
      this.$emit('new-conversation')
      this.onGoChatHome()
    },
    clearHistorySearchTimer() {
      if (this.historySearchTimer) {
        window.clearTimeout(this.historySearchTimer)
        this.historySearchTimer = null
      }
    },
    onHistorySearchInput() {
      this.clearHistorySearchTimer()
      this.historySearchTimer = window.setTimeout(() => {
        this.historySearchName = (this.historySearchInput || '').trim()
        this.resetAndLoadHistory()
      }, SIDEBAR_HISTORY_SEARCH_DEBOUNCE_MS)
    },
    resetAndLoadHistory() {
      this.historyList = []
      this.historyPageNum = 1
      this.historyTotal = 0
      this.historyHasMore = true
      this.historyLoadingMore = false
      return this.loadHistoryPage(1, true)
    },
    async loadHistoryPage(pageNum, reset) {
      if (reset) {
        this.historyLoading = true
        this.historyLoadingMore = false
      } else {
        if (this.historyLoading || this.historyLoadingMore || !this.historyHasMore) return
        this.historyLoadingMore = true
      }
      const seq = ++this.historyLoadSeq
      try {
        const result = await loadSidebarConversationsPage({
          name: this.historySearchName,
          pageNum,
          pageSize: SIDEBAR_HISTORY_PAGE_SIZE,
        })
        if (seq !== this.historyLoadSeq) return
        const list = (result && result.list) || []
        const total = (result && result.total) || 0
        this.historyTotal = total
        this.historyPageNum = pageNum
        this.historyList = reset ? list : this.historyList.concat(list)
        this.historyHasMore = this.historyList.length < total
      } finally {
        if (seq === this.historyLoadSeq) {
          this.historyLoading = false
          this.historyLoadingMore = false
        }
      }
    },
    loadHistoryNextPage() {
      if (!this.historyHasMore || this.historyLoading || this.historyLoadingMore) return
      this.loadHistoryPage(this.historyPageNum + 1, false)
    },
    onHistoryListScroll(event) {
      const el = event && event.target
      if (!el) return
      if (el.scrollTop + el.clientHeight >= el.scrollHeight - 24) {
        this.loadHistoryNextPage()
      }
    },
    onDeleteHistoryItem(convId) {
      this.historyList = this.historyList.filter((c) => c.id !== convId)
      if (this.historyTotal > 0) this.historyTotal -= 1
      this.$emit('delete-conversation', convId)
    },
    onDocumentMouseDown(event) {
      if (!this.showHistoryPanel) return
      const target = event.target
      const floatEl = this.$refs.chatHistoryFloat
      if (floatEl && floatEl.contains(target)) return
      // v-for 内 ref 在 Vue2 可能是数组
      const expandBtn = this.$refs.historyExpandBtn
      const expandEl = Array.isArray(expandBtn) ? expandBtn[0] : expandBtn
      if (expandEl && expandEl.contains && expandEl.contains(target)) return
      this.$emit('toggle-chat-history')
    },
  },
}
</script>

<style scoped>
.app-layout {
  display: flex;
  height: 100vh;
  background: #f5f5f7;
  color: var(--color-text-0);
  font-family: var(--font-family);
}

.sidebar {
  width: 220px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  background: #fff;
  border-right: 1px solid #e8e8ec;
  padding: 16px 10px;
  position: relative;
  transition: width 0.25s ease;
  z-index: 100;
  overflow: hidden;
}
.sidebar.collapsed { width: 60px; }

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 6px 20px;
  cursor: pointer;
}
.brand-icon {
  width: 32px;
  height: 32px;
  object-fit: contain;
  flex-shrink: 0;
}
.brand-name {
  font-size: 16px;
  font-weight: 700;
  color: #1a1a2e;
  white-space: nowrap;
}

.nav-menu {
  display: flex;
  flex-direction: column;
  gap: 2px;
  flex: 1;
  overflow-y: auto;
}

.nav-home-wrap { margin-bottom: 2px; }
.nav-home-row {
  display: flex;
  align-items: center;
  border-radius: 8px;
  overflow: hidden;
}
.nav-home-row.active { background: #7c5cfc; }
.nav-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: #666;
  font-size: 14px;
  cursor: pointer;
  text-align: left;
  transition: all 0.15s ease;
  white-space: nowrap;
}
.nav-item-main {
  flex: 1;
  min-width: 0;
}
.nav-home-row .nav-item-main.active,
.nav-home-row.active .nav-item-main {
  background: transparent;
  color: #fff;
  font-weight: 500;
}
.nav-item:hover:not(.active) {
  background: #f0f0f5;
  color: #333;
}
.nav-home-row.active .nav-item:hover { background: transparent; }
.nav-item.active {
  background: #7c5cfc;
  color: #fff;
  font-weight: 500;
}
.nav-expand-btn {
  width: 28px;
  height: 36px;
  border: none;
  background: transparent;
  color: #999;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  transition: transform 0.2s ease;
}
.nav-home-row.active .nav-expand-btn { color: rgba(255,255,255,0.85); }
.nav-expand-btn.open { transform: rotate(90deg); }
.nav-expand-btn:hover { color: #333; }
.nav-home-row.active .nav-expand-btn:hover { color: #fff; }

.chat-history-float {
  position: fixed;
  left: 230px;
  top: 0;
  width: 280px;
  height: 100vh;
  background: #fff;
  border-right: 1px solid #e8e8ec;
  box-shadow: 4px 0 20px rgba(0,0,0,.08);
  z-index: 200;
  display: flex;
  flex-direction: column;
  padding: 0;
}
.history-float-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16px 16px 12px;
  font-size: 14px;
  font-weight: 600;
  color: #1a1a2e;
}
.history-float-close {
  width: 28px; height: 28px;
  border: none; border-radius: 6px;
  background: transparent;
  cursor: pointer;
  color: #999;
  display: flex; align-items: center; justify-content: center;
}
.history-float-close:hover { background: #f0f0f0; color: #333; }
.history-fade-enter-active, .history-fade-leave-active { transition: opacity .2s, transform .2s; }
.history-fade-enter, .history-fade-leave-to { opacity: 0; transform: translateX(-20px); }
.history-new {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 6px 8px;
  border: none;
  border-radius: 6px;
  background: transparent;
  font-size: 12px;
  color: #7c5cfc;
  cursor: pointer;
  margin-bottom: 4px;
}
.history-new:hover { background: #f5f3ff; }
.history-search-wrap {
  padding: 0 12px 8px;
}
.history-search-input {
  width: 100%;
  box-sizing: border-box;
  height: 32px;
  padding: 0 10px;
  border: 1px solid #e8e8ec;
  border-radius: 6px;
  font-size: 12px;
  color: #333;
  background: #fafafa;
  outline: none;
}
.history-search-input:focus {
  border-color: #c4b5fd;
  background: #fff;
}
.history-load-more {
  padding: 10px 8px;
  font-size: 11px;
  color: #999;
  text-align: center;
}
.history-load-more--done { color: #ccc; }
.history-body {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.history-loading {
  padding: 24px 16px;
  font-size: 12px;
  color: #999;
  text-align: center;
}
.history-float-list {
  flex: 1;
  overflow-y: auto;
  padding: 0 8px 16px;
}
.history-item-wrap {
  display: flex;
  align-items: center;
  border-radius: 6px;
}
.history-item-wrap.active { background: #f0edff; }
.history-item-wrap:hover { background: #f5f5f7; }
.history-item {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 2px;
  padding: 8px;
  border: none;
  border-radius: 6px;
  background: transparent;
  cursor: pointer;
  text-align: left;
}
.history-item-delete {
  flex-shrink: 0;
  width: 28px;
  height: 28px;
  border: none;
  border-radius: 6px;
  background: transparent;
  cursor: pointer;
  color: #ccc;
  display: none;
  align-items: center;
  justify-content: center;
  margin-right: 4px;
}
.history-item-wrap:hover .history-item-delete {
  display: flex;
}
.history-item-delete:hover {
  color: #f56c6c;
  background: rgba(245,108,108,0.08);
}
.history-name {
  font-size: 12px;
  font-weight: 500;
  color: #333;
  width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.history-time {
  font-size: 11px;
  color: #aaa;
  width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.nav-icon {
  width: 20px;
  height: 20px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.nav-label { font-size: 14px; line-height: 1; }

.sidebar-footer {
  padding: 12px 6px 4px;
  border-top: 1px solid #eee;
}
.status-badge {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 6px 8px;
  border-radius: 6px;
  font-size: 12px;
  white-space: nowrap;
}
.status-badge.status-success { color: #10b981; }
.status-badge.status-warning { color: #f59e0b; }
.status-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
  flex-shrink: 0;
}

.collapse-btn {
  position: absolute;
  bottom: 16px;
  right: -12px;
  width: 24px;
  height: 24px;
  border-radius: 50%;
  border: 1px solid #e8e8ec;
  background: #fff;
  color: #999;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 10;
  box-shadow: 0 1px 3px rgba(0,0,0,0.06);
}

.main-area {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  padding: 12px 12px 12px 8px;
}
.main-container {
  position: relative;
  height: 100%;
  background: #fff;
  border-radius: 12px;
  box-shadow: 0 1px 3px rgba(0,0,0,0.04), 0 1px 2px rgba(0,0,0,0.02);
  overflow: hidden;
}
</style>
