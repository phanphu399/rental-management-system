<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { formatVndWithSymbol } from '@/core/money'
import { useBuildingsStore } from '@/features/buildings/store'
import { useReportsStore } from '../store'
import type { DebtRow } from '../types'
import PageHeader from '@/core/ui/PageHeader.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseButton from '@/core/ui/BaseButton.vue'
import BaseSelect from '@/core/ui/BaseSelect.vue'
import EmptyState from '@/core/ui/EmptyState.vue'

const store = useReportsStore()
const buildings = useBuildingsStore()
const loadFailed = ref(false)

const buildingId = ref<number | null>(null)
const overdueOnly = ref(false)

function load(): void {
  loadFailed.value = false
  store
    .loadDebt(buildingId.value ?? undefined, overdueOnly.value)
    .catch(() => {
      loadFailed.value = true
    })
}

onMounted(() => {
  load()
  buildings.fetchBuildings().catch(() => undefined)
})

watch([buildingId, overdueOnly], load)

function sumOutstanding(rows: DebtRow[]): string {
  return rows.reduce((sum, row) => sum + BigInt(row.totalOutstanding || '0'), 0n).toString()
}

function sumOverdue(rows: DebtRow[]): string {
  return rows.reduce((sum, row) => sum + BigInt(row.overdueAmount || '0'), 0n).toString()
}

function buildingName(id: number): string {
  return buildings.buildings.find((building) => building.id === id)?.name ?? `Tòa nhà #${id}`
}
</script>

<template>
  <div class="mx-auto max-w-5xl space-y-6">
    <PageHeader
      title="Báo cáo công nợ"
      description="Số tiền còn thiếu và quá hạn tổng hợp theo từng tòa nhà (quá hạn tính đến hôm nay)."
    >
      <template #actions>
        <RouterLink to="/reports">
          <BaseButton variant="secondary" icon="arrow-left">Tất cả báo cáo</BaseButton>
        </RouterLink>
      </template>
    </PageHeader>

    <BaseCard>
      <div class="flex flex-wrap items-end gap-4">
        <BaseSelect id="debtBuilding" v-model="buildingId" label="Tòa nhà" class="w-56">
          <option :value="null">Tất cả tòa nhà</option>
          <option v-for="building in buildings.buildings" :key="building.id" :value="building.id">
            {{ building.name }}
          </option>
        </BaseSelect>
        <label class="flex items-center gap-2 text-sm text-slate-700">
          <input
            v-model="overdueOnly"
            type="checkbox"
            class="h-4 w-4 rounded border-slate-300 text-brand-600 focus:ring-brand-500"
          />
          Chỉ quá hạn
        </label>
      </div>
    </BaseCard>

    <p v-if="store.errorMessage" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">{{ store.errorMessage }}</p>
    <p v-else-if="loadFailed" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">Không thể tải dữ liệu công nợ.</p>
    <p v-else-if="store.loading" class="text-sm text-slate-500">Đang tải dữ liệu công nợ...</p>
    <EmptyState
      v-else-if="store.debtRows.length === 0"
      icon="check"
      title="Đã thanh toán hết"
      description="Không có công nợ trong phạm vi đã chọn."
    />

    <template v-else>
      <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
        <BaseCard class="flex items-center justify-between">
          <p class="text-sm text-slate-600">Tổng còn thiếu</p>
          <p class="text-lg font-bold text-slate-900">{{ formatVndWithSymbol(sumOutstanding(store.debtRows)) }}</p>
        </BaseCard>
        <BaseCard class="flex items-center justify-between">
          <p class="text-sm text-slate-600">Tổng quá hạn</p>
          <p class="text-lg font-bold text-red-600">{{ formatVndWithSymbol(sumOverdue(store.debtRows)) }}</p>
        </BaseCard>
      </div>

      <BaseCard :padded="false">
        <div class="overflow-x-auto">
          <table class="min-w-full divide-y divide-slate-200 text-sm">
            <thead class="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
              <tr>
                <th class="px-5 py-2.5">Tòa nhà</th>
                <th class="px-5 py-2.5 text-right">Tổng còn thiếu</th>
                <th class="px-5 py-2.5 text-right">Số tiền quá hạn</th>
                <th class="px-5 py-2.5 text-right">Hóa đơn</th>
                <th class="px-5 py-2.5 text-right">Hóa đơn quá hạn</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-slate-100">
              <tr v-for="row in store.debtRows" :key="row.buildingId" class="hover:bg-slate-50">
                <td class="px-5 py-2.5 font-medium text-slate-800">{{ buildingName(row.buildingId) }}</td>
                <td class="px-5 py-2.5 text-right text-slate-600">{{ formatVndWithSymbol(row.totalOutstanding) }}</td>
                <td class="px-5 py-2.5 text-right text-slate-600">{{ formatVndWithSymbol(row.overdueAmount) }}</td>
                <td class="px-5 py-2.5 text-right text-slate-600">{{ row.invoiceCount }}</td>
                <td class="px-5 py-2.5 text-right text-slate-600">{{ row.overdueInvoiceCount }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </BaseCard>
    </template>
  </div>
</template>