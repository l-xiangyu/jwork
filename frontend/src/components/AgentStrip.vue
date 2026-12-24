<template>
  <!--
    AI 员工选择行
    1:1 对齐原版 RoleSwitcher.tsx

    原版文件：
      docs/magic-master/.../components/MainInputContainer/components/RoleSwitcher.tsx

    功能：
      - 横向可滚动胶囊按钮行
      - 选中态: 2px 员工专属色边框 + 点阵纹理
      - 未选中态: 次要背景色
      - 末尾: <6 个显示 "+" 按钮, ≥6 个显示展开箭头
  -->
  <div class="agent-strip">
    <!-- 加载骨架屏
         1:1 对齐原版 RoleSwitcherSkeleton:
         4 个胶囊骨架 + 1 个圆形 "+" 骨架
         loading 由父组件控制，加载完成后切换为真实数据 -->
    <template v-if="loading">
      <div class="skeleton-track" data-testid="agent-strip-loading">
        <div
          v-for="i in 4"
          :key="'sk-' + i"
          class="skeleton-pill"
          data-testid="agent-strip-skeleton-pill"
        >
          <span class="skeleton-circle"></span>
          <span class="skeleton-text"></span>
        </div>
      </div>
      <span class="skeleton-plus" data-testid="agent-strip-skeleton-plus"></span>
    </template>

    <!-- 正常内容（非加载或已有数据） -->
    <template v-else>
    <!-- 可滚动轨道（隐藏滚动条，对齐原版 no-scrollbar）
         1:1 对齐 HeadlessHorizontalScroll 的滚动容器 -->
    <div class="strip-track" ref="track" @wheel.prevent="onWheel">
      <button
        v-for="agent in displayAgents"
        :key="agent.code"
        type="button"
        class="agent-pill"
        :class="{ active: current === agent.code }"
        :style="current === agent.code ? {
          borderColor: agent.color || '#7c5cfc',
          boxShadow: '0 0 0 1px ' + (agent.color || '#7c5cfc') + '40'
        } : {}"
        @click="$emit('select', agent.code)"
      >
        <!-- 点阵纹理（仅选中态）
             1:1 对齐原版 radial-gradient 点阵: 6px 网格, rgba(10,10,10,0.12) -->
        <span
          v-if="current === agent.code"
          aria-hidden="true"
          class="pill-dot-pattern"
        ></span>
        <!-- 员工头像（28px，带员工专属颜色）
             1:1 对齐原版 ModeAvatar iconSize=28 -->
        <span class="agent-avatar" :style="{ background: agent.color || '#7c5cfc' }">
          {{ agent.avatar || agent.name.charAt(0) }}
        </span>
        <span class="agent-name">{{ agent.name }}</span>
      </button>
    </div>

    <!-- 末尾按钮
         1:1 对齐原版: <6 → Plus 跳转, ≥6 → 展开箭头下拉面板 -->
    <div class="strip-more-wrap" ref="moreWrap">
      <!-- <6 个员工: "+" 按钮（跳转我的员工） -->
      <button
        v-if="!thresholdMet"
        class="strip-plus-btn"
        type="button"
        aria-label="我的员工"
        @click="$emit('go-to-employees')"
      >
        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><path d="M12 5v14M5 12h14"/></svg>
      </button>
      <!-- ≥6 个员工: 展开箭头，弹出溢出面板
           1:1 对齐原版 RoleSwitcherOverflowMenu -->
      <button
        v-else
        class="strip-more-btn"
        type="button"
        aria-label="全部员工"
        @click="toggleDropdown"
      >
        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2">
          <path v-if="dropdownOpen" d="M18 15l-6-6-6 6"/>
          <path v-else d="M6 9l6 6 6-6"/>
        </svg>
      </button>

      <!-- 溢出面板（≥6 时显示）
           1:1 对齐原版 PopoverContent:
           2 列网格 + 头部操作栏 -->
      <div v-if="dropdownOpen && thresholdMet" class="overflow-panel">
        <!-- 头部操作栏
             1:1 对齐原版 header:
             左→「我的员工」点击跳转 + ChevronRight
             右→ 排序按钮 + 创建按钮 -->
        <div class="overflow-header">
          <button
            type="button"
            class="overflow-title"
            @click="goToMyEmployees"
          >
            我的员工
            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" class="overflow-title-arrow"><path d="M9 18l6-6-6-6"/></svg>
          </button>
          <div class="overflow-header-actions">
            <button type="button" class="overflow-action-btn" @click="toggleSort">
              <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><line x1="4" y1="21" x2="4" y2="14"/><line x1="4" y1="10" x2="4" y2="3"/><line x1="12" y1="21" x2="12" y2="12"/><line x1="12" y1="8" x2="12" y2="3"/><line x1="20" y1="21" x2="20" y2="16"/><line x1="20" y1="12" x2="20" y2="3"/><line x1="1" y1="14" x2="7" y2="14"/><line x1="9" y1="8" x2="15" y2="8"/><line x1="17" y1="16" x2="23" y2="16"/></svg>
              排序
            </button>
            <button type="button" class="overflow-action-btn overflow-create-btn" @click="onCreateFromPanel">
              <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="16"/><line x1="8" y1="12" x2="16" y2="12"/></svg>
              创建
            </button>
          </div>
        </div>

        <!-- 2 列网格内容区
             1:1 对齐原版 grid grid-cols-2 gap-2.5
             可滚动，最高 360px -->
        <div class="overflow-grid">
          <button
            v-for="agent in displayAgents"
            :key="'ov-' + agent.code"
            type="button"
            class="overflow-pill"
            :class="{ active: current === agent.code }"
            :style="current === agent.code ? {
              borderColor: agent.color || '#7c5cfc',
              boxShadow: '0 0 0 1px ' + (agent.color || '#7c5cfc') + '40'
            } : {}"
            @click="selectFromOverflow(agent.code)"
          >
            <!-- 点阵纹理（选中态）
                 1:1 对齐原版 radial-gradient -->
            <span
              v-if="current === agent.code"
              aria-hidden="true"
              class="pill-dot-pattern"
            ></span>
            <span class="agent-avatar" :style="{ background: agent.color || '#7c5cfc' }">
              {{ agent.avatar || agent.name.charAt(0) }}
            </span>
            <span class="overflow-pill-name">{{ agent.name }}</span>
          </button>
        </div>
      </div>
    </div>
    </template>
  </div>
