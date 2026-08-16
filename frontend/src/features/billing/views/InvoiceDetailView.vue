<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { formatVnd } from '@/core/money'
import { useAuthStore } from '@/features/auth/authStore'
import { useBillingStore } from '../store'
import type { Invoice, InvoiceLineItem, InvoiceLineType } from '../types'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const store = useBillingStore()

const invoiceId = computed(() => Number(route.params.id))
const isLandlord = computed(() => auth.user?.role === 'LANDLORD')
const isDraft = computed(() => invoice.value?.status === 'DRAFT')
const isIssued = computed(() => invoice.value?.status === 'ISSUED')

const invoice = ref<Invoice | null>(null)
const loadFailed = ref(false)
const actionError = ref<string | null>(null)
const working = ref(false)

const showCancelForm = ref(false)
const cancelReason = ref('')

const showAddForm = ref(false)
const newType = ref<'INTERNET' | 'OTHER'>('INTERNET')
const newDescription = ref('')
const newAmount = ref('')

const editingLine = ref<InvoiceLineItem | null>(null)
const editDescription = ref('')
const editAmount = ref('')

const AMOUNT_PATTERN = /^\d{1,12}(\.\d{1,2})?$/

function isManualLine(line: InvoiceLineItem): boolean {
  return line.type === 'INTERNET' || line.type === 'OTHER'
}

function typeLabel(type: InvoiceLineType): string {
  return type.charAt(0) + type.slice(1).toLowerCase()
}

async function load(): Promise<void> {
  loadFailed.value = false
  actionError.value = null
  try {
    invoice.value = await store.fetchInvoice(invoiceId.value)
  } catch {
    loadFailed.value = true
  }
}

async function run(mutation: () => Promise<unknown>): Promise<void> {
  if (working.value) return
  working.value = true
  actionError.value = null
  try {
    invoice.value = (await mutation()) as Invoice
  } catch {
    actionError.value = store.errorMessage ?? 'The operation failed.'
  } finally {
    working.value = false
  }
}

function onIssue(): void {
  run(() => store.issue(invoiceId.value))
}

function onRegenerate(): void {
  run(() => store.regenerate(invoiceId.value))
}

function onCancel(): void {
  const reason = cancelReason.value.trim()
  if (!reason) return
  run(() => store.cancel(invoiceId.value, reason)).then(() => {
    showCancelForm.value = false
    cancelReason.value = ''
  })
}

function startAdd(): void {
  showAddForm.value = true
  newType.value = 'INTERNET'
  newDescription.value = ''
  newAmount.value = ''
}

function onAddLine(): void {
  if (!AMOUNT_PATTERN.test(newAmount.value.trim())) return
  run(() =>
    store.addLine(invoiceId.value, {
      type: newType.value,
      description: newDescription.value.trim(),
      amount: newAmount.value.trim()
    })
  ).then(() => {
    showAddForm.value = false
  })
}

function startEdit(line: InvoiceLineItem): void {
  editingLine.value = line
  editDescription.value = line.description
  editAmount.value = line.amount
}

function onUpdateLine(): void {
  if (!editingLine.value || !AMOUNT_PATTERN.test(editAmount.value.trim())) return
  const lineId = editingLine.value.id
  run(() =>
    store.updateLine(invoiceId.value, lineId, {
      description: editDescription.value.trim(),
      amount: editAmount.value.trim()
    })
  ).then(() => {
    editingLine.value = null
  })
}

function onDeleteLine(line: InvoiceLineItem): void {
  if (!window.confirm(`Delete line "${line.description}"?`)) return
  run(() => store.removeLine(invoiceId.value, line.id))
}

onMounted(() => {
  if (!auth.user) {
    auth.fetchMe().catch(() => {
      loadFailed.value = true
    })
  }
  load()
})
</script>

