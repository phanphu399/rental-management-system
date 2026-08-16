<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { formatVnd } from '@/core/money'
import { listBuildings } from '@/features/buildings/api'
import { useBillingStore } from '../store'
import type { Building } from '@/features/buildings/types'

const store = useBillingStore()

const now = new Date()
const defaultMonth = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`
const billingPeriod = ref(defaultMonth)
const buildingId = ref<number | undefined>(undefined)
const buildings = ref<Building[]>([])
const submitted = ref(false)

const result = computed(() => store.lastGenerate)
const hasFailures = computed(() => (result.value?.failed.length ?? 0) > 0)

function currentMonthLabel(): string {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`
}

onMounted(() => {
  listBuildings(0, 100)
    .then((page) => {
      buildings.value = page.content
    })
    .catch(() => {
      // building options are non-fatal
    })
})

async function onSubmit(): Promise<void> {
  if (submitted.value) return
  submitted.value = true
  try {
    await store.generate({
      billingPeriod: billingPeriod.value,
      buildingId: buildingId.value
    })
  } catch {
    // error surfaced through store.errorMessage
  } finally {
    submitted.value = false
  }
}
</script>

<template>
  <main class="min-h-screen bg-slate-50">
    <div class="mx-auto max-w-4xl px-4 py-8">
      <div class="flex items-center justify-between">
        <div>
          <h1 class="text-2xl font-bold text-slate-800">Generate invoices</h1>
          <p class="mt-1 text-sm text-slate-500">Idempotent monthly billing for active contracts.</p>
        </div>
      </div>

      <RouterLink to="/invoices" class="mt-4 inline-block text-sm text-slate-600 hover:underline">
        &larr; Back to invoices
      </RouterLink>

      <p v-if="store.errorMessage" class="mt-4 p-3 bg-red-50 text-red-700 rounded">{{ store.errorMessage }}</p>

      <form class="mt-6 space-y-4 rounded-lg bg-white p-6 shadow" @submit.prevent="onSubmit">
        <div class="grid grid-cols-2 gap-4">
          <div>
            <label for="billingPeriod" class="block text-sm font-medium text-slate-700">Billing period</label>
            <input
              id="billingPeriod"
              v-model="billingPeriod"
              type="month"
              :max="currentMonthLabel()"
              required
              class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none"
            />
          </div>
          <div>
            <label for="buildingId" class="block text-sm font-medium text-slate-700">Building</label>
            <select
              id="buildingId"
              v-model="buildingId"
              class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none"
            >
              <option :value="undefined">All buildings</option>
              <option v-for="building in buildings" :key="building.id" :value="building.id">{{ building.name }}</option>
            </select>
          </div>
        </div>
        <div class="flex items-center justify-end">
          <button
            type="submit"
            :disabled="submitted"
            class="rounded bg-slate-800 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700 disabled:opacity-50"
          >
            {{ submitted ? 'Generating...' : 'Generate' }}
          </button>
        </div>
      </form>

      <template v-if="result">
        <section class="mt-8 rounded-lg bg-white p-6 shadow">
          <h2 class="text-sm font-semibold uppercase text-slate-500">Generated — {{ result.billingPeriod }}</h2>
          <p v-if="result.generated.length === 0" class="mt-2 text-sm text-slate-500">No invoices created.</p>
          <table v-else class="mt-2 min-w-full divide-y divide-slate-200 text-sm">
            <thead class="bg-slate-100 text-left text-xs uppercase text-slate-500">
              <tr>
                <th class="px-4 py-2">Invoice</th>
                <th class="px-4 py-2">Contract</th>
                <th class="px-4 py-2">Room</th>
                <th class="px-4 py-2">Total</th>
                <th class="px-4 py-2"></th>
              </tr>
            </thead>
            <tbody class="divide-y divide-slate-100">
              <tr v-for="summary in result.generated" :key="summary.id">
                <td class="px-4 py-2 font-medium text-slate-800">#{{ summary.id }}</td>
                <td class="px-4 py-2 text-slate-600">#{{ summary.contractId }}</td>
                <td class="px-4 py-2 text-slate-600">Room #{{ summary.roomId }}</td>
                <td class="px-4 py-2 text-slate-600">{{ formatVnd(summary.total) }} VND</td>
                <td class="px-4 py-2 text-right">
                  <RouterLink
                    :to="{ name: 'invoice-detail', params: { id: summary.id } }"
                    class="text-slate-700 hover:underline"
                  >
                    View
                  </RouterLink>
                </td>
              </tr>
            </tbody>
          </table>
        </section>

        <section class="mt-6 rounded-lg bg-white p-6 shadow">
          <h2 class="text-sm font-semibold uppercase text-slate-500">Skipped</h2>
          <p v-if="result.skipped.length === 0" class="mt-2 text-sm text-slate-500">Nothing skipped.</p>
          <ul v-else class="mt-2 space-y-1 text-sm text-slate-600">
            <li v-for="(skip, index) in result.skipped" :key="`${skip.contractId}-${index}`">
              Contract #{{ skip.contractId }}, room #{{ skip.roomId }} — {{ skip.reason }}
            </li>
          </ul>
        </section>

        <section class="mt-6 rounded-lg bg-white p-6 shadow">
          <h2 class="text-sm font-semibold uppercase text-slate-500">Failed</h2>
          <p v-if="result.failed.length === 0" class="mt-2 text-sm text-slate-500">Nothing failed.</p>
          <ul v-else class="mt-2 space-y-1 text-sm">
            <li
              v-for="(fail, index) in result.failed"
              :key="`${fail.contractId}-${index}`"
              class="rounded bg-red-50 p-2 text-red-700"
            >
              <span class="font-medium">Contract #{{ fail.contractId }}, room #{{ fail.roomId }}</span>
              <span v-if="fail.code === 'BILLING_DATA_INCOMPLETE'" class="ml-2 font-semibold">
                — Billing data incomplete
              </span>
              <span v-else class="ml-2">— {{ fail.code }}</span>
              <p class="mt-1 text-red-600">{{ fail.message }}</p>
            </li>
          </ul>
        </section>
      </template>
    </div>
  </main>
</template>