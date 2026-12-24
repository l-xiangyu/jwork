<template>
  <span class="file-type-icon" :class="'icon-' + type" :title="type" data-testid="file-type-icon">
    <!-- folder -->
    <svg v-if="type === 'folder'" viewBox="0 0 16 16" width="16" height="16" fill="none">
      <path d="M1.5 4.5A1 1 0 0 1 2.5 3.5H6l1.2 1.2a1 1 0 0 0 .7.3h5.6a1 1 0 0 1 1 1v6.5a1 1 0 0 1-1 1H2.5a1 1 0 0 1-1-1V4.5z" fill="#FBBF24" stroke="#D97706" stroke-width="0.5"/>
    </svg>
    <!-- code -->
    <svg v-else-if="type === 'code'" viewBox="0 0 16 16" width="16" height="16" fill="none">
      <rect width="16" height="16" rx="3" fill="#EDE9FE"/>
      <path d="M5.5 5.5L3 8l2.5 2.5M10.5 5.5L13 8l-2.5 2.5" stroke="#7C3AED" stroke-width="1.2" stroke-linecap="round" stroke-linejoin="round"/>
    </svg>
    <!-- image -->
    <svg v-else-if="type === 'image'" viewBox="0 0 16 16" width="16" height="16" fill="none">
      <rect width="16" height="16" rx="3" fill="#DCFCE7"/>
      <circle cx="5.5" cy="5.5" r="1.2" fill="#16A34A"/>
      <path d="M2 12l3.5-3.5 2 2L11 7l3 5H2z" fill="#16A34A" opacity="0.7"/>
    </svg>
    <!-- pdf -->
    <svg v-else-if="type === 'pdf'" viewBox="0 0 16 16" width="16" height="16" fill="none">
      <rect width="16" height="16" rx="3" fill="#FEE2E2"/>
      <text x="3" y="11" font-size="6" font-weight="700" fill="#DC2626">PDF</text>
    </svg>
    <!-- ppt -->
    <svg v-else-if="type === 'ppt'" viewBox="0 0 16 16" width="16" height="16" fill="none">
      <rect width="16" height="16" rx="3" fill="#FFEDD5"/>
      <text x="2.5" y="11" font-size="6" font-weight="700" fill="#EA580C">PPT</text>
    </svg>
    <!-- excel -->
    <svg v-else-if="type === 'excel'" viewBox="0 0 16 16" width="16" height="16" fill="none">
      <rect width="16" height="16" rx="3" fill="#DCFCE7"/>
      <text x="2" y="11" font-size="6" font-weight="700" fill="#15803D">XLS</text>
    </svg>
    <!-- markdown -->
    <svg v-else-if="type === 'markdown'" viewBox="0 0 16 16" width="16" height="16" fill="none">
      <rect width="16" height="16" rx="3" fill="#E0E7FF"/>
      <text x="2" y="11" font-size="6" font-weight="700" fill="#4338CA">MD</text>
    </svg>
    <!-- text -->
    <svg v-else-if="type === 'text'" viewBox="0 0 16 16" width="16" height="16" fill="none">
      <rect width="16" height="16" rx="3" fill="#F4F4F5"/>
      <path d="M4 4.5h8M4 8h6M4 11.5h5" stroke="#71717A" stroke-width="1" stroke-linecap="round"/>
    </svg>
    <!-- html -->
    <svg v-else-if="type === 'html'" viewBox="0 0 16 16" width="16" height="16" fill="none">
      <rect width="16" height="16" rx="3" fill="#FFEDD5"/>
      <text x="1.5" y="11" font-size="5.5" font-weight="700" fill="#C2410C">HTML</text>
    </svg>
    <!-- generic file -->
    <svg v-else viewBox="0 0 16 16" width="16" height="16" fill="none">
      <path d="M4.5 1.5h4.3l3.7 3.7v9.3a.5.5 0 0 1-.5.5h-7.5a.5.5 0 0 1-.5-.5V2a.5.5 0 0 1 .5-.5z" fill="#F4F4F5" stroke="#A1A1AA" stroke-width="0.8"/>
      <path d="M8.5 1.5v3.5h3.5" fill="#E4E4E7" stroke="#A1A1AA" stroke-width="0.5"/>
    </svg>
  </span>
</template>

<script>
import { resolveFileTreeIconType } from '@/utils/fileTreeIcons'

export default {
  name: 'FileTreeTypeIcon',
  props: {
    node: {
      type: Object,
      required: true,
    },
  },
  computed: {
    type() {
      return resolveFileTreeIconType(this.node)
    },
  },
}
</script>

<style scoped>
.file-type-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 16px;
  height: 16px;
  flex-shrink: 0;
}
</style>
