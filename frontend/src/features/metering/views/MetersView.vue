<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useMeteringStore } from '../store'
import type { Meter } from '../types'

const route = useRoute()
const router = useRouter()
const store = useMeteringStore()

const buildingId = computed(() => Number(route.params.buildingId))
const roomId = computed(() => Number(route.params.roomId))
const loadFailed = ref(false)

onMounted(() => {
  store.fetchMeters(roomId.value).catch(() => {
    loadFailed.value = true
  })
})

function meterTypeLabel(meter: Meter): string {
  return meter.meterType === 'ELECTRICITY' ? 'Electricity' : 'Water'
}

function readingLink(meter: Meter) {
  return { name: 'readings', params: { buildingId: buildingId.value, roomId: roomId.value, id: meter.id } }
}

async function onDelete(meter: Meter): Promise<void> {
  if (!window.confirm(`Delete meter ${meter.serialNumber}?`)) return
  try {
    await store.remove(meter.id)
    await store.fetchMeters(roomId.value)
  } catch {
    // error surfaced through store.errorMessage
  }
}
</script>

<template>
  <main class="min-h-screen bg-slate-50">
    <div class="mx-auto max-w-4xl px-4 py-8">
      <div class="flex items-center justify-between">
        <div>
          <h1 class="text-2xl font-bold text-slate-800">Meters</h1>
          <p class="mt-1 text-sm text-slate-500">Room #{{ roomId }}.</p>
        </div>
        <RouterLink
          :to="{ name: 'meter-new', params: { buildingId, roomId } }"
          class="rounded bg-slate-800 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700"
        >
          Add meter
        </RouterLink>
      </div>

      <RouterLink
        :to="{ name: 'rooms', params: { buildingId } }"
        class="mt-4 inline-block text-sm text-slate-600 hover:underline"
      >
        &larr; Back to rooms
      </RouterLink>

      <p v-if="store.errorMessage" class="mt-4 p-3 bg-red-50 text-red-700 rounded">{{ store.errorMessage }}</p>
      <p v-else-if="loadFailed" class="mt-4 p-3 bg-red-50 text-red-700 rounded">Unable to load meters.</p>
      <p v-else-if="store.loading" class="mt-6 text-slate-500">Loading meters...</p>
      <p v-else-if="store.meters.length === 0" class="mt-6 text-slate-500">No meters for this room yet.</p>

      <div v-else class="mt-6 overflow-hidden rounded-lg bg-white shadow">
        <table class="min-w-full divide-y divide-slate-200 text-sm">
          <thead class="bg-slate-100 text-left text-xs uppercase text-slate-500">
            <tr>
              <th class="px-4 py-3">Type</th>
              <th class="px-4 py-3">Serial</th>
              <th class="px-4 py-3">Installed</th>
              <th class="px-4 py-3">Removed</th>
              <th class="px-4 py-3">Status</th>
              <th class="px-4 py-3"></th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100">
            <tr v-for="meter in store.meters" :key="meter.id">
              <td class="px-4 py-3 font-medium text-slate-800">{{ meterTypeLabel(meter) }}</td>
              <td class="px-4 py-3 text-slate-600">{{ meter.serialNumber }}</td>
              <td class="px-4 py-3 text-slate-600">{{ meter.installedAt }}</td>
              <td class="px-4 py-3 text-slate-600">{{ meter.removedAt ?? '—' }}</td>
              <td class="px-4 py-3">
                <span
                  class="inline-block rounded bg-slate-100 px-2 py-0.5 text-xs font-medium text-slate-600 uppercase"
                >
                  {{ meter.status }}
                </span>
              </td>
              <td class="px-4 py-3 text-right whitespace-nowrap space-x-3">
                <RouterLink :to="readingLink(meter)" class="text-slate-700 hover:underline">Readings</RouterLink>
                <RouterLink
                  :to="{ name: 'meter-edit', params: { buildingId, roomId, id: meter.id } }"
                  class="text-slate-700 hover:underline"
                >
                  Edit
                </RouterLink>
                <RouterLink
                  v-if="meter.status === 'ACTIVE'"
                  :to="{ name: 'meter-replace', params: { buildingId, roomId, id: meter.id } }"
                  class="text-slate-700 hover:underline"
                >
                  Replace
                </RouterLink>
                <button v-if="meter.status === 'ACTIVE'" type="button" class="text-red-600 hover:underline" @click="onDelete(meter)">
                  Delete
                </button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>
  </main>
</template>
