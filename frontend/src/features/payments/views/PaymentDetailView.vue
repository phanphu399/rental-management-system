<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { formatVndWithSymbol } from '@/core/money'
import { exportPdf, viewPdf } from '@/core/http/pdfExport'
import { usePaymentStore } from '../store'
import PageHeader from '@/core/ui/PageHeader.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseButton from '@/core/ui/BaseButton.vue'
import BaseBadge from '@/core/ui/BaseBadge.vue'
import BaseInput from '@/core/ui/BaseInput.vue'
import AppIcon from '@/core/ui/AppIcon.vue'
import { paymentTone } from '@/core/ui/status'

const store = usePaymentStore()
const route = useRoute()
const paymentId = Number(route.params.id)
const reverseReason = ref('')
const reverseFormError = ref<string | null>(null)
const loadFailed = ref(false)
const pdfWorking = ref(false)

onMounted(() => {
  store.fetchPayment(paymentId).catch(() => {
    loadFailed.value = true
  })
})

const payment = computed(() => store.currentPayment)

async function onReverse(): Promise<void> {
  reverseFormError.value = null
  if (!reverseReason.value.trim()) {
    reverseFormError.value = 'Cần nhập lý do để hoàn lại thanh toán.'
    return
  }
  try {
    await store.reverse(paymentId, reverseReason.value.trim())
    reverseReason.value = ''
  } catch (error) {
    reverseFormError.value = store.currentError ?? 'Không thể hoàn lại thanh toán.'
  }
}

async function onExportPdf(): Promise<void> {
  if (pdfWorking.value) return
  pdfWorking.value = true
  try {
    await exportPdf(`/api/v1/payments/${paymentId}/export-pdf`, `phieu-thanh-toan-${paymentId}.pdf`)
  } catch {
    store.currentError = 'Không thể xuất PDF.'
  } finally {
    pdfWorking.value = false
  }
}

async function onViewPdf(): Promise<void> {
  if (pdfWorking.value) return
  pdfWorking.value = true
  try {
    await viewPdf(`/api/v1/payments/${paymentId}/export-pdf`)
  } catch {
    store.currentError = 'Không thể tải PDF.'
  } finally {
    pdfWorking.value = false
  }
}
</script>

<template>
  <div class="mx-auto max-w-3xl space-y-6">
    <PageHeader :title="`Thanh toán #${paymentId}`">
      <template #actions>
        <BaseButton variant="ghost" :disabled="pdfWorking" @click="onViewPdf">
          <AppIcon name="clipboard" :size="16" />
          In phiếu
        </BaseButton>
        <BaseButton variant="secondary" :disabled="pdfWorking" @click="onExportPdf">
          <AppIcon name="receipt" :size="16" />
          Xuất PDF
        </BaseButton>
        <RouterLink to="/payments">
          <BaseButton variant="secondary" icon="arrow-left">Thanh toán</BaseButton>
        </RouterLink>
      </template>
    </PageHeader>

    <p v-if="store.currentError" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">{{ store.currentError }}</p>
    <p v-else-if="loadFailed" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">Không thể tải thanh toán.</p>
    <p v-else-if="store.currentLoading" class="text-sm text-slate-500">Đang tải thanh toán...</p>

    <template v-else-if="payment">
      <BaseCard>
        <div class="flex flex-wrap items-center justify-between gap-4">
          <div>
            <p class="text-sm text-slate-500">Số tiền</p>
            <p class="text-2xl font-bold text-slate-900">{{ formatVndWithSymbol(payment.amount) }}</p>
          </div>
          <BaseBadge :tone="paymentTone(payment.status)">{{ payment.status }}</BaseBadge>
        </div>
        <dl class="mt-5 grid grid-cols-2 gap-4 border-t border-slate-100 pt-5 text-sm sm:grid-cols-3">
          <div>
            <dt class="text-slate-500">Hợp đồng</dt>
            <dd class="text-slate-800">#{{ payment.contractId }}</dd>
          </div>
          <div>
            <dt class="text-slate-500">Ngày thanh toán</dt>
            <dd class="text-slate-800">{{ payment.paymentDate }}</dd>
          </div>
          <div>
            <dt class="text-slate-500">Phương thức</dt>
            <dd class="text-slate-800">{{ payment.method }}</dd>
          </div>
          <div>
            <dt class="text-slate-500">Ghi nhận lúc</dt>
            <dd class="text-slate-800">{{ payment.createdAt }}</dd>
          </div>
          <div>
            <dt class="text-slate-500">Số tham chiếu</dt>
            <dd class="text-slate-800">{{ payment.reference ?? '—' }}</dd>
          </div>
          <div>
            <dt class="text-slate-500">Ghi chú</dt>
            <dd class="text-slate-800">{{ payment.notes ?? '—' }}</dd>
          </div>
          <template v-if="payment.status === 'REVERSED'">
            <div>
              <dt class="text-slate-500">Đã hoàn lại lúc</dt>
              <dd class="text-slate-800">{{ payment.reversedAt }}</dd>
            </div>
            <div>
              <dt class="text-slate-500">Lý do hoàn lại</dt>
              <dd class="text-slate-800">{{ payment.reversalReason }}</dd>
            </div>
          </template>
        </dl>
      </BaseCard>

      <BaseCard :padded="false">
        <h2 class="border-b border-slate-100 px-5 py-4 text-sm font-semibold uppercase tracking-wide text-slate-500">
          Phân bổ
        </h2>
        <div class="overflow-x-auto">
          <table class="min-w-full divide-y divide-slate-200 text-sm">
            <thead class="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
              <tr>
                <th class="px-5 py-2.5">Hóa đơn</th>
                <th class="px-5 py-2.5 text-right">Số tiền</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-slate-100">
              <tr v-for="allocation in payment.allocations" :key="allocation.id" class="hover:bg-slate-50">
                <td class="px-5 py-2.5 text-slate-700">
                  <RouterLink
                    :to="{ name: 'invoice-detail', params: { id: allocation.invoiceId } }"
                    class="font-medium text-brand-600 hover:underline"
                  >
                    #{{ allocation.invoiceId }}
                  </RouterLink>
                </td>
                <td class="whitespace-nowrap px-5 py-2.5 text-right text-slate-700">{{ formatVndWithSymbol(allocation.amount) }}</td>
              </tr>
              <tr v-if="payment.allocations.length === 0">
                <td colspan="2" class="px-5 py-4 text-sm text-slate-500">Không có phân bổ nào.</td>
              </tr>
            </tbody>
          </table>
        </div>
      </BaseCard>

      <BaseCard v-if="payment.status === 'RECORDED'">
        <h2 class="text-sm font-semibold uppercase tracking-wide text-slate-500">Hoàn lại thanh toán</h2>
        <p class="mt-1 text-sm text-slate-500">
          Hoàn lại sẽ khôi phục số dư hóa đơn và giữ nguyên các dòng sổ kế toán ban đầu.
        </p>
        <form class="mt-3 flex flex-wrap items-start gap-3" @submit.prevent="onReverse">
          <div class="min-w-0 flex-1">
            <BaseInput
              id="reverseReason"
              v-model="reverseReason"
              placeholder="Lý do (bắt buộc)"
              required
            />
          </div>
          <BaseButton type="submit" variant="danger" icon="x">Hoàn lại</BaseButton>
        </form>
        <p v-if="reverseFormError" class="mt-2 text-sm text-red-700">{{ reverseFormError }}</p>
      </BaseCard>
    </template>
  </div>
</template>