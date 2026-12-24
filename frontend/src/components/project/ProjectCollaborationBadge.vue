<template>
  <span
    v-if="visible"
    class="project-collab-badge"
    data-testid="project-collaboration-badge"
    aria-label="协作项目"
  >
    <svg viewBox="0 0 24 24" width="12" height="12" fill="none" stroke="currentColor" stroke-width="2">
      <path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2" />
      <circle cx="9" cy="7" r="4" />
      <path d="M22 21v-2a4 4 0 0 0-3-3.87" />
      <path d="M16 3.13a4 4 0 0 1 0 7.75" />
    </svg>
  </span>
</template>

<script>
export default {
  name: 'ProjectCollaborationBadge',
  props: {
    visible: {
      type: Boolean,
      default: true,
    },
  },
}
</script>

<style scoped>
.project-collab-badge {
  display: inline-flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 18px;
  height: 18px;
  border: 1px solid #bfdbfe;
  border-radius: 4px;
  background: #eff6ff;
  color: #3b82f6;
}
</style>
