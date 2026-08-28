<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { formatVndWithSymbol } from '@/core/money'
import { listBuildings } from '@/features/buildings/api'
import { listRooms } from '@/features/rooms/api'
import { listTenants } from '@/features/tenants/api'
import { useBillingStore } from '../store'
import type { Building } from '@/features/buildings/types'
import type { Room } from '@/features/rooms/types'
import type { Tenant } from '@/features/tenants/types'
import type { InvoiceFilters, InvoiceStatus } from '../types'
import PageHeader from '@/core/ui/PageHeader.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseButton from '@/core/ui/BaseButton.vue'
import BaseBadge from '@/core/ui/BaseBadge.vue'
import EmptyState from '@/core/ui/EmptyState.vue'
import AppPagination from '@/core/ui/AppPagination.vue'
import { invoiceTone, invoiceStatusLabel } from '@/core/ui/status'

const PER_PAGE = 20

const store = useBillingStore()
const loadFailed = ref(false)

const billingPeriod = ref('')
const status = ref<InvoiceStatus | ''>('')
const buildingId = ref<number | undefined>(undefined)
const roomId = ref<number | undefined>(undefined)
const tenantId = ref<number | undefined>(undefined)
const contractId = ref<string>('')
const page = ref(1)

const buildings = ref<Building[]>([])
const rooms = ref<Room[]>([])
const tenants = ref<Tenant[]>([])

const statusOptions: { value: InvoiceStatus | ''; label: string }[] = [
  { value: '', label: 'Tất cả trạng thái' },
  { value: 'DRAFT', label: 'Nháp' },
  { value: 'ISSUED', label: 'Đã phát hành' },
  { value: 'PARTIALLY_PAID', label: 'Đã thanh toán một phần' },
  { value: 'PAID', label: 'Đã thanh toán' },
  { value: 'CANCELLED', label: 'Đã hủy' }
]

const monthOptions = computed(() => {
  const now = new Date()
  const options: string[] = []
  for (let i = 0; i < 12; i++) {
    const d = new Date(now.getFullYear(), now.getMonth() - i, 1)
    options.push(`${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`)
  }
  return options
})

function currentFilters(): InvoiceFilters {
  return {
    billingPeriod: billingPeriod.value || undefined,
    status: status.value || undefined,
    buildingId: buildingId.value,
    roomId: roomId.value,
    tenantId: tenantId.value,
    contractId: contractId.value ? Number(contractId.value) : undefined
  }
}

function loadPage(target: number): void {
  store
    .fetchInvoices(currentFilters(), target - 1)
    .catch(() => {
      loadFailed.value = true
    })
}

function applyFilters(): void {
  loadFailed.value = false
  page.value = 1
  loadPage(1)
}

function changePage(next: number): void {
  if (next === page.value) return
  loadFailed.value = false
  page.value = next
  loadPage(next)
}

function clearFilters(): void {
  billingPeriod.value = ''
  status.value = ''
  buildingId.value = undefined
  roomId.value = undefined
  tenantId.value = undefined
  contractId.value = ''
  rooms.value = []
  applyFilters()
}

function onBuildingChange(): void {
  roomId.value = undefined
  rooms.value = []
  if (buildingId.value === undefined) return
  listRooms(buildingId.value, 0, 100)
    .then((result) => {
      rooms.value = result.content
    })
    .catch(() => {
      rooms.value = []
    })
}

onMounted(() => {
  applyFilters()
  Promise.all([listBuildings(0, 100), listTenants(0, 100)])
    .then(([buildingPage, tenantPage]) => {
      buildings.value = buildingPage.content
      tenants.value = tenantPage.content
    })
    .catch(() => {
      // filter options are non-fatal; the API still validates authorization
    })
})

const filterControlClass =
  'w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm text-slate-800 shadow-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500'
</script>

