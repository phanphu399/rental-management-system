<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { formatVnd } from '@/core/money'
import { useBillingStore } from '../store'
import type { Invoice } from '../types'

const store = useBillingStore()
const loadFailed = ref(false)

onMounted(() => {
  // GET /invoices is role-aware: a tenant only ever sees invoices for their
  // own contracts. No filters are offered here (read-only, own scope).
  store.fetchInvoices().catch(() => {
    loadFailed.value = true
  })
})

function statusTone(status: Invoice['status']): string {
  if (status === 'ISSUED') return 'bg-emerald-50 text-emerald-700'
  if (status === 'PARTIALLY_PAID') return 'bg-amber-50 text-amber-700'
  if (status === 'PAID') return 'bg-emerald-50 text-emerald-700'
  if (status === 'CANCELLED') return 'bg-red-50 text-red-600'
  return 'bg-slate-100 text-slate-600'
}
</script>

<template>
  <main class="min-h-screen bg-slate-50">
    <div class="mx-auto max-w-4xl px-4 py-8">
      <div class="flex items-center justify-between">
        <div>
          <h1 class="text-2xl font-bold text-slate-800">My invoices</h1>
          <p class="mt-1 text-sm text-slate-500">Read-only view of invoices for your contracts.</p>
        </div>
      </div>

      <RouterLink to="/me" class="mt-4 inline-block text-sm text-slate-600 hover:underline">&larr; Back to account</RouterLink>

      <p v-if="store.errorMessage" class="mt-4 p-3 bg-red-50 text-red-700 rounded">{{ store.errorMessage }}</p>
      <p v-else-if="loadFailed" class="mt-4 p-3 bg-red-50 text-red-700 rounded">Unable to load invoices.</p>
      <p v-else-if="store.loading" class="mt-6 text-slate-500">Loading invoices...</p>
      <p v-else-if="store.invoices.length === 0" class="mt-6 text-slate-500">No invoices found.</p>

      <div v-else class="mt-6 overflow-hidden rounded-lg bg-white shadow">
        <table class="min-w-full divide-y divide-slate-200 text-sm">
          <thead class="bg-slate-100 text-left text-xs uppercase text-slate-500">
            <tr>
              <th class="px-4 py-3">Id</th>
              <th class="px-4 py-3">Period</th>
              <th class="px-4 py-3">Room</th>
              <th class="px-4 py-3">Status</th>
              <th class="px-4 py-3">Total</th>
              <th class="px-4 py-3">Due date</th>
              <th class="px-4 py-3"></th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100">
            <tr v-for="invoice in store.invoices" :key="invoice.id">
              <td class="px-4 py-3 font-medium text-slate-800">#{{ invoice.id }}</td>
              <td class="px-4 py-3 text-slate-600">{{ invoice.billingPeriod }}</td>
              <td class="px-4 py-3 text-slate-600">Room #{{ invoice.roomId }}</td>
              <td class="px-4 py-3">
                <span class="inline-block rounded px-2 py-0.5 text-xs font-medium uppercase" :class="statusTone(invoice.status)">
                  {{ invoice.status }}
                </span>
              </td>
              <td class="px-4 py-3 text-slate-600">{{ formatVnd(invoice.total) }} VND</td>
              <td class="px-4 py-3 text-slate-600">{{ invoice.dueDate ?? '—' }}</td>
              <td class="px-4 py-3 text-right whitespace-nowrap">
                <RouterLink
                  :to="{ name: 'invoice-detail', params: { id: invoice.id } }"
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