<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { formatVndWithSymbol } from '@/core/money'
import { useAuthStore } from '@/features/auth/authStore'
import { exportPdf, viewPdf } from '@/core/http/pdfExport'
import VietQrPopup from '@/core/ui/VietQrPopup.vue'
import { useBillingStore } from '../store'
import { getVietQrConfig, type VietQrConfig } from '../api'
import type { Invoice, InvoiceLineItem, InvoiceLineType } from '../types'
import PageHeader from '@/core/ui/PageHeader.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseButton from '@/core/ui/BaseButton.vue'
import BaseBadge from '@/core/ui/BaseBadge.vue'
import BaseInput from '@/core/ui/BaseInput.vue'
import BaseSelect from '@/core/ui/BaseSelect.vue'
import BaseTextarea from '@/core/ui/BaseTextarea.vue'
import EmptyState from '@/core/ui/EmptyState.vue'
import AppIcon from '@/core/ui/AppIcon.vue'
import { invoiceTone, invoiceStatusLabel, invoiceLineTypeLabel } from '@/core/ui/status'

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
const pdfWorking = ref(false)

const showCancelForm = ref(false)
const cancelReason = ref('')

const showAddForm = ref(false)
const newType = ref<'INTERNET' | 'OTHER'>('INTERNET')
const newDescription = ref('')
const newAmount = ref('')

const editingLine = ref<InvoiceLineItem | null>(null)
const editDescription = ref('')
const editAmount = ref('')

const copySuccess = ref(false)
const showQrPopup = ref(false)
const vietQrConfig = ref<VietQrConfig | null>(null)

const AMOUNT_PATTERN = /^\d{1,12}(\.\d{1,2})?$/

function isManualLine(line: InvoiceLineItem): boolean {
  return line.type === 'INTERNET' || line.type === 'OTHER'
}

function typeLabel(type: InvoiceLineType): string {
  return invoiceLineTypeLabel[type] ?? type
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
    actionError.value = store.errorMessage ?? 'Thao tác không thành công.'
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
  if (!window.confirm(`Xóa dòng "${line.description}"?`)) return
  run(() => store.removeLine(invoiceId.value, line.id))
}

async function onExportPdf(): Promise<void> {
  if (pdfWorking.value) return
  pdfWorking.value = true
  try {
    await exportPdf(`/api/v1/invoices/${invoiceId.value}/export-pdf`, `hoa-don-${invoiceId.value}.pdf`)
  } catch {
    actionError.value = 'Không thể xuất PDF.'
  } finally {
    pdfWorking.value = false
  }
}

async function onViewPdf(): Promise<void> {
  if (pdfWorking.value) return
  pdfWorking.value = true
  try {
    await viewPdf(`/api/v1/invoices/${invoiceId.value}/export-pdf`)
  } catch {
    actionError.value = 'Không thể tải PDF.'
  } finally {
    pdfWorking.value = false
  }
}

onMounted(() => {
  if (!auth.user) {
    auth.fetchMe().catch(() => {
      loadFailed.value = true
    })
  }
  load()
  getVietQrConfig()
    .then((config) => {
      vietQrConfig.value = config
    })
    .catch(() => {
      vietQrConfig.value = null
    })
})
</script>

