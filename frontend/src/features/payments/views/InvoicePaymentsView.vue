<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { formatVndWithSymbol } from '@/core/money'
import { listPaymentsByInvoice } from '../api'
import type { Payment } from '../types'
import PageHeader from '@/core/ui/PageHeader.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseButton from '@/core/ui/BaseButton.vue'
import BaseBadge from '@/core/ui/BaseBadge.vue'
import EmptyState from '@/core/ui/EmptyState.vue'
import { paymentTone } from '@/core/ui/status'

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
</script>

<template>
  <div class="mx-auto max-w-3xl space-y-6">
    <PageHeader :title="`Thanh toán cho hóa đơn #${invoiceId}`">
      <template #actions>
        <RouterLink :to="{ name: 'invoice-detail', params: { id: invoiceId } }">
          <BaseButton variant="secondary" icon="arrow-left">Hóa đơn</BaseButton>
        </RouterLink>
      </template>
    </PageHeader>

    <p v-if="loadFailed" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">Không thể tải thanh toán.</p>
    <p v-else-if="loading" class="text-sm text-slate-500">Đang tải thanh toán...</p>
    <EmptyState
      v-else-if="payments.length === 0"
      icon="receipt"
      title="Chưa có thanh toán được phân bổ"
      description="Thanh toán cho hóa đơn này sẽ xuất hiện tại đây sau khi được phân bổ."
    />

    <BaseCard v-else :padded="false">
      <div class="overflow-x-auto">
        <table class="min-w-full divide-y divide-slate-200 text-sm">
          <thead class="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
            <tr>
              <th class="px-5 py-2.5">Thanh toán</th>
              <th class="px-5 py-2.5">Ngày</th>
              <th class="px-5 py-2.5">Phương thức</th>
              <th class="px-5 py-2.5">Trạng thái</th>
              <th class="px-5 py-2.5 text-right">Đã phân bổ</th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100">
            <tr v-for="payment in payments" :key="payment.id" class="hover:bg-slate-50">
              <td class="px-5 py-2.5 font-medium text-slate-800">
                <RouterLink
                  :to="{ name: 'payment-detail', params: { id: payment.id } }"
                  class="text-brand-600 hover:underline"
                >
                  #{{ payment.id }}
                </RouterLink>
              </td>
              <td class="px-5 py-2.5 text-slate-600">{{ payment.paymentDate }}</td>
              <td class="px-5 py-2.5 text-slate-600">{{ payment.method }}</td>
              <td class="px-5 py-2.5">
                <BaseBadge :tone="paymentTone(payment.status)">{{ payment.status }}</BaseBadge>
              </td>
              <td class="px-5 py-2.5 text-right text-slate-700">
                {{ formatVndWithSymbol(payment.allocations.find((a) => a.invoiceId === invoiceId)?.amount ?? '0') }}
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </BaseCard>
  </div>
</template>