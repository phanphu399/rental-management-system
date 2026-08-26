<script setup lang="ts">
import { computed } from 'vue'
import AppIcon from './AppIcon.vue'

const props = withDefaults(
  defineProps<{
    currentPage: number
    totalPages: number
    totalElements: number
    perPage: number
  }>(),
  {}
)

const emit = defineEmits<{
  'update:currentPage': [page: number]
}>()

const startItem = computed(() => {
  if (props.totalElements === 0) return 0
  return (props.currentPage - 1) * props.perPage + 1
})

const endItem = computed(() => {
  return Math.min(props.currentPage * props.perPage, props.totalElements)
})

const pages = computed(() => {
  const total = props.totalPages
  const current = props.currentPage
  const result: (number | 'dots')[] = []

  if (total <= 7) {
    for (let i = 1; i <= total; i++) result.push(i)
    return result
  }

  result.push(1)
  if (current > 3) result.push('dots')

  const start = Math.max(2, current - 1)
  const end = Math.min(total - 1, current + 1)
  for (let i = start; i <= end; i++) result.push(i)

  if (current < total - 2) result.push('dots')
  result.push(total)

  return result
})

function goTo(page: number): void {
  if (page < 1 || page > props.totalPages || page === props.currentPage) return
  emit('update:currentPage', page)
}
</script>

<template>
  <div v-if="totalPages > 0" class="flex flex-wrap items-center justify-between gap-4 border-t border-slate-100 px-5 py-3">
    <p class="text-sm text-slate-500">
      Hiển thị {{ startItem }}-{{ endItem }} trong {{ totalElements }} kết quả
    </p>
    <div class="flex items-center gap-1">
      <button
        type="button"
        :disabled="currentPage === 1"
        class="inline-flex h-8 w-8 items-center justify-center rounded-lg text-slate-500 hover:bg-slate-100 disabled:opacity-40 disabled:hover:bg-transparent"
        @click="goTo(currentPage - 1)"
      >
        <AppIcon name="arrow-left" :size="14" />
      </button>
      <template v-for="(page, index) in pages" :key="index">
        <span v-if="page === 'dots'" class="px-1 text-sm text-slate-400">...</span>
        <button
          v-else
          type="button"
          class="inline-flex h-8 w-8 items-center justify-center rounded-lg text-sm font-medium transition-colors"
          :class="
            page === currentPage
              ? 'bg-brand-600 text-white'
              : 'text-slate-600 hover:bg-slate-100'
          "
          @click="goTo(page as number)"
        >
          {{ page }}
        </button>
      </template>
      <button
        type="button"
        :disabled="currentPage === totalPages"
        class="inline-flex h-8 w-8 items-center justify-center rounded-lg text-slate-500 hover:bg-slate-100 disabled:opacity-40 disabled:hover:bg-transparent"
        @click="goTo(currentPage + 1)"
      >
        <AppIcon name="arrow-right" :size="14" />
      </button>
    </div>
  </div>
</template>
