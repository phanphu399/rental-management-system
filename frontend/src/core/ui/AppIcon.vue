<script setup lang="ts">
import { computed } from 'vue'

const props = withDefaults(
  defineProps<{
    name: IconName
    size?: number
  }>(),
  { size: 20 }
)

export type IconName =
  | 'menu'
  | 'x'
  | 'home'
  | 'building'
  | 'contract'
  | 'gauge'
  | 'receipt'
  | 'card'
  | 'debt'
  | 'wrench'
  | 'chart'
  | 'sparkles'
  | 'bell'
  | 'user'
  | 'logout'
  | 'plus'
  | 'check'
  | 'alert'
  | 'dollar'
  | 'arrow-right'
  | 'arrow-left'
  | 'users'
  | 'search'
  | 'layers'
  | 'trending-up'
  | 'trending-down'
  | 'calendar'
  | 'wallet'
  | 'zap'
  | 'drop'
  | 'globe'
  | 'info'
  | 'clipboard'

const PATHS: Record<IconName, string> = {
  menu: '<path d="M3 6h18M3 12h18M3 18h18" />',
  x: '<path d="M18 6 6 18M6 6l12 12" />',
  home: '<path d="M3 10.5 12 3l9 7.5" /><path d="M5 9.5V21h14V9.5" /><path d="M10 21v-6h4v6" />',
  building:
    '<path d="M3 21h18" /><path d="M6 21V5a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v16" /><path d="M10 8h4M10 12h4M10 16h4" />',
  contract:
    '<path d="M14 3H6a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V9z" /><path d="M14 3v6h6" /><path d="M9 13h6M9 17h6" />',
  gauge:
    '<path d="M4 20a8 8 0 1 1 16 0" /><path d="M12 14l3.5-4.5" /><circle cx="12" cy="14" r="1.2" />',
  receipt:
    '<path d="M6 3h12v18l-2-1.5L14 21l-2-1.5L10 21l-2-1.5L6 21z" /><path d="M9 8h6M9 12h6" />',
  card: '<rect x="2" y="5" width="20" height="14" rx="2" /><path d="M2 10h20" />',
  debt: '<path d="M3 17l7-7 4 4 7-7" /><path d="M21 7v6h-6" />',
  wrench:
    '<path d="M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.77-3.77a6 6 0 0 1-7.94 7.94l-6.91 6.91a2.12 2.12 0 0 1-3-3l6.91-6.91a6 6 0 0 1 7.94-7.94l-3.76 3.76z" />',
  chart:
    '<path d="M4 20V10M10 20V4M16 20v-7M22 20H2" />',
  sparkles:
    '<path d="M12 3l1.9 4.9L19 9.8l-5.1 1.9L12 16.6l-1.9-4.9L5 9.8l5.1-1.9z" /><path d="M19 15l.9 2.3L22 18.2l-2.1.9L19 21.4l-.9-2.3L16 18.2l2.1-.9z" />',
  bell: '<path d="M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9" /><path d="M10.3 21a2 2 0 0 0 3.4 0" />',
  user: '<circle cx="12" cy="8" r="4" /><path d="M4 21c0-4 3.6-6 8-6s8 2 8 6" />',
  logout: '<path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4" /><path d="M16 17l5-5-5-5" /><path d="M21 12H9" />',
  plus: '<path d="M12 5v14M5 12h14" />',
  check: '<path d="M20 6 9 17l-5-5" />',
  alert: '<path d="M10.3 3.6a1.5 1.5 0 0 1 2.4 0l7.6 12.6A1.5 1.5 0 0 1 18.7 19H5.3a1.5 1.5 0 0 1-1.3-2.3z" /><path d="M12 9v4M12 17h.01" />',
  dollar: '<path d="M12 2v20" /><path d="M17 5.5H9.5a3.5 3.5 0 0 0 0 7h5a3.5 3.5 0 0 1 0 7H6" />',
  'arrow-right': '<path d="M5 12h14M13 6l6 6-6 6" />',
  'arrow-left': '<path d="M19 12H5M11 18l-6-6 6-6" />',
  users: '<circle cx="9" cy="8" r="3.5" /><path d="M2.5 20a6.5 6.5 0 0 1 13 0" /><path d="M16 4.6a3.5 3.5 0 0 1 0 6.8" /><path d="M17.5 20a6.5 6.5 0 0 0-2-4.7" />',
  search: '<circle cx="11" cy="11" r="7" /><path d="m21 21-4.3-4.3" />',
  layers: '<path d="m12 3 9 5-9 5-9-5z" /><path d="m3 13 9 5 9-5" />',
  'trending-up': '<path d="M3 17l6-6 4 4 8-8" /><path d="M15 7h6v6" />',
  'trending-down': '<path d="M3 7l6 6 4-4 8 8" /><path d="M21 17h-6v-6" />',
  calendar:
    '<rect x="3" y="5" width="18" height="16" rx="2" /><path d="M8 3v4M16 3v4M3 10h18" />',
  wallet:
    '<rect x="2" y="6" width="20" height="14" rx="2" /><path d="M2 10h20" /><path d="M16 13h.01" />',
  zap: '<path d="M13 2 3 14h7l-1 8 11-13h-7z" />',
  drop: '<path d="M12 3s6 6.5 6 11a6 6 0 0 1-12 0c0-4.5 6-11 6-11z" />',
  globe: '<circle cx="12" cy="12" r="9" /><path d="M3 12h18M12 3c2.5 2.5 3.8 5.6 3.8 9S14.5 18.5 12 21c-2.5-2.5-3.8-5.6-3.8-9S9.5 5.5 12 3z" />',
  info: '<circle cx="12" cy="12" r="9" /><path d="M12 11v5M12 8h.01" />',
  clipboard:
    '<rect x="8" y="2" width="8" height="4" rx="1" /><path d="M16 4h2a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2h2" /><path d="M9 11h6M9 15h6" />'
}

const markup = computed(() => PATHS[props.name])
</script>

<template>
  <svg
    :width="size"
    :height="size"
    viewBox="0 0 24 24"
    fill="none"
    stroke="currentColor"
    stroke-width="2"
    stroke-linecap="round"
    stroke-linejoin="round"
    aria-hidden="true"
    v-html="markup"
  />
</template>
