<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { formatVnd } from '@/core/money'
import { listBuildings } from '@/features/buildings/api'
import { useBillingStore } from '../store'
import type { Building } from '@/features/buildings/types'
import type { MeterType } from '../types'

const store = useBillingStore()
const loadFailed = ref(false)

const buildingId = ref<number | undefined>(undefined)
const meterType = ref<MeterType | ''>('')
const buildings = ref<Building[]>([])

const rateBuildingId = ref<number | undefined>(undefined)
const rateMeterType = ref<MeterType>('ELECTRICITY')
const rate = ref('')
const effectiveFrom = ref('')
const submitted = ref(false)

const meterTypeOptions: { value: MeterType | ''; label: string }[] = [
  { value: '', label: 'All types' },
  { value: 'ELECTRICITY', label: 'Electricity' },
  { value: 'WATER', label: 'Water' }
]

function applyFilters(): void {
  store
    .fetchUtilityRates(buildingId.value, meterType.value || undefined)
    .catch(() => {
      loadFailed.value = true
    })
}

async function onSubmit(): Promise<void> {
  if (submitted.value) return
  if (rateBuildingId.value === undefined) return
  submitted.value = true
  try {
    await store.createRate({
      buildingId: rateBuildingId.value,
      meterType: rateMeterType.value,
      rate: rate.value.trim(),
      effectiveFrom: effectiveFrom.value
    })
    rate.value = ''
    effectiveFrom.value = ''
    await applyFilters()
  } catch {
    // error surfaced through store.utilityRateError
  } finally {
    submitted.value = false
  }
}

onMounted(() => {
  applyFilters()
  listBuildings(0, 100)
    .then((page) => {
      buildings.value = page.content
    })
    .catch(() => {
      // building options are non-fatal
    })
})
</script>

<template>
  <main class="min-h-screen bg-slate-50">
    <div class="mx-auto max-w-5xl px-4 py-8">
      <div class="flex items-center justify-between">
        <div>
          <h1 class="text-2xl font-bold text-slate-800">Utility rates</h1>
          <p class="mt-1 text-sm text-slate-500">Append-only per-building rates, versioned by month.</p>
        </div>
      </div>

      <RouterLink to="/invoices" class="mt-4 inline-block text-sm text-slate-600 hover:underline">
        &larr; Back to invoices
      </RouterLink>

      <p v-if="store.utilityRateError" class="mt-4 p-3 bg-red-50 text-red-700 rounded">{{ store.utilityRateError }}</p>
      <p v-else-if="loadFailed" class="mt-4 p-3 bg-red-50 text-red-700 rounded">Unable to load rates.</p>

      <form class="mt-6 rounded-lg bg-white p-6 shadow" @submit.prevent="onSubmit">
        <h2 class="text-sm font-semibold uppercase text-slate-500">Add a rate</h2>
        <div class="mt-3 grid grid-cols-2 gap-4">
          <div>
            <label for="rateBuildingId" class="block text-sm font-medium text-slate-700">Building</label>
            <select id="rateBuildingId" v-model="rateBuildingId" required
              class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none">
              <option :value="undefined" disabled>Select a building</option>
              <option v-for="building in buildings" :key="building.id" :value="building.id">{{ building.name }}</option>
            </select>
          </div>
          <div>
            <label for="rateMeterType" class="block text-sm font-medium text-slate-700">Type</label>
            <select id="rateMeterType" v-model="rateMeterType"
              class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none">
              <option value="ELECTRICITY">Electricity</option>
              <option value="WATER">Water</option>
            </select>
          </div>
          <div>
            <label for="rate" class="block text-sm font-medium text-slate-700">Rate (VND/unit)</label>
            <input id="rate" v-model="rate" type="text" inputmode="decimal" pattern="\d{1,12}(\.\d{1,2})?" required
              class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none" />
          </div>
          <div>
            <label for="effectiveFrom" class="block text-sm font-medium text-slate-700">Effective from</label>
            <input id="effectiveFrom" v-model="effectiveFrom" type="month" required
              class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none" />
          </div>
        </div>
        <div class="mt-4 flex items-center justify-end">
          <button type="submit" :disabled="submitted"
            class="rounded bg-slate-800 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700 disabled:opacity-50">
            {{ submitted ? 'Saving...' : 'Create rate' }}
          </button>
        </div>
      </form>

      <div class="mt-6 flex items-center gap-3">
        <label for="buildingFilter" class="text-sm text-slate-600">Building</label>
        <select id="buildingFilter" v-model="buildingId" @change="applyFilters"
          class="rounded border border-slate-300 px-3 py-1.5 text-sm focus:border-slate-500 focus:outline-none">
          <option :value="undefined">All buildings</option>
          <option v-for="building in buildings" :key="building.id" :value="building.id">{{ building.name }}</option>
        </select>
        <label for="typeFilter" class="text-sm text-slate-600">Type</label>
        <select id="typeFilter" v-model="meterType" @change="applyFilters"
          class="rounded border border-slate-300 px-3 py-1.5 text-sm focus:border-slate-500 focus:outline-none">
          <option v-for="option in meterTypeOptions" :key="option.value" :value="option.value">{{ option.label }}</option>
        </select>
      </div>

      <p v-if="store.utilityRateLoading" class="mt-6 text-slate-500">Loading rates...</p>
      <p v-else-if="store.utilityRates.length === 0" class="mt-6 text-slate-500">No utility rates found.</p>

      <div v-else class="mt-6 overflow-hidden rounded-lg bg-white shadow">
        <table class="min-w-full divide-y divide-slate-200 text-sm">
          <thead class="bg-slate-100 text-left text-xs uppercase text-slate-500">
            <tr>
              <th class="px-4 py-3">Building</th>
              <th class="px-4 py-3">Type</th>
              <th class="px-4 py-3">Rate</th>
              <th class="px-4 py-3">Effective from</th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100">
            <tr v-for="item in store.utilityRates" :key="item.id">
              <td class="px-4 py-3 font-medium text-slate-800">#{{ item.buildingId }}</td>
              <td class="px-4 py-3 text-slate-600">{{ item.meterType }}</td>
              <td class="px-4 py-3 text-slate-600">{{ formatVnd(item.rate) }} VND</td>
              <td class="px-4 py-3 text-slate-600">{{ item.effectiveFrom }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>
  </main>
</template>