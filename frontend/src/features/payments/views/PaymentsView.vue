<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { formatVnd } from '@/core/money'
import { listContracts } from '@/features/contracts/api'
import type { Contract } from '@/features/contracts/types'
import { usePaymentStore } from '../store'

const store = usePaymentStore()
const contracts = ref<Contract[]>([])
const selectedContractId = ref<number | null>(null)
const loadFailed = ref(false)

onMounted(async () => {
  try {
    const result = await listContracts({}, 0, 100)
    contracts.value = result.content
    if (contracts.value.length > 0) {
      selectedContractId.value = contracts.value[0].id
      await store.fetchByContract(selectedContractId.value).catch(() => {})
    }
  } catch {
    loadFailed.value = true
  }
})

async function onSelectContract(): Promise<void> {
  if (selectedContractId.value != null) {
    await store.fetchByContract(selectedContractId.value).catch(() => {})
  }
}

function statusTone(status: string): string {
  if (status === 'RECORDED') return 'bg-emerald-50 text-emerald-700'
  return 'bg-red-50 text-red-600'
}
</script>

<template>
  <main class="min-h-screen bg-slate-50">
    <div class="mx-auto max-w-5xl px-4 py-8">
      <div class="flex items-center justify-between">
        <div>
          <h1 class="text-2xl font-bold text-slate-800">Payments</h1>
          <p class="mt-1 text-sm text-slate-500">Record and review payments per contract.</p>
        </div>
        <RouterLink
          to="/payments/new"
          class="rounded bg-slate-800 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700"
        >
          Record payment
        </RouterLink>
      </div>

      <RouterLink to="/me" class="mt-4 inline-block text-sm text-slate-600 hover:underline">&larr; Back to account</RouterLink>

      <label class="mt-6 block max-w-xs text-sm text-slate-600">
        Contract
        <select
          v-model="selectedContractId"
          class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm text-slate-800"
          @change="onSelectContract"
        >
          <option v-for="contract in contracts" :key="contract.id" :value="contract.id">
            #{{ contract.id }} &middot; Room {{ contract.roomId }} &middot; {{ contract.status }}
          </option>
        </select>
      </label>

      <p v-if="store.errorMessage" class="mt-4 p-3 rounded bg-red-50 text-red-700">{{ store.errorMessage }}</p>
      <p v-else-if="loadFailed" class="mt-4 p-3 rounded bg-red-50 text-red-700">Unable to load contracts.</p>
      <p v-else-if="contracts.length === 0" class="mt-6 text-slate-500">
        No contracts yet. Create a contract before recording payments.
      </p>
      <p v-else-if="store.loading" class="mt-6 text-slate-500">Loading payments...</p>
      <p v-else-if="store.payments.length === 0" class="mt-6 text-slate-500">No payments recorded for this contract.</p>

      <div v-else class="mt-6 overflow-hidden rounded-lg bg-white shadow">
        <table class="min-w-full divide-y divide-slate-200 text-sm">
          <thead class="bg-slate-100 text-left text-xs uppercase text-slate-500">
            <tr>
              <th class="px-4 py-3">Id</th>
              <th class="px-4 py-3">Date</th>
              <th class="px-4 py-3">Method</th>
              <th class="px-4 py-3">Status</th>
              <th class="px-4 py-3">Amount</th>
              <th class="px-4 py-3"></th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100">
            <tr v-for="payment in store.payments" :key="payment.id">
              <td class="px-4 py-3 font-medium text-slate-800">#{{ payment.id }}</td>
              <td class="px-4 py-3 text-slate-600">{{ payment.paymentDate }}</td>
              <td class="px-4 py-3 text-slate-600">{{ payment.method }}</td>
              <td class="px-4 py-3">
                <span
                  class="inline-block rounded px-2 py-0.5 text-xs font-medium uppercase"
                  :class="statusTone(payment.status)"
                >
                  {{ payment.status }}
                </span>
              </td>
              <td class="px-4 py-3 text-slate-600">{{ formatVnd(payment.amount) }} VND</td>
              <td class="px-4 py-3 text-right whitespace-nowrap">
                <RouterLink
                  :to="{ name: 'payment-detail', params: { id: payment.id } }"
                  class="text-slate-700 hover:underline"
                >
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