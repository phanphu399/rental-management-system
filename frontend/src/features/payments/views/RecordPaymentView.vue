<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { formatVndWithSymbol } from '@/core/money'
import { listContracts } from '@/features/contracts/api'
import type { Contract } from '@/features/contracts/types'
import { listInvoicesByContract } from '@/features/billing/api'
import type { Invoice } from '@/features/billing/types'
import { usePaymentStore } from '../store'
import type { PaymentMethod } from '../types'
import PageHeader from '@/core/ui/PageHeader.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseInput from '@/core/ui/BaseInput.vue'
import BaseSelect from '@/core/ui/BaseSelect.vue'
import BaseTextarea from '@/core/ui/BaseTextarea.vue'
import BaseButton from '@/core/ui/BaseButton.vue'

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
    formError.value = 'Không thể tải hóa đơn cho hợp đồng đã chọn.'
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
    formError.value = 'Vui lòng chọn hợp đồng.'
    return
  }
  if (!AMOUNT_PATTERN.test(amount.value) || Number(amount.value) <= 0) {
    formError.value = 'Số tiền phải là số dương (nên là số nguyên VND).'
    return
  }
  if (!paymentDate.value) {
    formError.value = 'Vui lòng chọn ngày thanh toán.'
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
    formError.value = store.recordingError ?? 'Không thể ghi nhận thanh toán.'
  }
}
</script>

<template>
  <div class="mx-auto max-w-xl space-y-6">
    <PageHeader title="Ghi nhận thanh toán" description="Thanh toán thuộc phạm vi hợp đồng và được phân bổ đầy đủ.">
      <template #actions>
        <RouterLink to="/payments">
          <BaseButton variant="secondary" icon="arrow-left">Thanh toán</BaseButton>
        </RouterLink>
      </template>
    </PageHeader>

    <p v-if="loadFailed" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">Không thể tải danh sách hợp đồng.</p>

    <BaseCard>
      <form class="space-y-4" @submit.prevent="onSubmit">
        <BaseSelect id="contractSelect" v-model="contractId" label="Hợp đồng" required>
          <option v-for="contract in contracts" :key="contract.id" :value="contract.id">
            #{{ contract.id }} &middot; Phòng {{ contract.roomId }}
          </option>
        </BaseSelect>

        <BaseInput
          id="amount"
          v-model="amount"
          label="Số tiền (VND)"
          required
          inputmode="decimal"
          placeholder="2500000"
          pattern="\d{1,12}(\.\d{1,2})?"
        />

        <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <BaseSelect id="method" v-model="method" label="Phương thức" required>
            <option value="CASH">Tiền mặt</option>
            <option value="BANK_TRANSFER">Chuyển khoản</option>
            <option value="E_WALLET">Ví điện tử</option>
          </BaseSelect>
          <BaseInput id="paymentDate" v-model="paymentDate" label="Ngày thanh toán" type="date" required />
        </div>

        <BaseInput id="reference" v-model="reference" label="Số tham chiếu" placeholder="vd: mã phiếu chuyển tiền" />
        <BaseTextarea id="notes" v-model="notes" label="Ghi chú" :rows="2" />

        <fieldset class="rounded-lg border border-slate-200 p-4">
          <legend class="px-1 text-xs font-semibold uppercase tracking-wide text-slate-500">
            Phân bổ vào (tùy chọn &mdash; bỏ trống sẽ ưu tiên công nợ cũ nhất)
          </legend>
          <p v-if="invoices.length === 0" class="text-sm text-slate-500">
            Không có hóa đơn còn thiếu nào cho hợp đồng này.
          </p>
          <label
            v-for="invoice in invoices"
            :key="invoice.id"
            class="flex cursor-pointer items-center justify-between gap-3 rounded-lg px-2 py-2 text-sm text-slate-700 hover:bg-slate-50"
          >
            <span class="flex items-center gap-2.5">
              <input
                type="checkbox"
                class="h-4 w-4 rounded border-slate-300 text-brand-600 focus:ring-brand-500"
                :checked="selectedInvoiceIds.includes(invoice.id)"
                @change="toggleInvoice(invoice.id)"
              />
              <span>
                #{{ invoice.id }} &middot; {{ invoice.billingPeriod }} &middot; hạn {{ invoice.dueDate ?? '—' }}
              </span>
            </span>
            <span class="whitespace-nowrap text-slate-500">{{ formatVndWithSymbol(invoice.outstanding) }} còn thiếu</span>
          </label>
        </fieldset>

        <p v-if="formError" class="rounded-lg bg-red-50 p-3 text-sm text-red-700">{{ formError }}</p>

        <BaseButton type="submit" block :loading="store.recording" icon="check">
          Ghi nhận thanh toán
        </BaseButton>
      </form>
    </BaseCard>
  </div>
</template>