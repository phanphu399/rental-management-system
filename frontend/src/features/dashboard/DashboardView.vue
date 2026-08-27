<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { formatVndWithSymbol, sumVnd } from '@/core/money'
import { useAuthStore } from '@/features/auth/authStore'
import { listBuildings } from '@/features/buildings/api'
import { fetchRevenue, fetchOccupancy, fetchDebt } from '@/features/reports/api'
import type { DebtRow } from '@/features/reports/types'
import { listInvoices } from '@/features/billing/api'
import { getMyDebt } from '@/features/payments/api'
import type { Invoice } from '@/features/billing/types'
import type { DebtContract } from '@/features/payments/types'
import PageHeader from '@/core/ui/PageHeader.vue'
import StatCard from '@/core/ui/StatCard.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseBadge from '@/core/ui/BaseBadge.vue'
import EmptyState from '@/core/ui/EmptyState.vue'
import AppIcon from '@/core/ui/AppIcon.vue'
import { invoiceTone, invoiceStatusLabel } from '@/core/ui/status'

const auth = useAuthStore()

const isLandlord = computed(() => auth.isLandlord)

const buildingCount = ref(0)
const activeBuildingCount = ref(0)
const occupiedCount = ref(0)
const totalRooms = ref(0)
const occupancyRate = ref<number | null>(null)
const revenueInvoiced = ref('0')
const revenueCollected = ref('0')

const invoices = ref<Invoice[]>([])
const buildingNames = ref(new Map<number, string>())
const buildingDebt = ref<DebtRow[]>([])
const contractDebt = ref<DebtContract[]>([])
const loading = ref(true)
const loadFailed = ref(false)

function monthRange(): { from: string; to: string } {
  const now = new Date()
  const from = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-01`
  const to = new Date(now.getFullYear(), now.getMonth() + 1, 0).toISOString().slice(0, 10)
  return { from, to }
}

async function loadLandlord(): Promise<void> {
  const { from, to } = monthRange()
  const [buildings, revenue, occupancy, debt, recent] = await Promise.all([
    listBuildings(0, 100).catch(() => null),
    fetchRevenue(from, to).catch(() => null),
    fetchOccupancy(from, to).catch(() => null),
    fetchDebt().catch(() => null),
    listInvoices({}, 0, 5).catch(() => null)
  ])

  if (buildings) {
    buildingCount.value = buildings.page.totalElements
    activeBuildingCount.value = buildings.content.filter((b) => b.status === 'ACTIVE').length
    buildingNames.value = new Map(buildings.content.map((b) => [b.id, b.name]))
  }
  if (revenue && revenue.content.length > 0) {
    revenueInvoiced.value = sumVnd(revenue.content.map((r) => r.totalInvoiced))
    revenueCollected.value = sumVnd(revenue.content.map((r) => r.totalCollected))
  }
  const occ = occupancy?.content.at(-1)
  if (occ) {
    occupiedCount.value = occ.occupiedRooms
    totalRooms.value = occ.totalRooms
    occupancyRate.value = occ.occupancyRate
  }
  if (debt) buildingDebt.value = debt
  if (recent) invoices.value = recent.content
}

async function loadTenant(): Promise<void> {
  const [debt, recent] = await Promise.all([
    getMyDebt().catch(() => null),
    listInvoices({}, 0, 5).catch(() => null)
  ])
  if (debt) contractDebt.value = debt
  if (recent) invoices.value = recent.content
}

onMounted(async () => {
  try {
    if (isLandlord.value) await loadLandlord()
    else await loadTenant()
  } catch {
    loadFailed.value = true
  } finally {
    loading.value = false
  }
})

const totalOutstanding = computed(() =>
  isLandlord.value
    ? sumVnd(buildingDebt.value.map((d) => d.totalOutstanding))
    : sumVnd(contractDebt.value.map((d) => d.totalOutstanding))
)
const totalOverdue = computed(() =>
  isLandlord.value
    ? sumVnd(buildingDebt.value.map((d) => d.overdueAmount))
    : sumVnd(contractDebt.value.map((d) => d.overdueAmount))
)

const activeContracts = computed(
  () => invoices.value.filter((i) => i.status !== 'CANCELLED').length
)

interface DebtDisplay {
  id: string
  label: string
  totalOutstanding: string
  overdueAmount: string
}

const debtDisplay = computed<DebtDisplay[]>(() => {
  if (isLandlord.value) {
    return buildingDebt.value.map((row) => ({
      id: `building-${row.buildingId}`,
      label: buildingNames.value.get(row.buildingId) ?? `Tòa nhà #${row.buildingId}`,
      totalOutstanding: row.totalOutstanding,
      overdueAmount: row.overdueAmount
    }))
  }
  return contractDebt.value.map((row) => ({
    id: `contract-${row.contractId}`,
    label: `Hợp đồng #${row.contractId}`,
    totalOutstanding: row.totalOutstanding,
    overdueAmount: row.overdueAmount
  }))
})