<template>
  <main class="min-h-screen bg-slate-50">
    <div class="mx-auto max-w-5xl px-4 py-8">
      <div class="flex items-center justify-between">
        <div class="flex items-center gap-3">
          <h1 class="text-2xl font-bold text-slate-800">Invoice #{{ invoiceId }}</h1>
          <span
            v-if="invoice"
            class="inline-block rounded bg-slate-100 px-2 py-0.5 text-xs font-medium text-slate-600 uppercase"
          >
            {{ invoice.status }}
          </span>
        </div>
        <div v-if="isLandlord && invoice" class="space-x-3">
          <button
            v-if="isDraft"
            type="button"
            class="rounded bg-slate-800 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700 disabled:opacity-50"
            :disabled="working"
            @click="onIssue"
          >
            Issue invoice
          </button>
          <button
            v-if="isDraft"
            type="button"
            class="rounded border border-slate-300 bg-white px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-100 disabled:opacity-50"
            :disabled="working"
            @click="onRegenerate"
          >
            Regenerate
          </button>
          <button
            v-if="isDraft || isIssued"
            type="button"
            class="rounded border border-red-300 bg-white px-4 py-2 text-sm font-medium text-red-600 hover:bg-red-50 disabled:opacity-50"
            :disabled="working"
            @click="showCancelForm = !showCancelForm"
          >
            Cancel invoice
          </button>
        </div>
      </div>

      <RouterLink
        :to="isLandlord ? { name: 'invoices' } : { name: 'my-invoices' }"
        class="mt-4 inline-block text-sm text-slate-600 hover:underline"
      >
        &larr; Back to invoices
      </RouterLink>

      <p v-if="store.errorMessage" class="mt-4 p-3 bg-red-50 text-red-700 rounded">{{ store.errorMessage }}</p>
      <p v-else-if="loadFailed" class="mt-4 p-3 bg-red-50 text-red-700 rounded">Unable to load the invoice.</p>
      <p v-else-if="actionError" class="mt-4 p-3 bg-red-50 text-red-700 rounded">{{ actionError }}</p>
      <p v-else-if="!invoice" class="mt-6 text-slate-500">Loading invoice...</p>

      <template v-else>
        <form v-if="showCancelForm" class="mt-4 rounded-lg bg-white p-4 shadow" @submit.prevent="onCancel">
          <label for="cancelReason" class="block text-sm font-medium text-slate-700">Cancellation reason</label>
          <textarea
            id="cancelReason"
            v-model="cancelReason"
            rows="2"
            maxlength="500"
            required
            class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none"
          ></textarea>
          <div class="mt-2 flex items-center justify-end space-x-3">
            <button type="button" class="text-sm text-slate-600 hover:underline" @click="showCancelForm = false">
              Cancel
            </button>
            <button
              type="submit"
              class="rounded bg-red-600 px-4 py-2 text-sm font-medium text-white hover:bg-red-500 disabled:opacity-50"
              :disabled="working"
            >
              {{ working ? 'Cancelling...' : 'Confirm cancellation' }}
            </button>
          </div>
        </form>

        <div class="mt-6 grid grid-cols-2 gap-4 rounded-lg bg-white p-6 shadow sm:grid-cols-3">
          <div>
            <p class="text-xs font-medium uppercase text-slate-500">Billing period</p>
            <p class="mt-1 text-sm font-medium text-slate-800">{{ invoice.billingPeriod }}</p>
          </div>
          <div>
            <p class="text-xs font-medium uppercase text-slate-500">Contract</p>
            <p class="mt-1 text-sm font-medium text-slate-800">#{{ invoice.contractId }}</p>
          </div>
          <div>
            <p class="text-xs font-medium uppercase text-slate-500">Room</p>
            <p class="mt-1 text-sm font-medium text-slate-800">#{{ invoice.roomId }}</p>
          </div>
          <div>
            <p class="text-xs font-medium uppercase text-slate-500">Issue date</p>
            <p class="mt-1 text-sm text-slate-700">{{ invoice.issueDate ?? '—' }}</p>
          </div>
          <div>
            <p class="text-xs font-medium uppercase text-slate-500">Due date</p>
            <p class="mt-1 text-sm text-slate-700">{{ invoice.dueDate ?? '—' }}</p>
          </div>
          <div>
            <p class="text-xs font-medium uppercase text-slate-500">Cancellation reason</p>
            <p class="mt-1 text-sm text-slate-700">{{ invoice.cancellationReason ?? '—' }}</p>
          </div>
        </div>

        <div class="mt-4 flex items-center justify-between rounded-lg bg-white p-6 shadow">
          <div class="text-sm text-slate-600">Subtotal <span class="text-slate-400">(raw sum)</span></div>
          <div class="text-sm font-medium text-slate-800">{{ formatVnd(invoice.subtotal) }} VND</div>
        </div>
        <div class="mt-2 flex items-center justify-between rounded-lg bg-white p-6 shadow">
          <div class="text-sm font-medium text-slate-700">Total</div>
          <div class="text-lg font-bold text-slate-800">{{ formatVnd(invoice.total) }} VND</div>
        </div>
        <div class="mt-2 flex items-center justify-between rounded-lg bg-white p-6 shadow">
          <div class="text-sm text-slate-600">
            Paid
            <span class="ml-2 text-xs text-slate-400">(payment counter)</span>
          </div>
          <div class="text-sm font-medium text-emerald-700">{{ formatVnd(invoice.paid) }} VND</div>
        </div>
        <div class="mt-2 flex items-center justify-between rounded-lg bg-white p-6 shadow">
          <div class="text-sm font-medium text-slate-700">Outstanding</div>
          <div class="text-lg font-bold text-slate-800">{{ formatVnd(invoice.outstanding) }} VND</div>
        </div>
        <div class="mt-2 flex items-center justify-between rounded-lg bg-white p-6 shadow">
          <div class="text-sm text-slate-600">Payment history</div>
          <RouterLink :to="`/invoices/${invoice.id}/payments`" class="text-sm font-medium text-slate-700 hover:underline">
            View payments &rarr;
          </RouterLink>
        </div>

        <div class="mt-6 flex items-center justify-between">
          <h2 class="text-lg font-semibold text-slate-800">Line items</h2>
          <button
            v-if="isLandlord && isDraft"
            type="button"
            class="rounded bg-slate-800 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700"
            @click="startAdd"
          >
            Add line item
          </button>
        </div>

        <form v-if="showAddForm" class="mt-4 rounded-lg bg-white p-4 shadow" @submit.prevent="onAddLine">
          <div class="grid grid-cols-3 gap-3">
            <div>
              <label for="lineType" class="block text-sm font-medium text-slate-700">Type</label>
              <select id="lineType" v-model="newType"
                class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none">
                <option value="INTERNET">Internet</option>
                <option value="OTHER">Other</option>
              </select>
            </div>
            <div>
              <label for="lineDescription" class="block text-sm font-medium text-slate-700">Description</label>
              <input id="lineDescription" v-model="newDescription" type="text" maxlength="255" required
                class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none" />
            </div>
            <div>
              <label for="lineAmount" class="block text-sm font-medium text-slate-700">Amount (VND)</label>
              <input id="lineAmount" v-model="newAmount" type="text" inputmode="decimal"
                pattern="\d{1,12}(\.\d{1,2})?" required
                class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none" />
            </div>
          </div>
          <div class="mt-3 flex items-center justify-end space-x-3">
            <button type="button" class="text-sm text-slate-600 hover:underline" @click="showAddForm = false">Cancel</button>
            <button type="submit" :disabled="working"
              class="rounded bg-slate-800 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700 disabled:opacity-50">
              Add line
            </button>
          </div>
        </form>

        <div class="mt-4 overflow-hidden rounded-lg bg-white shadow">
          <p v-if="invoice.lineItems.length === 0" class="px-4 py-4 text-sm text-slate-500">No line items.</p>
          <table v-else class="min-w-full divide-y divide-slate-200 text-sm">
            <thead class="bg-slate-100 text-left text-xs uppercase text-slate-500">
              <tr>
                <th class="px-4 py-3">Type</th>
                <th class="px-4 py-3">Description</th>
                <th class="px-4 py-3">Quantity</th>
                <th class="px-4 py-3">Unit</th>
                <th class="px-4 py-3">Unit price</th>
                <th class="px-4 py-3">Raw</th>
                <th class="px-4 py-3">Amount</th>
                <th class="px-4 py-3">Source</th>
                <th class="px-4 py-3"></th>
              </tr>
            </thead>
            <tbody class="divide-y divide-slate-100">
              <template v-for="line in invoice.lineItems" :key="line.id">
                <tr>
                  <td class="px-4 py-3 font-medium text-slate-800">{{ typeLabel(line.type) }}</td>
                  <td class="px-4 py-3 text-slate-600">{{ line.description }}</td>
                  <td class="px-4 py-3 text-slate-600">{{ line.quantity }}</td>
                  <td class="px-4 py-3 text-slate-600">{{ line.unit }}</td>
                  <td class="px-4 py-3 text-slate-600">{{ formatVnd(line.unitPrice) }} VND</td>
                  <td class="px-4 py-3 text-slate-500">{{ formatVnd(line.rawAmount) }} VND</td>
                  <td class="px-4 py-3 text-slate-700">{{ formatVnd(line.amount) }} VND</td>
                  <td class="px-4 py-3 text-slate-500">
                    <span v-if="line.sourceMeterReadingId">Reading #{{ line.sourceMeterReadingId }}</span>
                    <span v-if="line.sourceUtilityRateId">
                      <template v-if="line.sourceMeterReadingId">, </template>Rate #{{ line.sourceUtilityRateId }}
                    </span>
                    <span v-if="!line.sourceMeterReadingId && !line.sourceUtilityRateId">—</span>
                  </td>
                  <td class="px-4 py-3 text-right whitespace-nowrap">
                    <template v-if="isLandlord && isDraft && isManualLine(line)">
                      <button type="button" class="text-slate-700 hover:underline" @click="startEdit(line)">Edit</button>
                      <span class="mx-2 text-slate-300">|</span>
                      <button type="button" class="text-red-600 hover:underline" @click="onDeleteLine(line)">Delete</button>
                    </template>
                  </td>
                </tr>
                <tr v-if="editingLine && editingLine.id === line.id">
                  <td colspan="9" class="bg-slate-50 px-6 py-3">
                    <form class="grid grid-cols-3 gap-3" @submit.prevent="onUpdateLine">
                      <input v-model="editDescription" type="text" maxlength="255" required
                        class="rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none" />
                      <input v-model="editAmount" type="text" inputmode="decimal" pattern="\d{1,12}(\.\d{1,2})?" required
                        class="rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none" />
                      <div class="flex items-center space-x-3">
                        <button type="submit" :disabled="working"
                          class="rounded bg-slate-800 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700 disabled:opacity-50">
                          Save
                        </button>
                        <button type="button" class="text-sm text-slate-600 hover:underline" @click="editingLine = null">
                          Cancel
                        </button>
                      </div>
                    </form>
                  </td>
                </tr>
              </template>
            </tbody>
          </table>
        </div>
      </template>
    </div>
  </main>
</template>