<template>
  <div class="space-y-6">
    <PageHeader title="Hóa đơn" description="Hóa đơn hàng tháng cho các phòng của bạn.">
      <template #actions>
        <RouterLink :to="{ name: 'utility-rates' }">
          <BaseButton variant="secondary" icon="gauge">Biểu giá tiện ích</BaseButton>
        </RouterLink>
        <RouterLink :to="{ name: 'invoice-new' }">
          <BaseButton icon="zap">Tạo hóa đơn</BaseButton>
        </RouterLink>
      </template>
    </PageHeader>

    <BaseCard>
      <div class="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 class="text-sm font-semibold text-slate-800">Bộ lọc</h2>
          <p class="mt-0.5 text-xs text-slate-500">Lọc hóa đơn theo kỳ, trạng thái, tòa nhà, phòng, khách thuê hoặc hợp đồng.</p>
        </div>
        <BaseButton variant="ghost" size="sm" icon="x" @click="clearFilters">Đặt lại bộ lọc</BaseButton>
      </div>
      <div class="mt-4 grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
        <div>
          <label for="periodFilter" class="block text-xs font-medium text-slate-600">Kỳ thanh toán</label>
          <select id="periodFilter" v-model="billingPeriod" :class="filterControlClass" @change="applyFilters">
            <option value="">Tất cả các kỳ</option>
            <option v-for="month in monthOptions" :key="month" :value="month">{{ month }}</option>
          </select>
        </div>
        <div>
          <label for="statusFilter" class="block text-xs font-medium text-slate-600">Trạng thái</label>
          <select id="statusFilter" v-model="status" :class="filterControlClass" @change="applyFilters">
            <option v-for="option in statusOptions" :key="option.value" :value="option.value">
              {{ option.label }}
            </option>
          </select>
        </div>
        <div>
          <label for="buildingFilter" class="block text-xs font-medium text-slate-600">Tòa nhà</label>
          <select
            id="buildingFilter"
            v-model="buildingId"
            :class="filterControlClass"
            @change="onBuildingChange(); applyFilters()"
          >
            <option :value="undefined">Tất cả tòa nhà</option>
            <option v-for="building in buildings" :key="building.id" :value="building.id">{{ building.name }}</option>
          </select>
        </div>
        <div>
          <label for="roomFilter" class="block text-xs font-medium text-slate-600">Phòng</label>
          <select id="roomFilter" v-model="roomId" :class="filterControlClass" @change="applyFilters">
            <option :value="undefined">Tất cả phòng</option>
            <option v-for="room in rooms" :key="room.id" :value="room.id">{{ room.roomCode }} (#{{ room.id }})</option>
          </select>
        </div>
        <div>
          <label for="tenantFilter" class="block text-xs font-medium text-slate-600">Khách thuê</label>
          <select id="tenantFilter" v-model="tenantId" :class="filterControlClass" @change="applyFilters">
            <option :value="undefined">Tất cả khách thuê</option>
            <option v-for="tenant in tenants" :key="tenant.id" :value="tenant.id">{{ tenant.fullName }}</option>
          </select>
        </div>
        <div>
          <label for="contractFilter" class="block text-xs font-medium text-slate-600">Mã hợp đồng</label>
          <input
            id="contractFilter"
            v-model="contractId"
            type="number"
            min="1"
            placeholder="Bất kỳ"
            :class="filterControlClass"
            @change="applyFilters"
          />
        </div>
      </div>
    </BaseCard>

    <p v-if="store.errorMessage" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">{{ store.errorMessage }}</p>
    <p v-else-if="loadFailed" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">Không thể tải hóa đơn.</p>

    <BaseCard v-if="store.loading" :padded="false">
      <div class="space-y-3 p-5">
        <div v-for="i in 5" :key="i" class="h-9 animate-pulse rounded-lg bg-slate-100" />
      </div>
    </BaseCard>

    <EmptyState
      v-else-if="!loadFailed && store.invoices.length === 0"
      icon="receipt"
      title="Không tìm thấy hóa đơn"
      description="Điều chỉnh bộ lọc hoặc tạo hóa đơn cho kỳ mới."
    >
      <RouterLink :to="{ name: 'invoice-new' }">
        <BaseButton icon="zap">Tạo hóa đơn</BaseButton>
      </RouterLink>
    </EmptyState>

    <BaseCard v-else :padded="false">
      <div class="overflow-x-auto">
        <table class="min-w-full divide-y divide-slate-200 text-sm">
          <thead class="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
            <tr>
              <th class="px-5 py-3">Mã</th>
              <th class="px-5 py-3">Kỳ</th>
              <th class="px-5 py-3">Phòng</th>
              <th class="px-5 py-3">Tòa nhà</th>
              <th class="px-5 py-3">Trạng thái</th>
              <th class="px-5 py-3 text-right">Tổng</th>
              <th class="px-5 py-3">Hạn thanh toán</th>
              <th class="px-5 py-3"></th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100">
            <tr v-for="invoice in store.invoices" :key="invoice.id" class="hover:bg-slate-50">
              <td class="px-5 py-3 font-medium text-slate-800">
                <RouterLink
                  :to="{ name: 'invoice-detail', params: { id: invoice.id } }"
                  class="hover:text-brand-600 hover:underline"
                >
                  #{{ invoice.id }}
                </RouterLink>
              </td>
              <td class="px-5 py-3 text-slate-600">{{ invoice.billingPeriod }}</td>
              <td class="whitespace-nowrap px-5 py-3 font-medium text-slate-700">
                {{ invoice.roomCode ?? '#' + invoice.roomId }}
              </td>
              <td class="px-5 py-3 text-slate-600">
                {{ invoice.buildingName ?? (invoice.buildingId ? '#' + invoice.buildingId : '—') }}
                <span v-if="invoice.buildingAddress" class="block whitespace-normal text-xs text-slate-400">
                  {{ invoice.buildingAddress }}
                </span>
              </td>
              <td class="px-5 py-3">
                <BaseBadge :tone="invoiceTone(invoice.status)">{{ invoiceStatusLabel[invoice.status] ?? invoice.status }}</BaseBadge>
              </td>
              <td class="whitespace-nowrap px-5 py-3 text-right font-medium text-slate-700">
                {{ formatVndWithSymbol(invoice.total) }}
              </td>
              <td class="px-5 py-3 text-slate-600">{{ invoice.dueDate ?? '—' }}</td>
              <td class="whitespace-nowrap px-5 py-3 text-right">
                <RouterLink
                  :to="{ name: 'invoice-detail', params: { id: invoice.id } }"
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
        v-if="store.totalPages > 0"
        :current-page="page"
        :total-pages="store.totalPages"
        :total-elements="store.totalElements"
        :per-page="PER_PAGE"
        @update:current-page="changePage"
      />
    </BaseCard>
  </div>
</template>