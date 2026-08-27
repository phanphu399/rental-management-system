<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { formatVndWithSymbol } from '@/core/money'
import { useMaintenanceStore } from '../store'
import type { MaintenanceRequest } from '../types'
import PageHeader from '@/core/ui/PageHeader.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseButton from '@/core/ui/BaseButton.vue'
import BaseBadge from '@/core/ui/BaseBadge.vue'
import EmptyState from '@/core/ui/EmptyState.vue'
import AppIcon from '@/core/ui/AppIcon.vue'
import AppPagination from '@/core/ui/AppPagination.vue'
import { maintenanceTone, maintenanceStatusLabel } from '@/core/ui/status'

const store = useMaintenanceStore()
const loadFailed = ref(false)

const search = ref('')
const statusFilter = ref('')
const priorityFilter = ref('')
const currentPage = ref(1)
const pageSize = 20

const statusOptions = [
  { value: '', label: 'Tất cả trạng thái' },
  { value: 'SUBMITTED', label: 'Đã gửi' },
  { value: 'ASSIGNED', label: 'Đã phân công' },
  { value: 'IN_PROGRESS', label: 'Đang xử lý' },
  { value: 'COMPLETED', label: 'Hoàn thành' },
  { value: 'REJECTED', label: 'Từ chối' },
  { value: 'CANCELLED', label: 'Đã hủy' }
]

const priorityOptions = [
  { value: '', label: 'Tất cả mức ưu tiên' },
  { value: 'HIGH', label: 'Cao' },
  { value: 'MEDIUM', label: 'Trung bình' },
  { value: 'LOW', label: 'Thấp' }
]

const filterClass = 'mt-1 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm text-slate-800 shadow-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500'

function loadData(): void {
  store.fetchList({
    page: currentPage.value - 1,
    size: pageSize,
    search: search.value || undefined,
    status: statusFilter.value || undefined,
    priority: priorityFilter.value || undefined
  }).catch(() => {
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

function categoryLabel(request: MaintenanceRequest): string {
  return request.category.split('_').map((word) => word.charAt(0) + word.slice(1).toLowerCase()).join(' ')
}

function priorityTone(priority: string): 'gray' | 'green' | 'red' | 'amber' | 'blue' | 'violet' {
  if (priority === 'HIGH') return 'red'
  if (priority === 'MEDIUM') return 'amber'
  return 'gray'
}
</script>

<template>
  <div class="space-y-6">
    <PageHeader title="Yêu cầu bảo trì" description="Theo dõi yêu cầu sửa chữa trong các phòng cho thuê.">
      <template #actions>
        <RouterLink :to="{ name: 'maintenance-new' }">
          <BaseButton icon="plus">Yêu cầu mới</BaseButton>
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
            placeholder="Mô tả, mã phòng..."
            :class="filterClass"
            @change="onFilterChange"
          />
        </div>
        <div class="min-w-[160px]">
          <label for="statusFilter" class="block text-xs font-medium text-slate-600">Trạng thái</label>
          <select id="statusFilter" v-model="statusFilter" :class="filterClass" @change="onFilterChange">
            <option v-for="option in statusOptions" :key="option.value" :value="option.value">
              {{ option.label }}
            </option>
          </select>
        </div>
        <div class="min-w-[160px]">
          <label for="priorityFilter" class="block text-xs font-medium text-slate-600">Mức ưu tiên</label>
          <select id="priorityFilter" v-model="priorityFilter" :class="filterClass" @change="onFilterChange">
            <option v-for="option in priorityOptions" :key="option.value" :value="option.value">
              {{ option.label }}
            </option>
          </select>
        </div>
      </div>
    </BaseCard>

    <p v-if="store.errorMessage" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">{{ store.errorMessage }}</p>
    <p v-else-if="loadFailed" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">Không thể tải danh sách yêu cầu.</p>

    <div v-if="store.loading" class="space-y-3">
      <div v-for="i in 4" :key="i" class="h-14 animate-pulse rounded-xl border border-slate-200 bg-white shadow-card" />
    </div>

    <EmptyState
      v-else-if="!loadFailed && store.requests.length === 0"
      icon="wrench"
      title="Chưa có yêu cầu bảo trì"
      description="Các yêu cầu sửa chữa đã gửi sẽ hiển thị ở đây."
    >
      <RouterLink :to="{ name: 'maintenance-new' }">
        <BaseButton icon="plus">Yêu cầu mới</BaseButton>
      </RouterLink>
    </EmptyState>

    <BaseCard v-else :padded="false">
      <div class="overflow-x-auto">
        <table class="min-w-full divide-y divide-slate-200 text-sm">
          <thead class="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
            <tr>
              <th class="px-5 py-3">Phòng</th>
              <th class="px-5 py-3">Loại</th>
              <th class="px-5 py-3">Mức ưu tiên</th>
              <th class="px-5 py-3">Mô tả</th>
              <th class="px-5 py-3">Trạng thái</th>
              <th class="px-5 py-3 text-right">Chi phí</th>
              <th class="px-5 py-3"></th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100">
            <tr v-for="request in store.requests" :key="request.id" class="hover:bg-slate-50">
              <td class="px-5 py-3 font-medium text-slate-800">
                <span class="inline-flex items-center gap-2">
                  <AppIcon name="home" :size="15" class="text-slate-400" />
                  Phòng #{{ request.roomId }}
                </span>
              </td>
              <td class="px-5 py-3 text-slate-600">{{ categoryLabel(request) }}</td>
              <td class="px-5 py-3">
                <BaseBadge :tone="priorityTone(request.priority)">{{ request.priority }}</BaseBadge>
              </td>
              <td class="max-w-xs truncate px-5 py-3 text-slate-600" :title="request.description">
                {{ request.description }}
              </td>
              <td class="px-5 py-3">
                <BaseBadge :tone="maintenanceTone(request.status)">{{ maintenanceStatusLabel[request.status] ?? request.status }}</BaseBadge>
              </td>
              <td class="whitespace-nowrap px-5 py-3 text-right text-slate-600">
                {{ request.cost === null ? '—' : formatVndWithSymbol(request.cost) }}
              </td>
              <td class="whitespace-nowrap px-5 py-3 text-right">
                <RouterLink
                  :to="{ name: 'maintenance-detail', params: { id: request.id } }"
                  class="text-sm font-medium text-brand-600 hover:underline"
                >
                  Xem
                </RouterLink>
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
