<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { useBuildingsStore } from '@/features/buildings/store'
import { useAiStore } from '../store'
import type { MeterType } from '../types'
import PageHeader from '@/core/ui/PageHeader.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseButton from '@/core/ui/BaseButton.vue'
import BaseInput from '@/core/ui/BaseInput.vue'
import BaseSelect from '@/core/ui/BaseSelect.vue'
import EmptyState from '@/core/ui/EmptyState.vue'

const store = useAiStore()
const buildings = useBuildingsStore()
const loadFailed = ref(false)

const now = new Date()
const periodDefault = `${now.getUTCFullYear()}-${String(now.getUTCMonth() + 1).padStart(2, '0')}`

const period = ref(periodDefault)
const buildingId = ref<number | null>(null)
const meterType = ref<MeterType | ''>('')

function load(): void {
  loadFailed.value = false
  if (buildingId.value == null) return
  store.loadAnomalies(buildingId.value, period.value || undefined, meterType.value || undefined)
    .catch(() => { loadFailed.value = true })
}

onMounted(() => { buildings.fetchBuildings().catch(() => undefined); load() })
watch([period, buildingId, meterType], load)
</script>

<template>
  <div class="mx-auto max-w-5xl space-y-6">
    <PageHeader title="Phát hiện bất thường" description="Gợi ý tham khảo; không ảnh hưởng đến hóa đơn.">
      <template #actions>
        <RouterLink to="/ai">
          <BaseButton variant="secondary" icon="arrow-left">Trợ lý AI</BaseButton>
        </RouterLink>
      </template>
    </PageHeader>

    <BaseCard>
      <div class="grid grid-cols-1 items-end gap-4 sm:grid-cols-3">
        <BaseSelect id="anomBuilding" v-model="buildingId" label="Tòa nhà">
          <option :value="null" disabled>Chọn...</option>
          <option v-for="building in buildings.buildings" :key="building.id" :value="building.id">
            {{ building.name }}
          </option>
        </BaseSelect>
        <BaseInput id="anomPeriod" v-model="period" label="Kỳ" type="month" />
        <BaseSelect id="anomType" v-model="meterType" label="Loại đồng hồ">
          <option value="">Tất cả</option>
          <option value="ELECTRICITY">Điện</option>
          <option value="WATER">Nước</option>
        </BaseSelect>
      </div>
    </BaseCard>

    <p v-if="store.errorMessage" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">{{ store.errorMessage }}</p>
    <p v-else-if="loadFailed" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">Không thể tải dữ liệu bất thường.</p>
    <p v-else-if="store.loading" class="text-sm text-slate-500">Đang tải dữ liệu bất thường...</p>
    <EmptyState
      v-else-if="store.anomalyRows.length === 0"
      icon="check"
      title="Không có bất thường"
      description="Không tìm thấy bất thường nào cho tòa nhà và kỳ này."
    />

    <BaseCard v-else :padded="false">
      <div class="overflow-x-auto">
        <table class="min-w-full divide-y divide-slate-200 text-sm">
          <thead class="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
            <tr>
              <th class="px-5 py-2.5">Phòng</th>
              <th class="px-5 py-2.5 text-right">Lượng tiêu thụ</th>
              <th class="px-5 py-2.5 text-right">Trung bình cơ sở</th>
              <th class="px-5 py-2.5 text-right">Tỷ lệ</th>
              <th class="px-5 py-2.5">Độ tin cậy</th>
              <th class="px-5 py-2.5">Lý do</th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100">
            <tr v-for="row in store.anomalyRows" :key="row.roomId + row.period" class="hover:bg-slate-50">
              <td class="px-5 py-2.5 font-medium text-slate-800">{{ row.roomCode ?? `Phòng #${row.roomId}` }}</td>
              <td class="px-5 py-2.5 text-right text-slate-600">{{ row.consumption }}</td>
              <td class="px-5 py-2.5 text-right text-slate-600">{{ row.baselineAverage }}</td>
              <td class="px-5 py-2.5 text-right text-slate-600">{{ row.ratio.toFixed(2) }}x</td>
              <td class="px-5 py-2.5 text-slate-600">{{ row.confidence }}</td>
              <td class="px-5 py-2.5 text-slate-600">{{ row.reason }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </BaseCard>
  </div>
</template>