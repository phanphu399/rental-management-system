<script setup lang="ts">
import AppIcon, { type IconName } from './AppIcon.vue'

withDefaults(
  defineProps<{
    label: string
    value: string
    sub?: string
    icon: IconName
    tone?: 'brand' | 'green' | 'red' | 'amber' | 'violet' | 'sky'
  }>(),
  { tone: 'brand', sub: '' }
)

const TONES = {
  brand: 'bg-brand-50 text-brand-600',
  green: 'bg-emerald-50 text-emerald-600',
  red: 'bg-red-50 text-red-600',
  amber: 'bg-amber-50 text-amber-600',
  violet: 'bg-violet-50 text-violet-600',
  sky: 'bg-sky-50 text-sky-600'
} as const
</script>

<template>
  <div class="rounded-xl border border-slate-200 bg-white p-5 shadow-card transition-shadow hover:shadow-card-hover">
    <div class="flex items-start justify-between gap-3">
      <div class="min-w-0">
        <p class="text-xs font-semibold uppercase tracking-wide text-slate-500">{{ label }}</p>
        <p class="mt-2 truncate text-2xl font-bold text-slate-900" :title="value">{{ value }}</p>
        <p v-if="sub" class="mt-1 truncate text-xs text-slate-500" :title="sub">{{ sub }}</p>
      </div>
      <span class="inline-flex h-10 w-10 shrink-0 items-center justify-center rounded-lg" :class="TONES[tone]">
        <AppIcon :name="icon" :size="20" />
      </span>
    </div>
  </div>
</template>
