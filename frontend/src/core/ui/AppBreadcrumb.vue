<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'

interface BreadcrumbItem {
  label: string
  to?: string
}

const props = withDefaults(
  defineProps<{
    items?: BreadcrumbItem[]
  }>(),
  { items: () => [] }
)

const route = useRoute()

const items = computed<BreadcrumbItem[]>(() => {
  if (props.items.length > 0) return props.items
  const matched = route.matched.filter((r) => r.meta?.breadcrumb)
  const result: BreadcrumbItem[] = []
  for (const record of matched) {
    const crumbs = record.meta.breadcrumb as BreadcrumbItem[]
    if (Array.isArray(crumbs)) {
      for (const crumb of crumbs) {
        result.push({
          label: crumb.label,
          to: crumb.to ? resolveTo(crumb.to) : undefined
        })
      }
    }
  }
  return result
})

function resolveTo(to: string): string {
  if (!to.startsWith('/')) return to
  let resolved = to
  for (const [key, value] of Object.entries(route.params)) {
    if (typeof value === 'string') {
      resolved = resolved.replace(`:${key}`, value)
    }
  }
  return resolved
}
</script>

<template>
  <nav v-if="items.length > 0" aria-label="Breadcrumb" class="mb-4">
    <ol class="flex flex-wrap items-center gap-1 text-sm">
      <li v-for="(item, index) in items" :key="index" class="flex items-center gap-1">
        <span v-if="index > 0" class="text-slate-300">/</span>
        <RouterLink
          v-if="item.to"
          :to="item.to"
          class="text-slate-500 hover:text-slate-700"
        >
          {{ item.label }}
        </RouterLink>
        <span v-else class="font-medium text-slate-800">{{ item.label }}</span>
      </li>
    </ol>
  </nav>
</template>
