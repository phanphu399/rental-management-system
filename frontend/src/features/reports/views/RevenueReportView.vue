<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { formatVndWithSymbol } from '@/core/money'
import { useBuildingsStore } from '@/features/buildings/store'
import { useReportsStore } from '../store'
import type { RevenueRow } from '../types'
import PageHeader from '@/core/ui/PageHeader.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseButton from '@/core/ui/BaseButton.vue'
import BaseInput from '@/core/ui/BaseInput.vue'
import BaseSelect from '@/core/ui/BaseSelect.vue'
import EmptyState from '@/core/ui/EmptyState.vue'

const store = useReportsStore()
const buildings = useBuildingsStore()
const loadFailed = ref(false)

const now = new Date()
const toDefault = `${now.getUTCFullYear()}-${String(now.getUTCMonth() + 1).padStart(2, '0')}`
const fromDate = new Date(Date.UTC(now.getUTCFullYear(), now.getUTCMonth() - 11, 1))
const fromDefault = `${fromDate.getUTCFullYear()}-${String(fromDate.getUTCMonth() + 1).padStart(2, '0')}`

const from = ref(fromDefault)
const to = ref(toDefault)
const buildingId = ref<number | null>(null)

function load(): void {
  loadFailed.value = false
  store
    .loadRevenue(from.value || undefined, to.value || undefined, buildingId.value ?? undefined)
    .catch(() => {
      loadFailed.value = true
    })
}

onMounted(() => {
  load()
  buildings.fetchBuildings().catch(() => undefined)
})

watch([from, to, buildingId], load)

function totalInvoiced(rows: RevenueRow[]): string {
  return rows.reduce((sum, row) => sum + BigInt(row.totalInvoiced || '0'), 0n).toString()
}

function totalCollected(rows: RevenueRow[]): string {
  return rows.reduce((sum, row) => sum + BigInt(row.totalCollected || '0'), 0n).toString()
}
</script>

<template>
  <div class="mx-auto max-w-5xl space-y-6">
    <PageHeader
      title="Báo cáo doanh thu"
      description="Doanh thu cộng dồn theo kỳ hóa đơn. Tổng đã thu là KPI riêng, không tính là doanh thu."
    >
      <template #actions>
        <RouterLink to="/reports">
          <BaseButton variant="secondary" icon="arrow-left">Tất cả báo cáo</BaseButton>
        </RouterLink>
      </template>
    </PageHeader>

    <BaseCard>
      <div class="grid grid-cols-1 items-end gap-4 sm:grid-cols-3">
        <BaseInput id="revenueFrom" v-model="from" label="Từ" type="month" />
        <BaseInput id="revenueTo" v-model="to" label="Đến" type="month" />
        <BaseSelect id="revenueBuilding" v-model="buildingId" label="Tòa nhà">
          <option :value="null">Tất cả tòa nhà</option>
          <option v-for="building in buildings.buildings" :key="building.id" :value="building.id">
            {{ building.name }}
          </option>
        </BaseSelect>
      </div>
    </BaseCard>

    <p v-if="store.errorMessage" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">{{ store.errorMessage }}</p>
    <p v-else-if="loadFailed" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">Không thể tải doanh thu.</p>
    <p v-else-if="store.loading" class="text-sm text-slate-500">Đang tải doanh thu...</p>
    <EmptyState
      v-else-if="store.revenueRows.length === 0"
      icon="chart"
      title="Không có dữ liệu doanh thu"
      description="Không có dữ liệu doanh thu trong khoảng này."
    />

    <template v-else>
      <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
        <BaseCard class="flex items-center justify-between">
          <p class="text-sm text-slate-600">Tổng đã xuất hóa đơn</p>
          <p class="text-lg font-bold text-slate-900">{{ formatVndWithSymbol(totalInvoiced(store.revenueRows)) }}</p>
        </BaseCard>
        <BaseCard class="flex items-center justify-between">
          <p class="text-sm text-slate-600">Tổng đã thu</p>
          <p class="text-lg font-bold text-slate-900">{{ formatVndWithSymbol(totalCollected(store.revenueRows)) }}</p>
        </BaseCard>
      </div>

      <BaseCard :padded="false">
        <div class="overflow-x-auto">
          <table class="min-w-full divide-y divide-slate-200 text-sm">
            <thead class="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
              <tr>
                <th class="px-5 py-2.5">Kỳ</th>
                <th class="px-5 py-2.5 text-right">Tổng đã xuất hóa đơn</th>
                <th class="px-5 py-2.5 text-right">Tổng đã thu</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-slate-100">
              <tr v-for="row in store.revenueRows" :key="row.billingPeriod" class="hover:bg-slate-50">
                <td class="px-5 py-2.5 font-medium text-slate-800">{{ row.billingPeriod }}</td>
                <td class="px-5 py-2.5 text-right text-slate-600">{{ formatVndWithSymbol(row.totalInvoiced) }}</td>
                <td class="px-5 py-2.5 text-right text-slate-600">{{ formatVndWithSymbol(row.totalCollected) }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </BaseCard>
    </template>
  </div>
</template>