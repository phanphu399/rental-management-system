<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { formatVnd } from '@/core/money'
import { useBuildingsStore } from '@/features/buildings/store'
import { useReportsStore } from '../store'
import type { DebtRow } from '../types'

const store = useReportsStore()
const buildings = useBuildingsStore()
const loadFailed = ref(false)

const buildingId = ref<number | null>(null)
const overdueOnly = ref(false)

function load(): void {
  loadFailed.value = false
  store
    .loadDebt(buildingId.value ?? undefined, overdueOnly.value)
    .catch(() => {
      loadFailed.value = true
    })
}

onMounted(() => {
  load()
  buildings.fetchBuildings().catch(() => undefined)
})

watch([buildingId, overdueOnly], load)

function sumOutstanding(rows: DebtRow[]): string {
  return rows.reduce((sum, row) => sum + BigInt(row.totalOutstanding || '0'), 0n).toString()
}

function sumOverdue(rows: DebtRow[]): string {
  return rows.reduce((sum, row) => sum + BigInt(row.overdueAmount || '0'), 0n).toString()
}

function buildingName(id: number): string {
  return buildings.buildings.find((building) => building.id === id)?.name ?? `Building #${id}`
}
</script>

<template>
  <main class="min-h-screen bg-slate-50">
    <div class="mx-auto max-w-5xl px-4 py-8">
      <div>
        <h1 class="text-2xl font-bold text-slate-800">Debt report</h1>
        <p class="mt-1 text-sm text-slate-500">
          Derived outstanding and overdue amounts per building (overdue relative to today).
        </p>
      </div>

      <RouterLink to="/reports" class="mt-4 inline-block text-sm text-slate-600 hover:underline">&larr; All reports</RouterLink>

      <div class="mt-6 flex flex-wrap items-end gap-3 rounded-lg bg-white p-4 shadow">
        <label class="flex flex-col text-sm text-slate-600">
          Building
          <select v-model="buildingId" class="mt-1 rounded border border-slate-300 px-2 py-1 text-sm">
            <option :value="null">All buildings</option>
            <option v-for="building in buildings.buildings" :key="building.id" :value="building.id">
              {{ building.name }}
            </option>
          </select>
        </label>
        <label class="flex items-center gap-2 text-sm text-slate-600">
          <input v-model="overdueOnly" type="checkbox" class="rounded" />
          Overdue only
        </label>
      </div>

      <p v-if="store.errorMessage" class="mt-4 p-3 rounded bg-red-50 text-red-700">{{ store.errorMessage }}</p>
      <p v-else-if="loadFailed" class="mt-4 p-3 rounded bg-red-50 text-red-700">Unable to load debt.</p>
      <p v-else-if="store.loading" class="mt-6 text-slate-500">Loading debt...</p>
      <p v-else-if="store.debtRows.length === 0" class="mt-6 text-slate-500">No debt for the selected scope.</p>

      <template v-else>
        <div class="mt-6 flex gap-6 rounded-lg bg-white p-4 shadow">
          <p class="text-sm text-slate-600">
            Total outstanding:
            <b class="text-slate-800">{{ formatVnd(sumOutstanding(store.debtRows)) }} VND</b>
          </p>
          <p class="text-sm text-slate-600">
            Total overdue:
            <b class="text-red-600">{{ formatVnd(sumOverdue(store.debtRows)) }} VND</b>
          </p>
        </div>

        <div class="mt-6 overflow-hidden rounded-lg bg-white shadow">
          <table class="min-w-full divide-y divide-slate-200 text-sm">
            <thead class="bg-slate-100 text-left text-xs uppercase text-slate-500">
              <tr>
                <th class="px-4 py-3">Building</th>
                <th class="px-4 py-3 text-right">Total outstanding</th>
                <th class="px-4 py-3 text-right">Overdue amount</th>
                <th class="px-4 py-3 text-right">Invoices</th>
                <th class="px-4 py-3 text-right">Overdue invoices</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-slate-100">
              <tr v-for="row in store.debtRows" :key="row.buildingId">
                <td class="px-4 py-3 font-medium text-slate-800">{{ buildingName(row.buildingId) }}</td>
                <td class="px-4 py-3 text-right text-slate-600">{{ formatVnd(row.totalOutstanding) }} VND</td>
                <td class="px-4 py-3 text-right text-slate-600">{{ formatVnd(row.overdueAmount) }} VND</td>
                <td class="px-4 py-3 text-right text-slate-600">{{ row.invoiceCount }}</td>
                <td class="px-4 py-3 text-right text-slate-600">{{ row.overdueInvoiceCount }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </template>
    </div>
  </main>
</template>