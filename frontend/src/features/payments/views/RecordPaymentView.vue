<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { formatVnd } from '@/core/money'
import { listContracts } from '@/features/contracts/api'
import type { Contract } from '@/features/contracts/types'
import { listInvoicesByContract } from '@/features/billing/api'
import type { Invoice } from '@/features/billing/types'
import { usePaymentStore } from '../store'
import type { PaymentMethod } from '../types'

const AMOUNT_PATTERN = /^\d{1,12}(\.\d{1,2})?$/

const store = usePaymentStore()
const router = useRouter()

const contracts = ref<Contract[]>([])
const contractId = ref<number | null>(null)
const invoices = ref<Invoice[]>([])
const selectedInvoiceIds = ref<number[]>([])

const amount = ref('')
const method = ref<PaymentMethod>('CASH')
const paymentDate = ref(new Date().toISOString().slice(0, 10))
const reference = ref('')
const notes = ref('')
const formError = ref<string | null>(null)
const loadFailed = ref(false)

onMounted(async () => {
  try {
    const result = await listContracts({}, 0, 100)
    contracts.value = result.content
    if (contracts.value.length > 0) {
      contractId.value = contracts.value[0].id
      await loadOutstandingInvoices()
    }
  } catch {
    loadFailed.value = true
  }
})

watch(contractId, async (id) => {
  selectedInvoiceIds.value = []
  if (id != null) {
    await loadOutstandingInvoices()
  }
})

async function loadOutstandingInvoices(): Promise<void> {
  invoices.value = []
  if (contractId.value == null) return
  try {
    const result = await listInvoicesByContract(contractId.value, 0, 100)
    invoices.value = result.content.filter(
      (invoice) => invoice.status === 'ISSUED' || invoice.status === 'PARTIALLY_PAID'
    )
  } catch {
    formError.value = 'Unable to load invoices for the selected contract.'
  }
}

function toggleInvoice(id: number): void {
  const index = selectedInvoiceIds.value.indexOf(id)
  if (index >= 0) selectedInvoiceIds.value.splice(index, 1)
  else selectedInvoiceIds.value.push(id)
}

async function onSubmit(): Promise<void> {
  formError.value = null
  if (contractId.value == null) {
    formError.value = 'Select a contract.'
    return
  }
  if (!AMOUNT_PATTERN.test(amount.value) || Number(amount.value) <= 0) {
    formError.value = 'Amount must be a positive number (whole VND recommended).'
    return
  }
  if (!paymentDate.value) {
    formError.value = 'Select a payment date.'
    return
  }
  try {
    const payment = await store.record({
      contractId: contractId.value,
      amount: amount.value,
      method: method.value,
      paymentDate: paymentDate.value,
      reference: reference.value.trim() || undefined,
      notes: notes.value.trim() || undefined,
      invoiceIds: selectedInvoiceIds.value.length > 0 ? selectedInvoiceIds.value : undefined
    })
    await router.push({ name: 'payment-detail', params: { id: payment.id } })
  } catch (error) {
    formError.value = store.recordingError ?? 'Unable to record the payment.'
  }
}
</script>

<template>
  <main class="min-h-screen bg-slate-50">
    <div class="mx-auto max-w-xl px-4 py-8">
      <h1 class="text-2xl font-bold text-slate-800">Record payment</h1>
      <p class="mt-1 text-sm text-slate-500">Payments are contract-scoped and fully allocated.</p>
      <RouterLink to="/payments" class="mt-4 inline-block text-sm text-slate-600 hover:underline">&larr; Back to payments</RouterLink>

      <form class="mt-6 space-y-4 rounded-lg bg-white p-6 shadow" @submit.prevent="onSubmit">
        <label class="block text-sm text-slate-600">
          Contract
          <select
            v-model="contractId"
            class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm text-slate-800"
          >
            <option v-for="contract in contracts" :key="contract.id" :value="contract.id">
              #{{ contract.id }} &middot; Room {{ contract.roomId }}
            </option>
          </select>
        </label>

        <label class="block text-sm text-slate-600">
          Amount (VND)
          <input
            v-model="amount"
            type="text"
            inputmode="decimal"
            placeholder="2500000"
            class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm text-slate-800"
          />
        </label>

        <div class="grid grid-cols-2 gap-4">
          <label class="block text-sm text-slate-600">
            Method
            <select v-model="method" class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm text-slate-800">
              <option value="CASH">Cash</option>
              <option value="BANK_TRANSFER">Bank transfer</option>
              <option value="E_WALLET">E-wallet</option>
            </select>
          </label>
          <label class="block text-sm text-slate-600">
            Payment date
            <input
              v-model="paymentDate"
              type="date"
              class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm text-slate-800"
            />
          </label>
        </div>

        <label class="block text-sm text-slate-600">
          Reference
          <input
            v-model="reference"
            type="text"
            placeholder="e.g. transfer slip number"
            class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm text-slate-800"
          />
        </label>

        <label class="block text-sm text-slate-600">
          Notes
          <textarea
            v-model="notes"
            rows="2"
            class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm text-slate-800"
          />
        </label>

        <fieldset class="rounded border border-slate-200 p-3">
          <legend class="px-1 text-xs uppercase text-slate-500">
            Allocate to (optional &mdash; empty uses oldest-debt-first)
          </legend>
          <p v-if="invoices.length === 0" class="text-sm text-slate-500">
            No outstanding invoices for this contract.
          </p>
          <label
            v-for="invoice in invoices"
            :key="invoice.id"
            class="flex cursor-pointer items-center justify-between py-1 text-sm text-slate-700"
          >
            <span>
              <input
                type="checkbox"
                class="mr-2"
                :checked="selectedInvoiceIds.includes(invoice.id)"
                @change="toggleInvoice(invoice.id)"
              />
              #{{ invoice.id }} &middot; {{ invoice.billingPeriod }} &middot; due {{ invoice.dueDate ?? '—' }}
            </span>
            <span class="text-slate-500">{{ formatVnd(invoice.outstanding) }} VND outstanding</span>
          </label>
        </fieldset>

        <p v-if="formError" class="rounded bg-red-50 p-3 text-sm text-red-700">{{ formError }}</p>

        <button
          type="submit"
          :disabled="store.recording"
          class="w-full rounded bg-slate-800 py-2 text-sm font-medium text-white hover:bg-slate-700 disabled:opacity-50"
        >
          {{ store.recording ? 'Recording...' : 'Record payment' }}
        </button>
        <p v-if="loadFailed" class="text-sm text-red-600">Unable to load contracts.</p>
      </form>
    </div>
  </main>
</template>