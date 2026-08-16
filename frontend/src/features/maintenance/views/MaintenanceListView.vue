<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useMaintenanceStore } from '../store'
import type { MaintenanceRequest } from '../types'

const store = useMaintenanceStore()
const loadFailed = ref(false)

onMounted(() => {
  store.fetchList().catch(() => {
    loadFailed.value = true
  })
})

function categoryLabel(request: MaintenanceRequest): string {
  return request.category.split('_').map((word) => word.charAt(0) + word.slice(1).toLowerCase()).join(' ')
}

function formatVnd(value: string | null): string {
  return value === null ? '—' : `${Number(value).toLocaleString('en-US')} VND`
}

function statusBadgeClass(status: string): string {
  switch (status) {
    case 'COMPLETED':
      return 'bg-emerald-100 text-emerald-700'
    case 'REJECTED':
    case 'CANCELLED':
      return 'bg-red-100 text-red-700'
    case 'IN_PROGRESS':
      return 'bg-blue-100 text-blue-700'
    default:
      return 'bg-slate-100 text-slate-600'
  }
}
</script>

<template>
  <main class="min-h-screen bg-slate-50">
    <div class="mx-auto max-w-5xl px-4 py-8">
      <div class="flex items-center justify-between">
        <div>
          <h1 class="text-2xl font-bold text-slate-800">Maintenance requests</h1>
          <p class="mt-1 text-sm text-slate-500">Track repair requests across your rented rooms.</p>
        </div>
        <RouterLink
          :to="{ name: 'maintenance-new' }"
          class="rounded bg-slate-800 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700"
        >
          New request
        </RouterLink>
      </div>

      <RouterLink to="/me" class="mt-4 inline-block text-sm text-slate-600 hover:underline">&larr; Back to account</RouterLink>

      <p v-if="store.errorMessage" class="mt-4 p-3 bg-red-50 text-red-700 rounded">{{ store.errorMessage }}</p>
      <p v-else-if="loadFailed" class="mt-4 p-3 bg-red-50 text-red-700 rounded">Unable to load requests.</p>
      <p v-else-if="store.loading" class="mt-6 text-slate-500">Loading requests...</p>
      <p v-else-if="store.requests.length === 0" class="mt-6 text-slate-500">No maintenance requests yet.</p>

      <div v-else class="mt-6 overflow-hidden rounded-lg bg-white shadow">
        <table class="min-w-full divide-y divide-slate-200 text-sm">
          <thead class="bg-slate-100 text-left text-xs uppercase text-slate-500">
            <tr>
              <th class="px-4 py-3">Room</th>
              <th class="px-4 py-3">Category</th>
              <th class="px-4 py-3">Priority</th>
              <th class="px-4 py-3">Description</th>
              <th class="px-4 py-3">Status</th>
              <th class="px-4 py-3">Cost</th>
              <th class="px-4 py-3"></th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100">
            <tr v-for="request in store.requests" :key="request.id">
              <td class="px-4 py-3 font-medium text-slate-800">Room #{{ request.roomId }}</td>
              <td class="px-4 py-3 text-slate-600">{{ categoryLabel(request) }}</td>
              <td class="px-4 py-3 text-slate-600 uppercase">{{ request.priority }}</td>
              <td class="max-w-xs truncate px-4 py-3 text-slate-600">{{ request.description }}</td>
              <td class="px-4 py-3">
                <span class="inline-block rounded px-2 py-0.5 text-xs font-medium uppercase" :class="statusBadgeClass(request.status)">
                  {{ request.status }}
                </span>
              </td>
              <td class="px-4 py-3 text-slate-600">{{ formatVnd(request.cost) }}</td>
              <td class="px-4 py-3 text-right whitespace-nowrap">
                <RouterLink :to="{ name: 'maintenance-detail', params: { id: request.id } }" class="text-slate-700 hover:underline">
                  View
                </RouterLink>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>
  </main>
</template>
