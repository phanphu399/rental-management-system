<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { formatVndWithSymbol } from '@/core/money'
import { useBillingStore } from '../store'
import PageHeader from '@/core/ui/PageHeader.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseBadge from '@/core/ui/BaseBadge.vue'
import EmptyState from '@/core/ui/EmptyState.vue'
import { invoiceTone, invoiceStatusLabel } from '@/core/ui/status'

const store = useBillingStore()
const loadFailed = ref(false)

onMounted(() => {
  // GET /invoices is role-aware: a tenant only ever sees invoices for their
  // own contracts. No filters are offered here (read-only, own scope).
  store.fetchInvoices().catch(() => {
    loadFailed.value = true
  })
})
</script>

<template>
  <div class="mx-auto max-w-4xl space-y-6">
    <PageHeader title="Hóa đơn của tôi" description="Xem hóa đơn chỉ đọc cho các hợp đồng của bạn." />

    <p v-if="store.errorMessage" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">{{ store.errorMessage }}</p>
    <p v-else-if="loadFailed" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">Không thể tải hóa đơn.</p>
    <p v-else-if="store.loading" class="text-sm text-slate-500">Đang tải hóa đơn...</p>
    <EmptyState
      v-else-if="store.invoices.length === 0"
      icon="receipt"
      title="Không tìm thấy hóa đơn."
      description="Hóa đơn cho các hợp đồng của bạn sẽ xuất hiện tại đây."
    />

    <BaseCard v-else :padded="false">
      <div class="overflow-x-auto">
        <table class="min-w-full divide-y divide-slate-200 text-sm">
          <thead class="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
            <tr>
              <th class="px-5 py-2.5">Mã</th>
              <th class="px-5 py-2.5">Kỳ</th>
              <th class="px-5 py-2.5">Phòng</th>
              <th class="px-5 py-2.5">Trạng thái</th>
              <th class="px-5 py-2.5">Tổng</th>
              <th class="px-5 py-2.5">Hạn thanh toán</th>
              <th class="px-5 py-2.5"></th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100">
            <tr v-for="invoice in store.invoices" :key="invoice.id" class="hover:bg-slate-50">
              <td class="px-5 py-2.5 font-medium text-slate-800">#{{ invoice.id }}</td>
              <td class="px-5 py-2.5 text-slate-600">{{ invoice.billingPeriod }}</td>
              <td class="whitespace-nowrap px-5 py-2.5 text-slate-700">
                {{ invoice.roomCode ?? '#' + invoice.roomId }}
                <span v-if="invoice.buildingName" class="block text-xs text-slate-500">{{ invoice.buildingName }}</span>
                <span v-if="invoice.buildingAddress" class="block text-xs text-slate-400">{{ invoice.buildingAddress }}</span>
              </td>
              <td class="px-5 py-2.5">
                <BaseBadge :tone="invoiceTone(invoice.status)">{{ invoiceStatusLabel[invoice.status] ?? invoice.status }}</BaseBadge>
              </td>
              <td class="px-5 py-2.5 text-slate-600">{{ formatVndWithSymbol(invoice.total) }}</td>
              <td class="px-5 py-2.5 text-slate-600">{{ invoice.dueDate ?? '—' }}</td>
              <td class="whitespace-nowrap px-5 py-2.5 text-right">
                <RouterLink
                  :to="{ name: 'invoice-detail', params: { id: invoice.id } }"
                  class="font-medium text-brand-600 hover:underline"
                >
                  Xem
                </RouterLink>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </BaseCard>
  </div>
</template>