function formattedRate(): string {
  return occupancyRate.value == null ? '—' : `${Math.round(occupancyRate.value)}%`
}

function greeting(): string {
  const hour = new Date().getHours()
  if (hour < 12) return 'Chào buổi sáng'
  if (hour < 18) return 'Chào buổi chiều'
  return 'Chào buổi tối'
}
</script>

<template>
  <div class="space-y-6">
    <PageHeader
      :title="`${greeting()}, ${auth.user?.email?.split('@')[0] ?? 'bạn'}`"
      :description="isLandlord ? 'Đây là tổng quan tình hình nhà trọ của bạn hôm nay.' : 'Đây là tổng quan tình hình thuê nhà của bạn hôm nay.'"
    >
      <template #actions>
        <template v-if="isLandlord">
          <RouterLink to="/invoices/new">
            <BaseButton variant="secondary" icon="zap">Tạo hóa đơn</BaseButton>
          </RouterLink>
          <RouterLink to="/buildings/new">
            <BaseButton icon="plus">Thêm tòa nhà</BaseButton>
          </RouterLink>
        </template>
        <RouterLink v-else to="/maintenance/new">
          <BaseButton icon="plus">Báo sự cố</BaseButton>
        </RouterLink>
      </template>
    </PageHeader>

    <p v-if="loadFailed" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">
      Không thể tải bảng điều khiển. Vui lòng thử lại.
    </p>

    <!-- Stat cards -->
    <div v-if="!loading && !loadFailed" class="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
      <template v-if="isLandlord">
        <StatCard label="Tòa nhà" :value="String(buildingCount)" :sub="`${activeBuildingCount} đang hoạt động`" icon="building" tone="brand" />
        <StatCard label="Công suất" :value="formattedRate()" :sub="`${occupiedCount}/${totalRooms} phòng`" icon="home" tone="sky" />
        <StatCard label="Còn thiếu" :value="formatVndWithSymbol(totalOutstanding)" icon="wallet" tone="amber" />
        <StatCard label="Quá hạn" :value="formatVndWithSymbol(totalOverdue)" icon="trending-down" tone="red" />
      </template>
      <template v-else>
        <StatCard label="Số dư còn thiếu" :value="formatVndWithSymbol(totalOutstanding)" icon="wallet" tone="amber" />
        <StatCard label="Quá hạn" :value="formatVndWithSymbol(totalOverdue)" icon="trending-down" tone="red" />
        <StatCard label="Hóa đơn" :value="String(invoices.length)" icon="receipt" tone="sky" />
        <StatCard label="Yêu cầu đang mở" :value="String(activeContracts)" icon="wrench" tone="violet" />
      </template>
    </div>

    <div v-else-if="!loadFailed" class="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
      <div v-for="i in 4" :key="i" class="h-28 animate-pulse rounded-xl border border-slate-200 bg-white shadow-card" />
    </div>

    <!-- Revenue strip (landlord only) -->
    <div v-if="isLandlord && !loading && !loadFailed" class="grid grid-cols-1 gap-4 sm:grid-cols-2">
      <BaseCard>
        <div class="flex items-center justify-between">
          <div>
            <p class="text-xs font-semibold uppercase tracking-wide text-slate-500">Đã xuất hóa đơn tháng này</p>
            <p class="mt-1 text-xl font-bold text-slate-900">{{ formatVndWithSymbol(revenueInvoiced) }}</p>
          </div>
          <span class="inline-flex h-10 w-10 items-center justify-center rounded-lg bg-brand-50 text-brand-600">
            <AppIcon name="receipt" :size="20" />
          </span>
        </div>
      </BaseCard>
      <BaseCard>
        <div class="flex items-center justify-between">
          <div>
            <p class="text-xs font-semibold uppercase tracking-wide text-slate-500">Đã thu tháng này</p>
            <p class="mt-1 text-xl font-bold text-emerald-600">{{ formatVndWithSymbol(revenueCollected) }}</p>
          </div>
          <span class="inline-flex h-10 w-10 items-center justify-center rounded-lg bg-emerald-50 text-emerald-600">
            <AppIcon name="trending-up" :size="20" />
          </span>
        </div>
      </BaseCard>
    </div>

    <!-- Recent activity -->
    <div class="grid grid-cols-1 gap-6 lg:grid-cols-3">
      <div class="lg:col-span-2">
        <BaseCard :padded="false">
          <div class="flex items-center justify-between border-b border-slate-100 px-5 py-4">
            <h3 class="text-sm font-semibold text-slate-800">Hóa đơn gần đây</h3>
            <RouterLink
              :to="isLandlord ? '/invoices' : '/my-invoices'"
              class="inline-flex items-center gap-1 text-sm font-medium text-brand-600 hover:text-brand-700"
            >
              Xem tất cả <AppIcon name="arrow-right" :size="14" />
            </RouterLink>
          </div>

          <p v-if="loading" class="px-5 py-8 text-sm text-slate-500">Đang tải...</p>
          <EmptyState
            v-else-if="!loadFailed && invoices.length === 0"
            icon="receipt"
            title="Chưa có hóa đơn"
            description="Hóa đơn sẽ xuất hiện tại đây sau khi được tạo."
          >
            <RouterLink v-if="isLandlord" to="/invoices/new">
              <BaseButton size="sm" icon="plus">Tạo hóa đơn</BaseButton>
            </RouterLink>
          </EmptyState>

          <div v-else-if="invoices.length > 0" class="overflow-x-auto">
            <table class="min-w-full divide-y divide-slate-200 text-sm">
              <thead class="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
                <tr>
                  <th class="px-5 py-2.5">#</th>
                  <th class="px-5 py-2.5">Kỳ</th>
                  <th class="px-5 py-2.5">Phòng</th>
                  <th class="px-5 py-2.5">Trạng thái</th>
                  <th class="px-5 py-2.5 text-right">Tổng</th>
                </tr>
              </thead>
              <tbody class="divide-y divide-slate-100">
                <tr v-for="invoice in invoices" :key="invoice.id" class="hover:bg-slate-50">
                  <td class="px-5 py-3 font-medium text-slate-800">
                    <RouterLink :to="{ name: 'invoice-detail', params: { id: invoice.id } }" class="hover:text-brand-600 hover:underline">
                      #{{ invoice.id }}
                    </RouterLink>
                  </td>
                  <td class="px-5 py-3 text-slate-600">{{ invoice.billingPeriod }}</td>
                  <td class="px-5 py-3 text-slate-600">Phòng {{ invoice.roomId }}</td>
                  <td class="px-5 py-3">
                    <BaseBadge :tone="invoiceTone(invoice.status)">{{ invoiceStatusLabel[invoice.status] ?? invoice.status }}</BaseBadge>
                  </td>
                  <td class="px-5 py-3 text-right font-medium text-slate-700">{{ formatVndWithSymbol(invoice.total) }}</td>
                </tr>
              </tbody>
            </table>
          </div>
        </BaseCard>
      </div>

      <div>
        <BaseCard :padded="false">
          <div class="flex items-center justify-between border-b border-slate-100 px-5 py-4">
            <h3 class="text-sm font-semibold text-slate-800">Tóm tắt công nợ</h3>
            <RouterLink
              :to="isLandlord ? '/debt' : '/my-invoices'"
              class="inline-flex items-center gap-1 text-sm font-medium text-brand-600 hover:text-brand-700"
            >
              Xem tất cả <AppIcon name="arrow-right" :size="14" />
            </RouterLink>
          </div>

          <p v-if="loading" class="px-5 py-8 text-sm text-slate-500">Đang tải...</p>
          <EmptyState
            v-else-if="!loadFailed && debtDisplay.length === 0"
            icon="check"
            title="Đã thanh toán đủ"
            description="Hiện không có khoản còn thiếu nào."
          />
          <div v-else-if="debtDisplay.length > 0" class="divide-y divide-slate-100">
            <div v-for="row in debtDisplay" :key="row.id" class="flex items-center justify-between gap-3 px-5 py-3.5">
              <div class="min-w-0">
                <p class="truncate text-sm font-medium text-slate-800">{{ row.label }}</p>
                <p v-if="Number(row.overdueAmount) > 0" class="text-xs text-red-600">
                  Quá hạn {{ formatVndWithSymbol(row.overdueAmount) }}
                </p>
                <p v-else class="text-xs text-emerald-600">Đúng hạn</p>
              </div>
              <p class="shrink-0 text-sm font-semibold text-slate-800">
                {{ formatVndWithSymbol(row.totalOutstanding) }}
              </p>
            </div>
          </div>
        </BaseCard>
      </div>
    </div>
  </div>
</template>