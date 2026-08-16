<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useBuildingsStore } from '@/features/buildings/store'
import { useReportsStore } from '../store'
import type { OccupancyRow } from '../types'

const store = useReportsStore()
const buildings = useBuildingsStore()
const loadFailed = ref(false)

const now = new Date()
const toDefault = `${now.getUTCFullYear()}-${String(now.getUTCMonth() + 1).padStart(2, '0')}`
const fromDate = new Date(Date.UTC(now.getUTCFullYear(), now.getUTCMonth() - 11, 1))
const fromDefault = `${fromDate.getUTCFullYear()}-${String(fromDate.getUTCMonth() + 1).padStart(2, '0')}`

const from = ref(fromDefault)
const to = ref(toDefault)
const buildingId = ref<number | null>(null)

function load(): void {
  loadFailed.value = false
  store
    .loadOccupancy(from.value || undefined, to.value || undefined, buildingId.value ?? undefined)
    .catch(() => {
      loadFailed.value = true
    })
}

onMounted(() => {
  load()
  buildings.fetchBuildings().catch(() => undefined)
})

watch([from, to, buildingId], load)

const latest = computed<OccupancyRow | null>(() => store.occupancyRows[store.occupancyRows.length - 1] ?? null)

function percent(rate: number): string {
  return `${Math.round(rate * 100)}%`
}
</script>

<template>
  <main class="min-h-screen bg-slate-50">
    <div class="mx-auto max-w-5xl px-4 py-8">
      <div>
        <h1 class="text-2xl font-bold text-slate-800">Occupancy report</h1>
        <p class="mt-1 text-sm text-slate-500">
          Monthly snapshot: a room is occupied when a contract overlaps the month.
        </p>
      </div>

      <RouterLink to="/reports" class="mt-4 inline-block text-sm text-slate-600 hover:underline">&larr; All reports</RouterLink>

      <div class="mt-6 flex flex-wrap items-end gap-3 rounded-lg bg-white p-4 shadow">
        <label class="flex flex-col text-sm text-slate-600">
          From
          <input v-model="from" type="month" class="mt-1 rounded border border-slate-300 px-2 py-1 text-sm" />
        </label>
        <label class="flex flex-col text-sm text-slate-600">
          To
          <input v-model="to" type="month" class="mt-1 rounded border border-slate-300 px-2 py-1 text-sm" />
        </label>
        <label class="flex flex-col text-sm text-slate-600">
          Building
          <select v-model="buildingId" class="mt-1 rounded border border-slate-300 px-2 py-1 text-sm">
            <option :value="null">All buildings</option>
            <option v-for="building in buildings.buildings" :key="building.id" :value="building.id">
              {{ building.name }}
            </option>
          </select>
        </label>
      </div>

      <p v-if="store.errorMessage" class="mt-4 p-3 rounded bg-red-50 text-red-700">{{ store.errorMessage }}</p>
      <p v-else-if="loadFailed" class="mt-4 p-3 rounded bg-red-50 text-red-700">Unable to load occupancy.</p>
      <p v-else-if="store.loading" class="mt-6 text-slate-500">Loading occupancy...</p>
      <p v-else-if="store.occupancyRows.length === 0" class="mt-6 text-slate-500">No occupancy rows in this range.</p>

      <template v-else>
        <div v-if="latest" class="mt-6 flex gap-6 rounded-lg bg-white p-4 shadow">
          <p class="text-sm text-slate-600">
            Latest ({{ latest.billingPeriod }}):
            <b class="text-slate-800">{{ latest.occupiedRooms }} / {{ latest.totalRooms }} rooms</b>
          </p>
          <p class="text-sm text-slate-600">
            Occupancy rate:
            <b class="text-slate-800">{{ percent(latest.occupancyRate) }}</b>
          </p>
        </div>

        <div class="mt-6 overflow-hidden rounded-lg bg-white shadow">
          <table class="min-w-full divide-y divide-slate-200 text-sm">
            <thead class="bg-slate-100 text-left text-xs uppercase text-slate-500">
              <tr>
                <th class="px-4 py-3">Period</th>
                <th class="px-4 py-3 text-right">Occupied rooms</th>
                <th class="px-4 py-3 text-right">Total rooms</th>
                <th class="px-4 py-3 text-right">Occupancy rate</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-slate-100">
              <tr v-for="row in store.occupancyRows" :key="row.billingPeriod">
                <td class="px-4 py-3 font-medium text-slate-800">{{ row.billingPeriod }}</td>
                <td class="px-4 py-3 text-right text-slate-600">{{ row.occupiedRooms }}</td>
                <td class="px-4 py-3 text-right text-slate-600">{{ row.totalRooms }}</td>
                <td class="px-4 py-3 text-right text-slate-600">{{ percent(row.occupancyRate) }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </template>
    </div>
  </main>
</template>