<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { formatVnd } from '@/core/money'
import { usePaymentStore } from '../store'

const store = usePaymentStore()
const loadFailed = ref(false)

onMounted(() => {
  // /debt is role-aware, so a tenant only ever sees their own contracts' debt.
  store.fetchDebt().catch(() => {
    loadFailed.value = true
  })
})
</script>

<template>
  <main class="min-h-screen bg-slate-50">
    <div class="mx-auto max-w-4xl px-4 py-8">
      <h1 class="text-2xl font-bold text-slate-800">My payments</h1>
      <p class="mt-1 text-sm text-slate-500">Outstanding balances for your contracts.</p>
      <RouterLink to="/me" class="mt-4 inline-block text-sm text-slate-600 hover:underline">&larr; Back to account</RouterLink>

      <p v-if="store.debtError" class="mt-4 p-3 rounded bg-red-50 text-red-700">{{ store.debtError }}</p>
      <p v-else-if="loadFailed" class="mt-4 p-3 rounded bg-red-50 text-red-700">Unable to load payments.</p>
      <p v-else-if="store.debtLoading" class="mt-6 text-slate-500">Loading payments...</p>
      <p v-else-if="store.debt.length === 0" class="mt-6 text-slate-500">You have no outstanding balances.</p>

      <div v-for="contract in store.debt" :key="contract.contractId" class="mt-6 overflow-hidden rounded-lg bg-white shadow">
        <div class="flex items-center justify-between border-b border-slate-200 px-4 py-3">
          <h2 class="text-sm font-semibold text-slate-800">Contract #{{ contract.contractId }}</h2>
          <span class="text-sm text-slate-600">
            Outstanding: <b>{{ formatVnd(contract.totalOutstanding) }} VND</b>
          </span>
        </div>
        <table class="min-w-full divide-y divide-slate-200 text-sm">
          <thead class="bg-slate-100 text-left text-xs uppercase text-slate-500">
            <tr>
              <th class="px-4 py-3">Invoice</th>
              <th class="px-4 py-3">Period</th>
              <th class="px-4 py-3">Due date</th>
              <th class="px-4 py-3">Status</th>
              <th class="px-4 py-3 text-right">Total</th>
              <th class="px-4 py-3 text-right">Outstanding</th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100">
            <tr v-for="invoice in contract.invoices" :key="invoice.invoiceId">
              <td class="px-4 py-3 font-medium text-slate-800">
                <RouterLink
                  :to="{ name: 'invoice-detail', params: { id: invoice.invoiceId } }"
                  class="hover:underline"
                >
                  #{{ invoice.invoiceId }}
                </RouterLink>
              </td>
              <td class="px-4 py-3 text-slate-600">{{ invoice.billingPeriod }}</td>
              <td class="px-4 py-3 text-slate-600">
                {{ invoice.dueDate }}
                <span v-if="invoice.overdue" class="ml-1 text-xs font-medium text-red-600">overdue</span>
              </td>
              <td class="px-4 py-3 text-slate-600">{{ invoice.status }}</td>
              <td class="px-4 py-3 text-right text-slate-600">{{ formatVnd(invoice.total) }} VND</td>
              <td class="px-4 py-3 text-right font-medium text-slate-800">{{ formatVnd(invoice.outstanding) }} VND</td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>
  </main>
</template>