</template>

<script>
/**
 * AgentStrip — AI 员工选择行
 * 1:1 对齐原版 RoleSwitcher.tsx 的交互行为
 */
export default {
  name: 'AgentStrip',
  props: {
    agents: { type: Array, default: () => [] },
    current: { type: String, default: '' },
    /** 是否正在加载（对齐原版 isModeListLoading） */
    loading: { type: Boolean, default: false },
  },
  data() {
    return {
      dropdownOpen: false,
      sortByName: false,
    }
  },
  computed: {
    displayAgents() {
      const list = [...this.agents]
      if (this.sortByName) {
        list.sort((a, b) => a.name.localeCompare(b.name, 'zh-CN'))
      }
      return list
    },
    /** 是否达到溢出阈值（≥6 个员工）
     * 1:1 对齐原版 CREW_OVERFLOW_THRESHOLD = 6 */
    thresholdMet() {
      return this.agents.length >= 6
    },
  },
  mounted() {
    document.addEventListener('click', this.onClickOutside)
  },
  beforeDestroy() {
    document.removeEventListener('click', this.onClickOutside)
  },
  methods: {
    onWheel(e) {
      const el = this.$refs.track
      if (!el) return
      el.scrollLeft += e.deltaY || e.deltaX
    },
    toggleDropdown() {
      this.dropdownOpen = !this.dropdownOpen
    },
    selectFromOverflow(code) {
      this.$emit('select', code)
      this.dropdownOpen = false
    },
    onCreate() {
      this.dropdownOpen = false
      this.$emit('create-employee')
    },
    onCreateFromPanel() {
      this.dropdownOpen = false
      this.$emit('create-employee')
    },
    /** 点击「我的员工」标题 → 跳转员工管理页 */
    goToMyEmployees() {
      this.dropdownOpen = false
      this.$emit('go-to-employees')
    },
    toggleSort() {
      this.sortByName = !this.sortByName
    },
    onClickOutside(e) {
      const wrap = this.$refs.moreWrap
      if (wrap && !wrap.contains(e.target)) {
        this.dropdownOpen = false
      }
    },
  },
}
</script>

