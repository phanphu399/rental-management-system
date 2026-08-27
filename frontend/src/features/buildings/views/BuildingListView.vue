<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useBuildingsStore } from '../store'
import PageHeader from '@/core/ui/PageHeader.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseButton from '@/core/ui/BaseButton.vue'
import BaseBadge from '@/core/ui/BaseBadge.vue'
import EmptyState from '@/core/ui/EmptyState.vue'
import AppIcon from '@/core/ui/AppIcon.vue'
import AppPagination from '@/core/ui/AppPagination.vue'
import { buildingTone, buildingStatusLabel } from '@/core/ui/status'

const store = useBuildingsStore()
const loadFailed = ref(false)

const search = ref('')
const currentPage = ref(1)
const pageSize = 20

const filterClass = 'mt-1 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm text-slate-800 shadow-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500'

function loadData(): void {
  store.fetchBuildings(currentPage.value - 1, pageSize).catch(() => {
    loadFailed.value = true
  })
}

onMounted(loadData)

function onSearch(): void {
  currentPage.value = 1
  loadData()
}

function onPageChange(page: number): void {
  currentPage.value = page
  loadData()
}

const filteredBuildings = computed(() => {
  if (!search.value) return store.buildings
  const q = search.value.toLowerCase()
  return store.buildings.filter((b) =>
    b.name.toLowerCase().includes(q) ||
    b.addressLine1?.toLowerCase().includes(q) ||
    b.ward?.toLowerCase().includes(q) ||
    b.district?.toLowerCase().includes(q) ||
    b.city?.toLowerCase().includes(q)
  )
})

function buildingAddress(building: { addressLine1: string; ward: string; district: string; city: string }): string {
  return [building.addressLine1, building.ward, building.district, building.city].filter(Boolean).join(', ')
}
</script>

<template>
  <div class="space-y-6">
    <PageHeader title="Tòa nhà" description="Quản lý các tòa nhà và phòng của bạn.">
      <template #actions>
        <RouterLink to="/buildings/new">
          <BaseButton icon="plus">Thêm tòa nhà</BaseButton>
        </RouterLink>
      </template>
    </PageHeader>

    <BaseCard>
      <div class="flex items-end gap-4">
        <div class="flex-1 min-w-[200px]">
          <label for="searchFilter" class="block text-xs font-medium text-slate-600">Tìm kiếm</label>
          <input
            id="searchFilter"
            v-model="search"
            type="text"
            placeholder="Tên tòa nhà, địa chỉ, phường, quận..."
            :class="filterClass"
            @keyup.enter="onSearch"
          />
        </div>
        <BaseButton variant="secondary" icon="search" @click="onSearch">Tìm</BaseButton>
      </div>
    </BaseCard>

    <p v-if="store.errorMessage" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">
      {{ store.errorMessage }}
    </p>
    <p v-else-if="loadFailed" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">
      Không thể tải danh sách tòa nhà.
    </p>

    <div v-if="store.loading" class="grid grid-cols-1 gap-4 md:grid-cols-2 xl:grid-cols-3">
      <div v-for="i in 3" :key="i" class="h-44 animate-pulse rounded-xl border border-slate-200 bg-white shadow-card" />
    </div>

    <EmptyState
      v-else-if="!loadFailed && filteredBuildings.length === 0"
      icon="building"
      title="Chưa có tòa nhà nào"
      description="Thêm tòa nhà đầu tiên của bạn để bắt đầu quản lý phòng, hợp đồng và hóa đơn."
    >
      <RouterLink to="/buildings/new">
        <BaseButton icon="plus">Thêm tòa nhà đầu tiên</BaseButton>
      </RouterLink>
    </EmptyState>

    <div v-else class="grid grid-cols-1 gap-4 md:grid-cols-2 xl:grid-cols-3">
      <BaseCard v-for="building in filteredBuildings" :key="building.id" :padded="false">
        <div class="p-5">
          <div class="flex items-start justify-between gap-3">
            <div class="flex items-center gap-3">
              <span class="inline-flex h-10 w-10 shrink-0 items-center justify-center rounded-lg bg-brand-50 text-brand-600">
                <AppIcon name="building" :size="20" />
              </span>
              <div>
                <h2 class="text-base font-bold text-slate-900">{{ building.name }}</h2>
                <p class="text-sm text-slate-500">{{ buildingAddress(building) }}</p>
              </div>
            </div>
            <BaseBadge :tone="buildingTone(building.status)">{{ buildingStatusLabel[building.status] }}</BaseBadge>
          </div>
        </div>
        <div class="flex items-center justify-between border-t border-slate-100 bg-slate-50/60 px-5 py-3">
          <RouterLink
            :to="{ name: 'rooms', params: { buildingId: building.id } }"
            class="inline-flex items-center gap-1.5 text-sm font-medium text-brand-600 hover:text-brand-700"
          >
            <AppIcon name="home" :size="16" /> Phòng
          </RouterLink>
          <RouterLink
            :to="{ name: 'building-edit', params: { id: building.id } }"
            class="text-sm font-medium text-slate-500 hover:text-slate-700"
          >
            Sửa
          </RouterLink>
        </div>
      </BaseCard>
    </div>

    <AppPagination
      v-if="!store.loading && !loadFailed"
      :current-page="currentPage"
      :total-pages="store.totalPages"
      :total-elements="store.totalElements"
      :per-page="pageSize"
      @update:current-page="onPageChange"
    />
  </div>
</template>
