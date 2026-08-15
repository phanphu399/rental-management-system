<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useBuildingsStore } from '../store'

const router = useRouter()
const store = useBuildingsStore()

const loadFailed = ref(false)

onMounted(() => {
  store.fetchBuildings().catch(() => {
    loadFailed.value = true
  })
})

function buildingAddress(building: { addressLine1: string; ward: string; district: string; city: string }): string {
  return [building.addressLine1, building.ward, building.district, building.city].filter(Boolean).join(', ')
}
</script>

<template>
  <main class="min-h-screen bg-slate-50">
    <div class="mx-auto max-w-4xl px-4 py-8">
      <div class="flex items-center justify-between">
        <div>
          <h1 class="text-2xl font-bold text-slate-800">Buildings</h1>
          <p class="mt-1 text-sm text-slate-500">Manage your buildings and their rooms.</p>
        </div>
        <RouterLink
          :to="{ name: 'building-new' }"
          class="rounded bg-slate-800 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700"
        >
          Add building
        </RouterLink>
      </div>

      <p v-if="store.errorMessage" class="mt-4 p-3 bg-red-50 text-red-700 rounded">
        {{ store.errorMessage }}
      </p>
      <p v-else-if="loadFailed" class="mt-4 p-3 bg-red-50 text-red-700 rounded">Unable to load buildings.</p>
      <p v-else-if="store.loading" class="mt-6 text-slate-500">Loading buildings...</p>
      <p v-else-if="store.buildings.length === 0" class="mt-6 text-slate-500">
        No buildings yet. Add your first building.
      </p>

      <div v-else class="mt-6 overflow-hidden rounded-lg bg-white shadow">
        <table class="min-w-full divide-y divide-slate-200 text-sm">
          <thead class="bg-slate-100 text-left text-xs uppercase text-slate-500">
            <tr>
              <th class="px-4 py-3">Name</th>
              <th class="px-4 py-3">Address</th>
              <th class="px-4 py-3">Status</th>
              <th class="px-4 py-3"></th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100">
            <tr v-for="building in store.buildings" :key="building.id">
              <td class="px-4 py-3 font-medium text-slate-800">{{ building.name }}</td>
              <td class="px-4 py-3 text-slate-600">{{ buildingAddress(building) }}</td>
              <td class="px-4 py-3">
                <span
                  class="inline-block rounded bg-slate-100 px-2 py-0.5 text-xs font-medium text-slate-600 uppercase"
                >
                  {{ building.status }}
                </span>
              </td>
              <td class="px-4 py-3 text-right whitespace-nowrap">
                <RouterLink :to="{ name: 'rooms', params: { buildingId: building.id } }" class="text-slate-700 hover:underline">
                  Rooms
                </RouterLink>
                <span class="mx-2 text-slate-300">|</span>
                <RouterLink :to="{ name: 'building-edit', params: { id: building.id } }" class="text-slate-700 hover:underline">
                  Edit
                </RouterLink>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>
  </main>
</template>
