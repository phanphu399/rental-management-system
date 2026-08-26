<script setup lang="ts">
withDefaults(
  defineProps<{
    padded?: boolean
  }>(),
  { padded: true }
)
</script>

<template>
  <div class="rounded-xl border border-slate-200 bg-white shadow-card" :class="padded ? 'p-5' : ''">
    <slot />
  </div>
</template>
