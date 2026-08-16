<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { formatVnd } from '@/core/money'
import { listPaymentsByInvoice } from '../api'
import type { Payment } from '../types'

const route = useRoute()
const invoiceId = Number(route.params.id)
const payments = ref<Payment[]>([])
const loading = ref(false)
const loadFailed = ref(false)

onMounted(async () => {
  loading.value = true
  try {
    payments.value = await listPaymentsByInvoice(invoiceId)
  } catch {
    loadFailed.value = true
  } finally {
    loading.value = false
  }
})

function statusTone(status: string): string {
  if (status === 'RECORDED') return 'bg-emerald-50 text-emerald-700'
  return 'bg-red-50 text-red-600'
}
</script>

<template>
  <main class="min-h-screen bg-slate-50">
    <div class="mx-auto max-w-3xl px-4 py-8">
      <h1 class="text-2xl font-bold text-slate-800">Payments for invoice #{{ invoiceId }}</h1>
      <RouterLink :to="{ name: 'invoice-detail', params: { id: invoiceId } }" class="mt-2 inline-block text-sm text-slate-600 hover:underline">
        &larr; Back to invoice
      </RouterLink>

      <p v-if="loadFailed" class="mt-4 p-3 rounded bg-red-50 text-red-700">Unable to load payments.</p>
      <p v-else-if="loading" class="mt-6 text-slate-500">Loading payments...</p>
      <p v-else-if="payments.length === 0" class="mt-6 text-slate-500">No payments have been allocated to this invoice.</p>

      <div v-else class="mt-6 overflow-hidden rounded-lg bg-white shadow">
        <table class="min-w-full divide-y divide-slate-200 text-sm">
          <thead class="bg-slate-100 text-left text-xs uppercase text-slate-500">
            <tr>
              <th class="px-4 py-3">Payment</th>
              <th class="px-4 py-3">Date</th>
              <th class="px-4 py-3">Method</th>
              <th class="px-4 py-3">Status</th>
              <th class="px-4 py-3 text-right">Allocated</th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100">
            <tr v-for="payment in payments" :key="payment.id">
              <td class="px-4 py-3 font-medium text-slate-800">
                <RouterLink :to="{ name: 'payment-detail', params: { id: payment.id } }" class="hover:underline">
                  #{{ payment.id }}
                </RouterLink>
              </td>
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
              <td class="px-4 py-3 text-right text-slate-700">
                {{ formatVnd(payment.allocations.find((a) => a.invoiceId === invoiceId)?.amount ?? '0') }} VND
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>
  </main>
</template>