<template>
  <div class="mx-auto max-w-5xl space-y-6">
    <PageHeader :title="`Hóa đơn #${invoiceId}`">
      <template #actions>
        <template v-if="invoice">
          <BaseButton variant="ghost" :disabled="pdfWorking" @click="onViewPdf">
            <AppIcon name="clipboard" :size="16" />
            In phiếu
          </BaseButton>
          <BaseButton variant="secondary" :disabled="pdfWorking" @click="onExportPdf">
            <AppIcon name="receipt" :size="16" />
            Xuất PDF
          </BaseButton>
        </template>
        <template v-if="isLandlord && invoice">
          <BaseButton v-if="isDraft" variant="secondary" :disabled="working" @click="onRegenerate">
            Tạo lại
          </BaseButton>
          <BaseButton v-if="isDraft" :loading="working" @click="onIssue">Phát hành hóa đơn</BaseButton>
          <BaseButton
            v-if="isDraft || isIssued"
            variant="danger"
            :disabled="working"
            @click="showCancelForm = !showCancelForm"
          >
            Hủy hóa đơn
          </BaseButton>
        </template>
      </template>
      <template v-if="invoice">
        <BaseBadge :tone="invoiceTone(invoice.status)">{{ invoiceStatusLabel[invoice.status] ?? invoice.status }}</BaseBadge>
      </template>
    </PageHeader>

    <p v-if="store.errorMessage" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">{{ store.errorMessage }}</p>
    <p v-else-if="loadFailed" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">Không thể tải hóa đơn.</p>
    <p v-else-if="actionError" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">{{ actionError }}</p>
    <p v-else-if="!invoice" class="text-sm text-slate-500">Đang tải hóa đơn...</p>

    <template v-else>
      <form v-if="showCancelForm" class="rounded-xl border border-slate-200 bg-white p-5 shadow-card" @submit.prevent="onCancel">
        <BaseTextarea
          id="cancelReason"
          v-model="cancelReason"
          label="Lý do hủy"
          :rows="2"
          maxlength="500"
          required
        />
        <div class="mt-3 flex items-center justify-end gap-3">
          <BaseButton variant="ghost" @click="showCancelForm = false">Hủy</BaseButton>
          <BaseButton type="submit" variant="danger" :loading="working">Xác nhận hủy</BaseButton>
        </div>
      </form>

      <BaseCard>
        <dl class="grid grid-cols-2 gap-6 sm:grid-cols-3">
          <div>
            <dt class="text-xs font-medium uppercase tracking-wide text-slate-500">Kỳ thanh toán</dt>
            <dd class="mt-1 text-sm font-semibold text-slate-800">{{ invoice.billingPeriod }}</dd>
          </div>
          <div>
            <dt class="text-xs font-medium uppercase tracking-wide text-slate-500">Hợp đồng</dt>
            <dd class="mt-1 text-sm font-semibold text-slate-800">#{{ invoice.contractId }}</dd>
          </div>
          <div>
            <dt class="text-xs font-medium uppercase tracking-wide text-slate-500">Phòng</dt>
            <dd class="mt-1 text-sm font-semibold text-slate-800">{{ invoice.roomCode ?? '#' + invoice.roomId }}</dd>
          </div>
          <div>
            <dt class="text-xs font-medium uppercase tracking-wide text-slate-500">Tòa nhà</dt>
            <dd class="mt-1 text-sm font-semibold text-slate-800">
              {{ invoice.buildingName ?? (invoice.buildingId ? '#' + invoice.buildingId : '—') }}
            </dd>
            <dd v-if="invoice.buildingAddress" class="mt-0.5 text-xs text-slate-500">{{ invoice.buildingAddress }}</dd>
          </div>
          <div>
            <dt class="text-xs font-medium uppercase tracking-wide text-slate-500">Ngày phát hành</dt>
            <dd class="mt-1 text-sm text-slate-700">{{ invoice.issueDate ?? '—' }}</dd>
          </div>
          <div>
            <dt class="text-xs font-medium uppercase tracking-wide text-slate-500">Hạn thanh toán</dt>
            <dd class="mt-1 text-sm text-slate-700">{{ invoice.dueDate ?? '—' }}</dd>
          </div>
          <div>
            <dt class="text-xs font-medium uppercase tracking-wide text-slate-500">Lý do hủy</dt>
            <dd class="mt-1 text-sm text-slate-700">{{ invoice.cancellationReason ?? '—' }}</dd>
          </div>
        </dl>
      </BaseCard>

      <BaseCard :padded="false">
        <div class="divide-y divide-slate-100">
          <div class="flex items-center justify-between px-5 py-3">
            <span class="text-sm text-slate-600">Tạm tính <span class="text-xs text-slate-400">(tổng thô)</span></span>
            <span class="text-sm font-medium text-slate-800">{{ formatVndWithSymbol(invoice.subtotal) }}</span>
          </div>
          <div class="flex items-center justify-between px-5 py-3">
            <span class="text-sm font-semibold text-slate-700">Tổng</span>
            <span class="text-lg font-bold text-slate-900">{{ formatVndWithSymbol(invoice.total) }}</span>
          </div>
          <div class="flex items-center justify-between px-5 py-3">
            <span class="text-sm text-slate-600">Đã thanh toán <span class="text-xs text-slate-400">(tổng thanh toán)</span></span>
            <span class="text-sm font-medium text-emerald-600">{{ formatVndWithSymbol(invoice.paid) }}</span>
          </div>
          <div class="flex items-center justify-between px-5 py-3">
            <span class="text-sm font-semibold text-slate-700">Còn thiếu</span>
            <span class="text-lg font-bold text-slate-900">{{ formatVndWithSymbol(invoice.outstanding) }}</span>
          </div>
          <div class="flex items-center justify-between px-5 py-3">
            <span class="text-sm text-slate-600">Lịch sử thanh toán</span>
            <RouterLink
              :to="`/invoices/${invoice.id}/payments`"
              class="inline-flex items-center gap-1 text-sm font-medium text-brand-600 hover:underline"
            >
              Xem thanh toán <AppIcon name="arrow-right" :size="14" />
            </RouterLink>
          </div>
        </div>
      </BaseCard>

      <BaseCard v-if="(isIssued || invoice.status === 'PARTIALLY_PAID') && invoice.outstanding !== '0'">
        <div class="flex items-center gap-4">
          <div class="flex-1">
            <h2 class="text-sm font-semibold text-slate-800">Thanh toán nhanh qua VietQR</h2>
            <p class="mt-1 text-xs text-slate-500">Quét mã QR bằng app ngân hàng để thanh toán tự động.</p>
          </div>
          <BaseButton variant="secondary" @click="showQrPopup = true">
            <AppIcon name="receipt" :size="16" />
            Mở mã QR
          </BaseButton>
        </div>
      </BaseCard>

      <VietQrPopup
        v-if="showQrPopup && invoice"
        :room-code="invoice.roomCode ?? String(invoice.roomId)"
        :billing-period="invoice.billingPeriod"
        :amount="invoice.outstanding"
        :bank-id="vietQrConfig?.bankId"
        :bank-name="vietQrConfig?.bankName"
        :bank-account="vietQrConfig?.accountNo"
        :account-name="vietQrConfig?.accountName"
        @close="showQrPopup = false"
      />

      <div class="flex items-center justify-between">
        <h2 class="text-lg font-bold text-slate-900">Khoản mục</h2>
        <BaseButton v-if="isLandlord && isDraft" size="sm" icon="plus" @click="startAdd">Thêm khoản mục</BaseButton>
      </div>

      <form v-if="showAddForm" class="rounded-xl border border-slate-200 bg-white p-5 shadow-card" @submit.prevent="onAddLine">
        <div class="grid grid-cols-1 gap-4 sm:grid-cols-3">
          <BaseSelect id="lineType" v-model="newType" label="Loại">
            <option value="INTERNET">Internet</option>
            <option value="OTHER">Khác</option>
          </BaseSelect>
          <BaseInput id="lineDescription" v-model="newDescription" label="Mô tả" required maxlength="255" />
          <BaseInput
            id="lineAmount"
            v-model="newAmount"
            label="Số tiền (VND)"
            required
            inputmode="decimal"
            pattern="\d{1,12}(\.\d{1,2})?"
          />
        </div>
        <div class="mt-3 flex items-center justify-end gap-3">
          <BaseButton variant="ghost" @click="showAddForm = false">Hủy</BaseButton>
          <BaseButton type="submit" :disabled="working">Thêm khoản mục</BaseButton>
        </div>
      </form>

      <BaseCard :padded="false">
        <EmptyState
          v-if="invoice.lineItems.length === 0"
          icon="receipt"
          title="Không có khoản mục"
          description="Hóa đơn này chưa có khoản mục nào."
        />
        <div v-else class="overflow-x-auto">
          <table class="min-w-full divide-y divide-slate-200 text-sm">
            <thead class="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
              <tr>
                <th class="px-5 py-3">Loại</th>
                <th class="px-5 py-3">Mô tả</th>
                <th class="px-5 py-3">Số lượng</th>
                <th class="px-5 py-3">Đơn vị</th>
                <th class="px-5 py-3 text-right">Đơn giá</th>
                <th class="px-5 py-3 text-right">Thô</th>
                <th class="px-5 py-3 text-right">Số tiền</th>
                <th class="px-5 py-3">Nguồn</th>
                <th class="px-5 py-3"></th>
              </tr>
            </thead>
            <tbody class="divide-y divide-slate-100">
              <template v-for="line in invoice.lineItems" :key="line.id">
                <tr class="hover:bg-slate-50">
                  <td class="px-5 py-3 font-medium text-slate-800">{{ typeLabel(line.type) }}</td>
                  <td class="px-5 py-3 text-slate-600">{{ line.description }}</td>
                  <td class="px-5 py-3 text-slate-600">{{ line.quantity }}</td>
                  <td class="px-5 py-3 text-slate-600">{{ line.unit }}</td>
                  <td class="whitespace-nowrap px-5 py-3 text-right text-slate-600">{{ formatVndWithSymbol(line.unitPrice) }}</td>
                  <td class="whitespace-nowrap px-5 py-3 text-right text-slate-500">{{ formatVndWithSymbol(line.rawAmount) }}</td>
                  <td class="whitespace-nowrap px-5 py-3 text-right font-medium text-slate-700">{{ formatVndWithSymbol(line.amount) }}</td>
                  <td class="px-5 py-3 text-slate-500">
                    <span v-if="line.sourceMeterReadingId">Reading #{{ line.sourceMeterReadingId }}</span>
                    <span v-if="line.sourceUtilityRateId">
                      <template v-if="line.sourceMeterReadingId">, </template>Rate #{{ line.sourceUtilityRateId }}
                    </span>
                    <span v-if="!line.sourceMeterReadingId && !line.sourceUtilityRateId">—</span>
                  </td>
                  <td class="whitespace-nowrap px-5 py-3 text-right">
                    <template v-if="isLandlord && isDraft && isManualLine(line)">
                      <button type="button" class="text-sm font-medium text-brand-600 hover:underline" @click="startEdit(line)">Sửa</button>
                      <span class="mx-2 text-slate-300">|</span>
                      <button type="button" class="text-sm font-medium text-red-600 hover:underline" @click="onDeleteLine(line)">Xóa</button>
                    </template>
                  </td>
                </tr>
                <tr v-if="editingLine && editingLine.id === line.id">
                  <td colspan="9" class="bg-slate-50 px-6 py-3">
                    <form class="grid grid-cols-1 gap-3 sm:grid-cols-3" @submit.prevent="onUpdateLine">
                      <BaseInput v-model="editDescription" required maxlength="255" />
                      <BaseInput v-model="editAmount" required inputmode="decimal" pattern="\d{1,12}(\.\d{1,2})?" />
                      <div class="flex items-center gap-3">
                        <BaseButton type="submit" :disabled="working">Lưu</BaseButton>
                        <BaseButton variant="ghost" @click="editingLine = null">Hủy</BaseButton>
                      </div>
                    </form>
                  </td>
                </tr>
              </template>
            </tbody>
          </table>
        </div>
      </BaseCard>
    </template>
  </div>
</template>
