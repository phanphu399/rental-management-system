<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { useBuildingsStore } from '@/features/buildings/store'
import { useAiStore } from '../store'
import type { MeterType } from '../types'

const store = useAiStore()
const buildings = useBuildingsStore()
const loadFailed = ref(false)

const now = new Date()
const toDefault = `${now.getUTCFullYear()}-${String(now.getUTCMonth() + 1).padStart(2, '0')}`
const fromDate = new Date(Date.UTC(now.getUTCFullYear(), now.getUTCMonth() - 11, 1))
const fromDefault = `${fromDate.getUTCFullYear()}-${String(fromDate.getUTCMonth() + 1).padStart(2, '0')}`

const from = ref(fromDefault)
const to = ref(toDefault)
const buildingId = ref<number | null>(null)
const meterType = ref<MeterType | ''>('')

function load(): void {
  loadFailed.value = false
  if (buildingId.value == null) return
  store.loadConsumption(buildingId.value, from.value || undefined, to.value || undefined, meterType.value || undefined)
    .catch(() => { loadFailed.value = true })
}

onMounted(() => { buildings.fetchBuildings().catch(() => undefined); load() })
watch([from, to, buildingId, meterType], load)
</script>

<template>
  <main class="min-h-screen bg-slate-50">
    <div class="mx-auto max-w-5xl px-4 py-8">
      <h1 class="text-2xl font-bold text-slate-800">Consumption Analysis</h1>
      <p class="mt-1 text-sm text-slate-500">Room-level consumption from FINAL meter readings.</p>
      <RouterLink to="/ai" class="mt-4 inline-block text-sm text-slate-600 hover:underline">Back to AI</RouterLink>

      <div class="mt-6 flex flex-wrap items-end gap-3 rounded-lg bg-white p-4 shadow">
        <label class="text-sm">
          Building
          <select v-model.number="buildingId" class="mt-1 block rounded border border-slate-300 px-2 py-1 text-sm">
            <option :value="null" disabled>Select...</option>
            <option v-for="building in buildings.buildings" :key="building.id" :value="building.id">
              {{ building.name }}
            </option>
          </select>
        </label>
        <label class="text-sm">
          From
          <input v-model="from" type="month" class="mt-1 block rounded border border-slate-300 px-2 py-1 text-sm">
        </label>
        <label class="text-sm">
          To
          <input v-model="to" type="month" class="mt-1 block rounded border border-slate-300 px-2 py-1 text-sm">
        </label>
        <label class="text-sm">
          Meter type
          <select v-model="meterType" class="mt-1 block rounded border border-slate-300 px-2 py-1 text-sm">
            <option value="">All</option>
            <option value="ELECTRICITY">Electricity</option>
            <option value="WATER">Water</option>
          </select>
        </label>
      </div>

      <p v-if="store.errorMessage" class="mt-4 rounded bg-red-50 p-3 text-red-700">{{ store.errorMessage }}</p>
      <p v-else-if="loadFailed" class="mt-4 rounded bg-red-50 p-3 text-red-700">Unable to load consumption.</p>
      <p v-else-if="store.loading" class="mt-6 text-slate-500">Loading consumption...</p>
      <p v-else-if="store.consumptionRows.length === 0" class="mt-6 text-slate-500">No consumption rows for this building and range.</p>

      <div v-else class="mt-6 overflow-hidden rounded-lg bg-white shadow">
        <table class="min-w-full divide-y divide-slate-200 text-sm">
          <thead class="bg-slate-100 text-left text-xs uppercase text-slate-500">
            <tr>
              <th class="px-4 py-3">Room</th>
              <th class="px-4 py-3 text-right">Consumption</th>
              <th class="px-4 py-3 text-right">Readings</th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100">
            <tr v-for="row in store.consumptionRows" :key="row.roomId">
              <td class="px-4 py-3 font-medium text-slate-800">{{ row.roomCode ?? `Room #${row.roomId}` }}</td>
              <td class="px-4 py-3 text-right text-slate-600">{{ row.totalConsumption }}</td>
              <td class="px-4 py-3 text-right text-slate-600">{{ row.readingCount }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>
  </main>
</template>