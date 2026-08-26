<script setup lang="ts">
import AppIcon from './AppIcon.vue'
import { useToastStore, type ToastTone } from './toast'

const toast = useToastStore()

const TONE_CLASSES: Record<ToastTone, { wrap: string; icon: string }> = {
  success: { wrap: 'border-emerald-200 bg-white', icon: 'bg-emerald-100 text-emerald-600' },
  error: { wrap: 'border-red-200 bg-white', icon: 'bg-red-100 text-red-600' },
  info: { wrap: 'border-sky-200 bg-white', icon: 'bg-sky-100 text-sky-600' }
}

const ICONS = { success: 'check', error: 'alert', info: 'info' } as const

function iconName(tone: ToastTone) {
  return ICONS[tone]
}
</script>

<template>
  <div class="pointer-events-none fixed inset-x-0 top-4 z-[100] flex flex-col items-center gap-2 px-4">
    <TransitionGroup name="toast">
      <div
        v-for="item in toast.toasts"
        :key="item.id"
        class="pointer-events-auto flex w-full max-w-md items-start gap-3 rounded-xl border px-4 py-3 shadow-card-hover"
        :class="TONE_CLASSES[item.tone].wrap"
        role="status"
      >
        <span
          class="mt-0.5 inline-flex h-6 w-6 shrink-0 items-center justify-center rounded-full"
          :class="TONE_CLASSES[item.tone].icon"
        >
          <AppIcon :name="iconName(item.tone)" :size="14" />
        </span>
        <div class="min-w-0 flex-1">
          <p class="text-sm font-semibold text-slate-800">{{ item.title }}</p>
          <p v-if="item.message" class="mt-0.5 text-sm text-slate-500">{{ item.message }}</p>
        </div>
        <button
          type="button"
          class="shrink-0 text-slate-400 transition hover:text-slate-600"
          aria-label="Dismiss notification"
          @click="toast.dismiss(item.id)"
        >
          <AppIcon name="x" :size="16" />
        </button>
      </div>
    </TransitionGroup>
  </div>
</template>

<style scoped>
.toast-enter-active,
.toast-leave-active {
  transition:
    transform 0.2s ease,
    opacity 0.2s ease;
}
.toast-enter-from,
.toast-leave-to {
  transform: translateY(-8px);
  opacity: 0;
}
</style>