<style scoped>
/* ── AgentStrip 容器 ── */
.agent-strip {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  margin-bottom: 12px;
  position: relative;
}

/* ── 可滚动轨道（隐藏滚动条）
   1:1 对齐原版 no-scrollbar class ── */
.strip-track {
  display: flex;
  gap: 10px;
  overflow-x: auto;
  flex: 1;
  min-width: 0;
  scrollbar-width: none;
  -ms-overflow-style: none;
  padding: 2px 0;
}
.strip-track::-webkit-scrollbar { display: none; }

/* ── 员工胶囊按钮
   1:1 对齐原版 Button variant="outline/secondary"
   rounded-full, h-10, transition-colors ── */
.agent-pill {
  position: relative;
  display: inline-flex;
  align-items: center;
  gap: calc(0.5rem - 3px);
  padding: 3px 14px 3px 3px;
  border: 1.5px solid #e8e8ec;
  border-radius: 999px;
  background: rgba(255,255,255,0.8);
  cursor: pointer;
  transition: all 0.15s ease;
  white-space: nowrap;
  flex-shrink: 0;
  overflow: hidden;
  font-size: 13px;
  font-weight: 500;
  color: #333;
  height: 40px;
}
.agent-pill:hover:not(.active) {
  background: #f3f3f6;
  border-color: #d0d0d8;
}

/* ── 选中态
   1:1 对齐原版 isSelected:
   border-2 + bg-background + shadow-xs ── */
.agent-pill.active {
  border-width: 2px;
  background: #fff;
  /* border-color 和 box-shadow 通过 inline style 动态设置 */
}

/* ── 点阵纹理叠加层
   1:1 对齐原版:
   radial-gradient(circle at 1px 1px, rgba(10,10,10,0.12) 1px, transparent 0)
   background-size: 6px 6px
   opacity: 0.4 ── */
.pill-dot-pattern {
  position: absolute;
  inset: 0;
  border-radius: 999px;
  background: radial-gradient(circle at 1px 1px, rgba(10,10,10,0.12) 1px, transparent 0);
  background-size: 6px 6px;
  opacity: 0.4;
  pointer-events: none;
}

/* ── 员工头像
   1:1 对齐原版 ModeAvatar iconSize=28 ── */
.agent-avatar {
  width: 28px;
  height: 28px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  font-size: 12px;
  font-weight: 600;
  flex-shrink: 0;
  position: relative;
}
.dropdown-avatar {
  width: 28px;
  height: 28px;
  font-size: 12px;
}

/* ── 员工名称 ── */
.agent-name {
  font-size: 13px;
  color: #333;
  font-weight: 500;
  line-height: 1.3;
}

/* ── 末尾按钮（"+" 或 展开箭头）
   1:1 对齐原版 Button variant="outline" size="icon"
   size-9 rounded-full ── */
.strip-plus-btn,
.strip-more-btn {
  width: 36px;
  height: 36px;
  border: 1.5px solid #e8e8ec;
  border-radius: 50%;
  background: #fff;
  color: #999;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  transition: all 0.15s ease;
}
.strip-plus-btn:hover,
.strip-more-btn:hover {
  background: #f3f3f6;
  color: #333;
  border-color: #c4b5fd;
}
.strip-more-wrap {
  position: relative;
  flex-shrink: 0;
}

/* ── 溢出面板（≥6 个员工时）
   1:1 对齐原版 PopoverContent:
   max-w 420px, rounded-xl, shadow-2xl ── */
