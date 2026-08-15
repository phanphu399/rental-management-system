<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { formatVnd } from '@/core/money'
import { useRoomsStore } from '../store'
import type { Room } from '../types'

const route = useRoute()
const store = useRoomsStore()

const buildingId = computed(() => Number(route.params.buildingId))
const loadFailed = ref(false)

onMounted(() => {
  store.fetchRooms(buildingId.value).catch(() => {
    loadFailed.value = true
  })
})

function typeLabel(room: Room): string {
  const labels: Record<string, string> = {
    BEDROOM: 'Bedroom',
    STUDIO: 'Studio',
    APARTMENT: 'Apartment',
    OFFICE: 'Office',
    OTHER: 'Other'
  }
  return labels[room.roomType] ?? room.roomType
}
</script>

<template>
  <main class="min-h-screen bg-slate-50">
    <div class="mx-auto max-w-4xl px-4 py-8">
      <div class="flex items-center justify-between">
        <div>
          <h1 class="text-2xl font-bold text-slate-800">Rooms</h1>
          <p class="mt-1 text-sm text-slate-500">Building #{{ buildingId }}.</p>
        </div>
        <RouterLink
          :to="{ name: 'room-new', params: { buildingId } }"
          class="rounded bg-slate-800 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700"
        >
          Add room
        </RouterLink>
      </div>

      <RouterLink :to="{ name: 'buildings' }" class="mt-4 inline-block text-sm text-slate-600 hover:underline">
        &larr; Back to buildings
      </RouterLink>

      <p v-if="store.errorMessage" class="mt-4 p-3 bg-red-50 text-red-700 rounded">{{ store.errorMessage }}</p>
      <p v-else-if="loadFailed" class="mt-4 p-3 bg-red-50 text-red-700 rounded">Unable to load rooms.</p>
      <p v-else-if="store.loading" class="mt-6 text-slate-500">Loading rooms...</p>
      <p v-else-if="store.rooms.length === 0" class="mt-6 text-slate-500">No rooms in this building yet.</p>

      <div v-else class="mt-6 overflow-hidden rounded-lg bg-white shadow">
        <table class="min-w-full divide-y divide-slate-200 text-sm">
          <thead class="bg-slate-100 text-left text-xs uppercase text-slate-500">
            <tr>
              <th class="px-4 py-3">Code</th>
              <th class="px-4 py-3">Type</th>
              <th class="px-4 py-3">Floor</th>
              <th class="px-4 py-3">Area</th>
              <th class="px-4 py-3">Base price</th>
              <th class="px-4 py-3">Status</th>
              <th class="px-4 py-3"></th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100">
            <tr v-for="room in store.rooms" :key="room.id">
              <td class="px-4 py-3 font-medium text-slate-800">{{ room.roomCode }}</td>
              <td class="px-4 py-3 text-slate-600">{{ typeLabel(room) }}</td>
              <td class="px-4 py-3 text-slate-600">{{ room.floor }}</td>
              <td class="px-4 py-3 text-slate-600">{{ room.area ?? '—' }}</td>
              <td class="px-4 py-3 text-slate-600">{{ formatVnd(room.basePrice) }} VND</td>
              <td class="px-4 py-3">
                <span
                  class="inline-block rounded bg-slate-100 px-2 py-0.5 text-xs font-medium text-slate-600 uppercase"
                >
                  {{ room.status }}
                </span>
              </td>
              <td class="px-4 py-3 text-right whitespace-nowrap space-x-3">
                <RouterLink
                  :to="{ name: 'meters', params: { buildingId, roomId: room.id } }"
                  class="text-slate-700 hover:underline"
                >
                  Meters
                </RouterLink>
                <RouterLink :to="{ name: 'room-edit', params: { id: room.id } }" class="text-slate-700 hover:underline">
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
