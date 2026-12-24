<template>
  <div v-if="visible" class="file-context-menu-root">
    <div class="menu-backdrop" data-testid="file-context-menu-backdrop" @click="close" @contextmenu.prevent="close" />
    <div
      ref="panel"
      class="menu-panel"
      role="menu"
      data-testid="file-context-menu"
      :style="panelStyle"
      @click.stop
    >
      <template v-for="item in items">
        <div
          v-if="item.divider"
          :key="item.key"
          class="menu-divider"
        />
        <div
          v-else-if="item.children && item.children.length"
          :key="item.key"
          class="menu-item has-children"
          :class="{ active: activeSubmenuKey === item.key }"
          role="menuitem"
          :data-testid="'file-context-menu-' + item.key"
          @mouseenter="openSubmenu(item.key)"
          @mouseleave="scheduleCloseSubmenu"
        >
          <span>{{ item.label }}</span>
          <span class="submenu-arrow">›</span>
          <div
            v-if="activeSubmenuKey === item.key"
            class="submenu-panel"
            @mouseenter="cancelCloseSubmenu"
            @mouseleave="scheduleCloseSubmenu"
          >
            <template v-for="child in item.children">
              <div
                v-if="child.divider"
                :key="child.key"
                class="menu-divider"
              />
              <div
                v-else-if="child.children && child.children.length"
                :key="child.key"
                class="menu-item has-children"
                :class="{ active: activeNestedKey === child.key }"
                role="menuitem"
                :data-testid="'file-context-menu-' + child.key"
                @mouseenter="openNestedSubmenu(child.key)"
                @mouseleave="scheduleCloseNested"
              >
                <span>{{ child.label }}</span>
                <span class="submenu-arrow">›</span>
                <div
                  v-if="activeNestedKey === child.key"
                  class="submenu-panel nested"
                  @mouseenter="cancelCloseNested"
                  @mouseleave="scheduleCloseNested"
                >
                  <button
                    v-for="nested in child.children"
                    :key="nested.key"
                    type="button"
                    class="menu-item"
                    role="menuitem"
                    :data-testid="'file-context-menu-' + nested.key"
                    @click="select(child, nested.key)"
                  >
                    {{ nested.label }}
                  </button>
                </div>
              </div>
              <button
                v-else
                :key="child.key"
                type="button"
                class="menu-item"
                role="menuitem"
                :data-testid="'file-context-menu-' + child.key"
                @click="select(child)"
              >
                {{ child.label }}
              </button>
            </template>
          </div>
        </div>
        <button
          v-else
          :key="item.key"
          type="button"
          class="menu-item"
          :class="{ danger: item.danger, disabled: item.disabled }"
          role="menuitem"
          :disabled="item.disabled"
          :data-testid="'file-context-menu-' + item.key"
          @click="select(item)"
        >
          {{ item.label }}
        </button>
      </template>
    </div>
  </div>
</template>

<script>
export default {
  name: 'FileContextMenuPanel',
  props: {
    visible: { type: Boolean, default: false },
    x: { type: Number, default: 0 },
    y: { type: Number, default: 0 },
    items: { type: Array, default: () => [] },
  },
  data() {
    return {
      activeSubmenuKey: '',
      activeNestedKey: '',
      submenuCloseTimer: null,
      nestedCloseTimer: null,
      adjustedX: 0,
      adjustedY: 0,
    }
  },
  computed: {
    panelStyle() {
      return {
        left: this.adjustedX + 'px',
        top: this.adjustedY + 'px',
      }
    },
  },
  watch: {
    visible(val) {
      if (val) {
        this.activeSubmenuKey = ''
        this.activeNestedKey = ''
        this.$nextTick(() => this.clampPosition())
      }
    },
    x() {
      this.$nextTick(() => this.clampPosition())
    },
    y() {
      this.$nextTick(() => this.clampPosition())
    },
  },
  mounted() {
    document.addEventListener('keydown', this.onKeydown)
  },
  beforeDestroy() {
    document.removeEventListener('keydown', this.onKeydown)
    this.clearTimers()
  },
  methods: {
    clampPosition() {
      this.adjustedX = this.x
      this.adjustedY = this.y
      const panel = this.$refs.panel
      if (!panel) return
      const rect = panel.getBoundingClientRect()
      const margin = 8
      if (rect.right > window.innerWidth - margin) {
        this.adjustedX = Math.max(margin, window.innerWidth - rect.width - margin)
      }
      if (rect.bottom > window.innerHeight - margin) {
        this.adjustedY = Math.max(margin, window.innerHeight - rect.height - margin)
      }
    },
    close() {
      this.$emit('close')
    },
    select(item, overrideKey) {
      if (!item || item.disabled) return
      this.$emit('select', { item, actionKey: overrideKey || item.key })
      this.close()
    },
    openSubmenu(key) {
      this.cancelCloseSubmenu()
      this.activeSubmenuKey = key
      this.activeNestedKey = ''
    },
    scheduleCloseSubmenu() {
      this.cancelCloseSubmenu()
      this.submenuCloseTimer = setTimeout(() => {
        this.activeSubmenuKey = ''
      }, 120)
    },
    cancelCloseSubmenu() {
      if (this.submenuCloseTimer) {
        clearTimeout(this.submenuCloseTimer)
        this.submenuCloseTimer = null
      }
    },
    openNestedSubmenu(key) {
      this.cancelCloseNested()
      this.activeNestedKey = key
    },
    scheduleCloseNested() {
      this.cancelCloseNested()
      this.nestedCloseTimer = setTimeout(() => {
        this.activeNestedKey = ''
      }, 120)
    },
    cancelCloseNested() {
      if (this.nestedCloseTimer) {
        clearTimeout(this.nestedCloseTimer)
        this.nestedCloseTimer = null
      }
    },
    clearTimers() {
      this.cancelCloseSubmenu()
      this.cancelCloseNested()
    },
    onKeydown(e) {
      if (e.key === 'Escape' && this.visible) this.close()
    },
  },
}
</script>

<style scoped>
.file-context-menu-root {
  position: fixed;
  inset: 0;
  z-index: 1000;
  pointer-events: none;
}

.menu-backdrop {
  position: fixed;
  inset: 0;
  pointer-events: auto;
}

.menu-panel {
  position: fixed;
  z-index: 1001;
  min-width: 200px;
  max-width: 280px;
  padding: 4px;
  border: 1px solid #e4e4e7;
  border-radius: 8px;
  background: #fff;
  box-shadow: 0 10px 30px rgba(0, 0, 0, 0.12);
  pointer-events: auto;
}

.menu-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
  padding: 8px 10px;
  border: none;
  border-radius: 6px;
  background: transparent;
  text-align: left;
  font-size: 13px;
  line-height: 20px;
  color: #18181b;
  cursor: pointer;
  position: relative;
}

.menu-item:hover,
.menu-item.active {
  background: #f4f4f5;
}

.menu-item.danger {
  color: #dc2626;
}

.menu-item.disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.menu-divider {
  height: 1px;
  margin: 4px 0;
  background: #e4e4e7;
}

.submenu-arrow {
  margin-left: 12px;
  color: #a1a1aa;
  font-size: 14px;
}

.submenu-panel {
  position: absolute;
  left: calc(100% + 4px);
  top: 0;
  min-width: 180px;
  padding: 4px;
  border: 1px solid #e4e4e7;
  border-radius: 8px;
  background: #fff;
  box-shadow: 0 10px 30px rgba(0, 0, 0, 0.12);
}

.submenu-panel.nested {
  z-index: 2;
}
</style>