.overflow-panel {
  position: absolute;
  right: 0;
  bottom: calc(100% + 8px);
  width: 400px;
  max-width: calc(100vw - 2rem);
  max-height: min(90vh, 480px);
  background: #fff;
  border: 1px solid #e8e8ec;
  border-radius: 12px;
  box-shadow:
    0 20px 60px rgba(0, 0, 0, 0.15),
    0 4px 16px rgba(0, 0, 0, 0.08);
  z-index: 50;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

/* ── 溢出面板头部
   1:1 对齐原版 header ── */
.overflow-header {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 12px 14px;
  border-bottom: 1px solid #f0f0f0;
  flex-shrink: 0;
}
.overflow-title {
  display: flex;
  align-items: center;
  gap: 2px;
  flex: 1;
  min-width: 0;
  border: none;
  background: none;
  padding: 0;
  font-size: 18px;
  font-weight: 600;
  color: #1a1a2e;
  cursor: pointer;
  text-align: left;
  white-space: nowrap;
}
.overflow-title:hover { opacity: 0.8; }
.overflow-title-arrow {
  flex-shrink: 0;
  color: #999;
}
.overflow-header-actions {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
}
.overflow-action-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 30px;
  padding: 0 10px;
  border: 1px solid #e0e0e5;
  border-radius: 8px;
  background: #fff;
  font-size: 12px;
  color: #555;
  cursor: pointer;
  transition: all 0.15s ease;
}
.overflow-action-btn:hover { border-color: #7c5cfc; color: #7c5cfc; }
.overflow-create-btn {
  background: #7c5cfc;
  border-color: #7c5cfc;
  color: #fff;
}
.overflow-create-btn:hover { background: #6a4de6; color: #fff; }

/* ── 溢出面板 2 列网格
   1:1 对齐原版 grid grid-cols-2 gap-2.5 ── */
.overflow-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
  padding: 12px 14px;
  overflow-y: auto;
  max-height: 340px;
}

/* ── 网格中的员工胶囊（与主行胶囊样式一致，含点阵）
   1:1 对齐原版 Button variant="secondary"
   但当选中时使用相同选中样式 ── */
.overflow-pill {
  position: relative;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 6px 12px 6px 6px;
  border: 1.5px solid #e8e8ec;
  border-radius: 999px;
  background: rgba(255,255,255,0.8);
  cursor: pointer;
  transition: all 0.15s ease;
  overflow: hidden;
  font-size: 13px;
  font-weight: 500;
  color: #333;
  text-align: left;
  white-space: nowrap;
}
.overflow-pill:hover:not(.active) {
  background: #f3f3f6;
}
.overflow-pill.active {
  border-width: 2px;
  background: #fff;
}
.overflow-pill-name {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
  color: #333;
  font-weight: 500;
}

/* ── 加载骨架屏
   1:1 对齐原版 RoleSwitcherSkeleton ── */
@keyframes skeleton-shimmer {
  0% { opacity: 0.4; }
  50% { opacity: 0.7; }
  100% { opacity: 0.4; }
}
.skeleton-track {
  display: flex;
  gap: 10px;
  flex: 1;
  min-width: 0;
  overflow: hidden;
}
.skeleton-pill {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  height: 40px;
  padding: 3px 14px 3px 6px;
  border: 1.5px solid #f0f0f0;
  border-radius: 999px;
  background: #fafafa;
  flex-shrink: 0;
  animation: skeleton-shimmer 1.5s ease-in-out infinite;
}
.skeleton-circle {
  width: 28px;
  height: 28px;
  border-radius: 50%;
  background: #e8e8ec;
  flex-shrink: 0;
}
.skeleton-text {
  width: 56px;
  height: 14px;
  border-radius: 999px;
  background: #e8e8ec;
  flex-shrink: 0;
}
.skeleton-plus {
  width: 36px;
  height: 36px;
  border-radius: 50%;
  border: 1.5px solid #f0f0f0;
  background: #fafafa;
  flex-shrink: 0;
  animation: skeleton-shimmer 1.5s ease-in-out infinite;
}
</style>
