<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { formatVndWithSymbol } from '@/core/money'
import { usePaymentStore } from '../store'
import PageHeader from '@/core/ui/PageHeader.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseButton from '@/core/ui/BaseButton.vue'
import BaseBadge from '@/core/ui/BaseBadge.vue'
import EmptyState from '@/core/ui/EmptyState.vue'
import { invoiceStatusLabel } from '@/core/ui/status'

const store = usePaymentStore()
const loadFailed = ref(false)

onMounted(() => {
  store.fetchDebt().catch(() => {
    loadFailed.value = true
  })
})

function overdueTone(overdue: boolean): 'red' | 'green' {
  return overdue ? 'red' : 'green'
}
</script>

<template>
  <div class="space-y-6">
    <PageHeader
      title="Tổng quan công nợ"
      description="Số dư còn thiếu tính theo từng hợp đồng (quá hạn tính so với hôm nay)."
    >
      <template #actions>
        <RouterLink to="/payments/new">
          <BaseButton icon="card">Ghi nhận thanh toán</BaseButton>
        </RouterLink>
      </template>
    </PageHeader>

    <p v-if="store.debtError" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">{{ store.debtError }}</p>
    <p v-else-if="loadFailed" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">Không thể tải công nợ.</p>

    <div v-if="store.debtLoading" class="space-y-4">
      <div v-for="i in 2" :key="i" class="h-40 animate-pulse rounded-xl border border-slate-200 bg-white shadow-card" />
    </div>

    <EmptyState
      v-else-if="!loadFailed && store.debt.length === 0"
      icon="check"
      title="Không có công nợ còn thiếu"
      description="Tất cả hóa đơn đã phát hành đều đã thanh toán đủ."
    />

    <div v-else class="space-y-4">
      <BaseCard v-for="contract in store.debt" :key="contract.contractId" :padded="false">
        <div class="flex flex-wrap items-center justify-between gap-2 border-b border-slate-100 px-5 py-4">
          <h2 class="text-sm font-semibold text-slate-800">Hợp đồng #{{ contract.contractId }}</h2>
          <div class="flex flex-wrap items-center gap-x-5 gap-y-1 text-sm">
            <span class="text-slate-600">
              Còn thiếu: <b class="text-slate-900">{{ formatVndWithSymbol(contract.totalOutstanding) }}</b>
            </span>
            <span class="text-slate-600">
              Quá hạn:
              <b :class="Number(contract.overdueAmount) > 0 ? 'text-red-600' : 'text-emerald-600'">
                {{ formatVndWithSymbol(contract.overdueAmount) }}
              </b>
            </span>
          </div>
        </div>
        <div class="overflow-x-auto">
          <table class="min-w-full divide-y divide-slate-200 text-sm">
            <thead class="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
              <tr>
                <th class="px-5 py-3">Hóa đơn</th>
                <th class="px-5 py-3">Kỳ</th>
                <th class="px-5 py-3">Hạn thanh toán</th>
                <th class="px-5 py-3">Trạng thái</th>
                <th class="px-5 py-3 text-right">Tổng</th>
                <th class="px-5 py-3 text-right">Còn thiếu</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-slate-100">
              <tr v-for="invoice in contract.invoices" :key="invoice.invoiceId" class="hover:bg-slate-50">
                <td class="px-5 py-3 font-medium text-slate-800">
                  <RouterLink
                    :to="{ name: 'invoice-detail', params: { id: invoice.invoiceId } }"
                    class="hover:text-brand-600 hover:underline"
                  >
                    #{{ invoice.invoiceId }}
                  </RouterLink>
                </td>
                <td class="px-5 py-3 text-slate-600">{{ invoice.billingPeriod }}</td>
                <td class="whitespace-nowrap px-5 py-3 text-slate-600">
                  {{ invoice.dueDate }}
                  <span v-if="invoice.overdue" class="ml-1 text-xs font-semibold uppercase text-red-600">quá hạn</span>
                </td>
                <td class="px-5 py-3">
                  <BaseBadge :tone="overdueTone(invoice.overdue)">
                    {{ invoiceStatusLabel[invoice.status] ?? invoice.status }}
                  </BaseBadge>
                </td>
                <td class="whitespace-nowrap px-5 py-3 text-right text-slate-600">{{ formatVndWithSymbol(invoice.total) }}</td>
                <td class="whitespace-nowrap px-5 py-3 text-right font-semibold text-slate-800">
                  {{ formatVndWithSymbol(invoice.outstanding) }}
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </BaseCard>
    </div>
  </div>
</template>