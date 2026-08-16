<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { formatVnd } from '@/core/money'
import { usePaymentStore } from '../store'

const store = usePaymentStore()
const route = useRoute()
const paymentId = Number(route.params.id)
const reverseReason = ref('')
const reverseFormError = ref<string | null>(null)
const loadFailed = ref(false)

onMounted(() => {
  store.fetchPayment(paymentId).catch(() => {
    loadFailed.value = true
  })
})

const payment = computed(() => store.currentPayment)

function statusTone(status: string): string {
  if (status === 'RECORDED') return 'bg-emerald-50 text-emerald-700'
  return 'bg-red-50 text-red-600'
}

async function onReverse(): Promise<void> {
  reverseFormError.value = null
  if (!reverseReason.value.trim()) {
    reverseFormError.value = 'A reason is required to reverse a payment.'
    return
  }
  try {
    await store.reverse(paymentId, reverseReason.value.trim())
    reverseReason.value = ''
  } catch (error) {
    reverseFormError.value = store.currentError ?? 'Unable to reverse the payment.'
  }
}
</script>

<template>
  <main class="min-h-screen bg-slate-50">
    <div class="mx-auto max-w-3xl px-4 py-8">
      <h1 class="text-2xl font-bold text-slate-800">Payment #{{ paymentId }}</h1>
      <RouterLink to="/payments" class="mt-2 inline-block text-sm text-slate-600 hover:underline">&larr; Back to payments</RouterLink>

      <p v-if="store.currentError" class="mt-4 p-3 rounded bg-red-50 text-red-700">{{ store.currentError }}</p>
      <p v-else-if="loadFailed" class="mt-4 p-3 rounded bg-red-50 text-red-700">Unable to load payment.</p>
      <p v-else-if="store.currentLoading" class="mt-6 text-slate-500">Loading payment...</p>

      <template v-else-if="payment">
        <div class="mt-6 rounded-lg bg-white p-6 shadow">
          <div class="flex items-center justify-between">
            <div>
              <p class="text-sm text-slate-500">Amount</p>
              <p class="text-2xl font-bold text-slate-800">{{ formatVnd(payment.amount) }} VND</p>
            </div>
            <span
              class="inline-block rounded px-2 py-0.5 text-xs font-medium uppercase"
              :class="statusTone(payment.status)"
            >
              {{ payment.status }}
            </span>
          </div>
          <dl class="mt-4 grid grid-cols-2 gap-3 text-sm">
            <div><dt class="text-slate-500">Contract</dt><dd class="text-slate-800">#{{ payment.contractId }}</dd></div>
            <div><dt class="text-slate-500">Payment date</dt><dd class="text-slate-800">{{ payment.paymentDate }}</dd></div>
            <div><dt class="text-slate-500">Method</dt><dd class="text-slate-800">{{ payment.method }}</dd></div>
            <div><dt class="text-slate-500">Recorded at</dt><dd class="text-slate-800">{{ payment.createdAt }}</dd></div>
            <div><dt class="text-slate-500">Reference</dt><dd class="text-slate-800">{{ payment.reference ?? '—' }}</dd></div>
            <div><dt class="text-slate-500">Notes</dt><dd class="text-slate-800">{{ payment.notes ?? '—' }}</dd></div>
            <template v-if="payment.status === 'REVERSED'">
              <div><dt class="text-slate-500">Reversed at</dt><dd class="text-slate-800">{{ payment.reversedAt }}</dd></div>
              <div><dt class="text-slate-500">Reversal reason</dt><dd class="text-slate-800">{{ payment.reversalReason }}</dd></div>
            </template>
          </dl>
        </div>

        <div class="mt-6 rounded-lg bg-white p-6 shadow">
          <h2 class="text-sm font-semibold uppercase text-slate-500">Allocations</h2>
          <table class="mt-2 min-w-full divide-y divide-slate-200 text-sm">
            <thead class="text-left text-xs uppercase text-slate-500">
              <tr><th class="py-2 pr-4">Invoice</th><th class="py-2 pr-4">Amount</th></tr>
            </thead>
            <tbody class="divide-y divide-slate-100">
              <tr v-for="allocation in payment.allocations" :key="allocation.id">
                <td class="py-2 pr-4 text-slate-700">
                  <RouterLink
                    :to="{ name: 'invoice-detail', params: { id: allocation.invoiceId } }"
                    class="hover:underline"
                  >
                    #{{ allocation.invoiceId }}
                  </RouterLink>
                </td>
                <td class="py-2 pr-4 text-slate-700">{{ formatVnd(allocation.amount) }} VND</td>
              </tr>
            </tbody>
          </table>
        </div>

        <div v-if="payment.status === 'RECORDED'" class="mt-6 rounded-lg bg-white p-6 shadow">
          <h2 class="text-sm font-semibold uppercase text-slate-500">Reverse payment</h2>
          <p class="mt-1 text-sm text-slate-500">
            Reversing restores the invoice balances and keeps the original ledger rows.
          </p>
          <form class="mt-3 flex gap-3" @submit.prevent="onReverse">
            <input
              v-model="reverseReason"
              type="text"
              placeholder="Reason (required)"
              class="flex-1 rounded border border-slate-300 px-3 py-2 text-sm text-slate-800"
            />
            <button type="submit" class="rounded bg-red-700 px-4 py-2 text-sm font-medium text-white hover:bg-red-600">
              Reverse
            </button>
          </form>
          <p v-if="reverseFormError" class="mt-2 text-sm text-red-700">{{ reverseFormError }}</p>
        </div>
      </template>
    </div>
  </main>
</template>