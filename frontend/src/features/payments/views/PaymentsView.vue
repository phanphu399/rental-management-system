<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { formatVndWithSymbol } from '@/core/money'
import { listContracts } from '@/features/contracts/api'
import type { Contract } from '@/features/contracts/types'
import { usePaymentStore } from '../store'
import PageHeader from '@/core/ui/PageHeader.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseButton from '@/core/ui/BaseButton.vue'
import BaseBadge from '@/core/ui/BaseBadge.vue'
import BaseSelect from '@/core/ui/BaseSelect.vue'
import EmptyState from '@/core/ui/EmptyState.vue'
import { paymentTone, contractStatusLabel } from '@/core/ui/status'

const store = usePaymentStore()
const contracts = ref<Contract[]>([])
const selectedContractId = ref<number | null>(null)
const loadFailed = ref(false)

onMounted(async () => {
  try {
    const result = await listContracts({}, 0, 100)
    contracts.value = result.content
    if (contracts.value.length > 0) {
      selectedContractId.value = contracts.value[0].id
      await store.fetchByContract(selectedContractId.value).catch(() => {})
    }
  } catch {
    loadFailed.value = true
  }
})

async function onSelectContract(): Promise<void> {
  if (selectedContractId.value != null) {
    await store.fetchByContract(selectedContractId.value).catch(() => {})
  }
}
</script>

<template>
  <div class="space-y-6">
    <PageHeader title="Thanh toán" description="Ghi nhận và xem xét thanh toán theo hợp đồng.">
      <template #actions>
        <RouterLink to="/payments/new">
          <BaseButton icon="plus">Ghi nhận thanh toán</BaseButton>
        </RouterLink>
      </template>
    </PageHeader>

    <div class="max-w-xs">
      <BaseSelect
        id="contractSelect"
        v-model="selectedContractId"
        label="Hợp đồng"
        @change="onSelectContract"
      >
        <option v-for="contract in contracts" :key="contract.id" :value="contract.id">
          #{{ contract.id }} &middot; Phòng {{ contract.roomId }} &middot; {{ contractStatusLabel[contract.status] ?? contract.status }}
        </option>
      </BaseSelect>
    </div>

    <p v-if="store.errorMessage" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">{{ store.errorMessage }}</p>
    <p v-else-if="loadFailed" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">Không thể tải danh sách hợp đồng.</p>

    <EmptyState
      v-if="!loadFailed && contracts.length === 0"
      icon="card"
      title="Chưa có hợp đồng"
      description="Hãy tạo hợp đồng trước khi ghi nhận thanh toán."
    />

    <div v-else-if="store.loading" class="space-y-3">
      <div v-for="i in 3" :key="i" class="h-12 animate-pulse rounded-xl border border-slate-200 bg-white shadow-card" />
    </div>

    <EmptyState
      v-else-if="!loadFailed && store.payments.length === 0"
      icon="card"
      title="Chưa có thanh toán nào được ghi nhận"
      description="Ghi nhận thanh toán đầu tiên cho hợp đồng này."
    />

    <BaseCard v-else :padded="false">
      <div class="overflow-x-auto">
        <table class="min-w-full divide-y divide-slate-200 text-sm">
          <thead class="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
            <tr>
              <th class="px-5 py-3">Mã</th>
              <th class="px-5 py-3">Ngày</th>
              <th class="px-5 py-3">Phương thức</th>
              <th class="px-5 py-3">Trạng thái</th>
              <th class="px-5 py-3 text-right">Số tiền</th>
              <th class="px-5 py-3"></th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100">
            <tr v-for="payment in store.payments" :key="payment.id" class="hover:bg-slate-50">
              <td class="px-5 py-3 font-medium text-slate-800">#{{ payment.id }}</td>
              <td class="px-5 py-3 text-slate-600">{{ payment.paymentDate }}</td>
              <td class="px-5 py-3 text-slate-600">{{ payment.method }}</td>
              <td class="px-5 py-3">
                <BaseBadge :tone="paymentTone(payment.status)">{{ payment.status }}</BaseBadge>
              </td>
              <td class="whitespace-nowrap px-5 py-3 text-right font-medium text-slate-700">
                {{ formatVndWithSymbol(payment.amount) }}
              </td>
              <td class="whitespace-nowrap px-5 py-3 text-right">
                <RouterLink
                  :to="{ name: 'payment-detail', params: { id: payment.id } }"
                  class="text-sm font-medium text-brand-600 hover:underline"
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