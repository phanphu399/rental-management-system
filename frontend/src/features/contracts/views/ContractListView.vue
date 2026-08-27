<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { formatVndWithSymbol } from '@/core/money'
import { useContractsStore } from '../store'
import type { Contract, ContractStatus } from '../types'
import PageHeader from '@/core/ui/PageHeader.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseButton from '@/core/ui/BaseButton.vue'
import BaseBadge from '@/core/ui/BaseBadge.vue'
import EmptyState from '@/core/ui/EmptyState.vue'
import AppPagination from '@/core/ui/AppPagination.vue'
import { contractTone, contractStatusLabel } from '@/core/ui/status'
import { viewPdf } from '@/core/http/pdfExport'

const store = useContractsStore()
const loadFailed = ref(false)
const status = ref<ContractStatus | ''>('')
const search = ref('')
const currentPage = ref(1)
const pageSize = 20

const statusOptions: { value: ContractStatus | ''; label: string }[] = [
  { value: '', label: 'Tất cả trạng thái' },
  { value: 'ACTIVE', label: 'Đang hoạt động' },
  { value: 'EXPIRED', label: 'Đã hết hạn' },
  { value: 'TERMINATED', label: 'Đã chấm dứt' }
]

const filterClass = 'rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm text-slate-800 shadow-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500'

function loadData(): void {
  const filters: Record<string, string | number> = {}
  if (status.value) filters.status = status.value
  store.fetchContracts(filters, currentPage.value - 1, pageSize).catch(() => {
    loadFailed.value = true
  })
}

onMounted(loadData)

function onFilterChange(): void {
  currentPage.value = 1
  loadData()
}

function onPageChange(page: number): void {
  currentPage.value = page
  loadData()
}

const filteredContracts = computed(() => {
  if (!search.value) return store.contracts
  const q = search.value.toLowerCase()
  return store.contracts.filter((c) =>
    String(c.roomId).includes(q) ||
    c.startDate.includes(q) ||
    c.endDate.includes(q) ||
    tenantNames(c).toLowerCase().includes(q)
  )
})

function tenantNames(contract: Contract): string {
  const leads = contract.tenants.filter((t) => t.lead)
  const others = contract.tenants.filter((t) => !t.lead)
  return [...leads, ...others].map((t) => `#${t.tenantId}`).join(', ')
}

function canTerminate(contract: Contract): boolean {
  return contract.status === 'ACTIVE'
}
</script>

<template>
  <div class="space-y-6">
    <PageHeader title="Hợp đồng" description="Thỏa thuận cho thuê và thời gian lưu trú.">
      <template #actions>
        <RouterLink :to="{ name: 'contract-new' }">
          <BaseButton icon="plus">Thêm hợp đồng</BaseButton>
        </RouterLink>
      </template>
    </PageHeader>

    <BaseCard>
      <div class="flex flex-wrap items-end gap-4">
        <div class="flex-1 min-w-[200px]">
          <label for="searchFilter" class="block text-xs font-medium text-slate-600">Tìm kiếm</label>
          <input
            id="searchFilter"
            v-model="search"
            type="text"
            placeholder="Mã phòng, khách thuê, ngày..."
            :class="filterClass"
            @keyup.enter="onFilterChange"
          />
        </div>
        <div class="min-w-[160px]">
          <label for="statusFilter" class="block text-xs font-medium text-slate-600">Trạng thái</label>
          <select id="statusFilter" v-model="status" :class="filterClass" @change="onFilterChange">
            <option v-for="option in statusOptions" :key="option.value" :value="option.value">
              {{ option.label }}
            </option>
          </select>
        </div>
        <BaseButton variant="secondary" icon="search" @click="onFilterChange">Lọc</BaseButton>
      </div>
    </BaseCard>

    <p v-if="store.errorMessage" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">{{ store.errorMessage }}</p>
    <p v-else-if="loadFailed" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">Không thể tải danh sách hợp đồng.</p>

    <BaseCard v-if="store.loading" :padded="false">
      <div class="space-y-3 p-5">
        <div v-for="i in 3" :key="i" class="h-10 animate-pulse rounded-lg bg-slate-100" />
      </div>
    </BaseCard>

    <EmptyState
      v-else-if="!loadFailed && filteredContracts.length === 0"
      icon="contract"
      title="Không tìm thấy hợp đồng nào"
      description="Tạo hợp đồng để bắt đầu theo dõi lưu trú và tạo hóa đơn."
    >
      <RouterLink :to="{ name: 'contract-new' }">
        <BaseButton icon="plus">Thêm hợp đồng</BaseButton>
      </RouterLink>
    </EmptyState>

    <BaseCard v-else :padded="false">
      <div class="overflow-x-auto">
        <table class="min-w-full divide-y divide-slate-200 text-sm">
          <thead class="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
            <tr>
              <th class="px-5 py-3">Phòng</th>
              <th class="px-5 py-3">Kỳ</th>
              <th class="px-5 py-3">Tiền thuê</th>
              <th class="px-5 py-3">Khách thuê</th>
              <th class="px-5 py-3">Trạng thái</th>
              <th class="px-5 py-3"></th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100">
            <tr v-for="contract in filteredContracts" :key="contract.id" class="hover:bg-slate-50">
              <td class="px-5 py-3 font-medium text-slate-800">Phòng #{{ contract.roomId }}</td>
              <td class="whitespace-nowrap px-5 py-3 text-slate-600">{{ contract.startDate }} &rarr; {{ contract.endDate }}</td>
              <td class="whitespace-nowrap px-5 py-3 text-slate-600">{{ formatVndWithSymbol(contract.rentAmount) }}</td>
              <td class="px-5 py-3 text-slate-600">{{ tenantNames(contract) }}</td>
              <td class="px-5 py-3">
                <BaseBadge :tone="contractTone(contract.status)">{{ contractStatusLabel[contract.status] ?? contract.status }}</BaseBadge>
              </td>
              <td class="whitespace-nowrap px-5 py-3 text-right">
                <button
                  class="text-sm font-medium text-slate-600 hover:underline"
                  @click="viewPdf(`/api/v1/contracts/${contract.id}/export-pdf`)"
                >
                  In
                </button>
                <span class="mx-2 text-slate-300">|</span>
                <RouterLink
                  :to="{ name: 'contract-edit', params: { id: contract.id } }"
                  class="text-sm font-medium text-brand-600 hover:underline"
                >
                  Sửa
                </RouterLink>
                <template v-if="canTerminate(contract)">
                  <span class="mx-2 text-slate-300">|</span>
                  <RouterLink
                    :to="{ name: 'contract-terminate', params: { id: contract.id } }"
                    class="text-sm font-medium text-red-600 hover:underline"
                  >
                    Chấm dứt
                  </RouterLink>
                </template>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <AppPagination
        :current-page="currentPage"
        :total-pages="store.totalPages"
        :total-elements="store.totalElements"
        :per-page="pageSize"
        @update:current-page="onPageChange"
      />
    </BaseCard>
  </div>
</template>
