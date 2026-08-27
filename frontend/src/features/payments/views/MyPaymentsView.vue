<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { formatVndWithSymbol } from '@/core/money'
import { usePaymentStore } from '../store'
import PageHeader from '@/core/ui/PageHeader.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseBadge from '@/core/ui/BaseBadge.vue'
import EmptyState from '@/core/ui/EmptyState.vue'
import { invoiceTone, invoiceStatusLabel } from '@/core/ui/status'

const store = usePaymentStore()
const loadFailed = ref(false)

onMounted(() => {
  // /debt is role-aware, so a tenant only ever sees their own contracts' debt.
  store.fetchDebt().catch(() => {
    loadFailed.value = true
  })
})
</script>

<template>
  <div class="mx-auto max-w-4xl space-y-6">
    <PageHeader title="Thanh toán của tôi" description="Số dư còn thiếu cho các hợp đồng của bạn." />

    <p v-if="store.debtError" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">{{ store.debtError }}</p>
    <p v-else-if="loadFailed" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">Không thể tải thanh toán.</p>
    <p v-else-if="store.debtLoading" class="text-sm text-slate-500">Đang tải thanh toán...</p>
    <EmptyState
      v-else-if="store.debt.length === 0"
      icon="check"
      title="Đã thanh toán đủ"
      description="Bạn không có số dư còn thiếu."
    />

    <BaseCard v-for="contract in store.debt" :key="contract.contractId" :padded="false">
      <div class="flex flex-wrap items-center justify-between gap-3 border-b border-slate-100 px-5 py-4">
        <h2 class="text-sm font-semibold text-slate-800">Hợp đồng #{{ contract.contractId }}</h2>
        <span class="text-sm text-slate-600">
          Còn thiếu: <b class="font-semibold text-slate-800">{{ formatVndWithSymbol(contract.totalOutstanding) }}</b>
        </span>
      </div>
      <div class="overflow-x-auto">
        <table class="min-w-full divide-y divide-slate-200 text-sm">
          <thead class="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
            <tr>
              <th class="px-5 py-2.5">Hóa đơn</th>
              <th class="px-5 py-2.5">Kỳ</th>
              <th class="px-5 py-2.5">Hạn thanh toán</th>
              <th class="px-5 py-2.5">Trạng thái</th>
              <th class="px-5 py-2.5 text-right">Tổng</th>
              <th class="px-5 py-2.5 text-right">Còn thiếu</th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100">
            <tr v-for="invoice in contract.invoices" :key="invoice.invoiceId" class="hover:bg-slate-50">
              <td class="px-5 py-2.5 font-medium text-slate-800">
                <RouterLink
                  :to="{ name: 'invoice-detail', params: { id: invoice.invoiceId } }"
                  class="text-brand-600 hover:underline"
                >
                  #{{ invoice.invoiceId }}
                </RouterLink>
              </td>
              <td class="px-5 py-2.5 text-slate-600">{{ invoice.billingPeriod }}</td>
              <td class="px-5 py-2.5 text-slate-600">
                {{ invoice.dueDate }}
                <span v-if="invoice.overdue" class="ml-1 text-xs font-medium text-red-600">quá hạn</span>
              </td>
              <td class="px-5 py-2.5">
                <BaseBadge :tone="invoiceTone(invoice.status)">{{ invoiceStatusLabel[invoice.status] ?? invoice.status }}</BaseBadge>
              </td>
              <td class="px-5 py-2.5 text-right text-slate-600">{{ formatVndWithSymbol(invoice.total) }}</td>
              <td class="px-5 py-2.5 text-right font-medium text-slate-800">{{ formatVndWithSymbol(invoice.outstanding) }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </BaseCard>
  </div>
</template>