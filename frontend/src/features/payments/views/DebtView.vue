<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { formatVnd } from '@/core/money'
import { usePaymentStore } from '../store'

const store = usePaymentStore()
const loadFailed = ref(false)

onMounted(() => {
  store.fetchDebt().catch(() => {
    loadFailed.value = true
  })
})

function overdueBadge(overdue: boolean): string {
  return overdue ? 'text-red-600' : 'text-emerald-600'
}
</script>

<template>
  <main class="min-h-screen bg-slate-50">
    <div class="mx-auto max-w-5xl px-4 py-8">
      <div class="flex items-center justify-between">
        <div>
          <h1 class="text-2xl font-bold text-slate-800">Debt overview</h1>
          <p class="mt-1 text-sm text-slate-500">
            Derived outstanding balances per contract (overdue relative to today).
          </p>
        </div>
        <RouterLink
          to="/payments/new"
          class="rounded bg-slate-800 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700"
        >
          Record payment
        </RouterLink>
      </div>

      <RouterLink to="/me" class="mt-4 inline-block text-sm text-slate-600 hover:underline">&larr; Back to account</RouterLink>

      <p v-if="store.debtError" class="mt-4 p-3 rounded bg-red-50 text-red-700">{{ store.debtError }}</p>
      <p v-else-if="loadFailed" class="mt-4 p-3 rounded bg-red-50 text-red-700">Unable to load debt.</p>
      <p v-else-if="store.debtLoading" class="mt-6 text-slate-500">Loading debt...</p>
      <p v-else-if="store.debt.length === 0" class="mt-6 text-slate-500">No outstanding debt.</p>

      <div v-for="contract in store.debt" :key="contract.contractId" class="mt-6 overflow-hidden rounded-lg bg-white shadow">
        <div class="flex items-center justify-between border-b border-slate-200 px-4 py-3">
          <h2 class="text-sm font-semibold text-slate-800">Contract #{{ contract.contractId }}</h2>
          <div class="text-sm">
            <span class="text-slate-600">Outstanding: <b>{{ formatVnd(contract.totalOutstanding) }} VND</b></span>
            <span class="ml-4 text-slate-600">
              Overdue: <b :class="overdueBadge(Number(contract.overdueAmount) > 0)">{{ formatVnd(contract.overdueAmount) }} VND</b>
            </span>
          </div>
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