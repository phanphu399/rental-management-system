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
const toDefault = `${now.getUTCFullYear()}-${String(now.getUTCMonth() + 1).padStart(2, '0')}`
const fromDate = new Date(Date.UTC(now.getUTCFullYear(), now.getUTCMonth() - 11, 1))
const fromDefault = `${fromDate.getUTCFullYear()}-${String(fromDate.getUTCMonth() + 1).padStart(2, '0')}`

const from = ref(fromDefault)
const to = ref(toDefault)
const buildingId = ref<number | null>(null)
const meterType = ref<MeterType | ''>('')

function load(): void {
  loadFailed.value = false
  if (buildingId.value == null) return
  store.loadConsumption(buildingId.value, from.value || undefined, to.value || undefined, meterType.value || undefined)
    .catch(() => { loadFailed.value = true })
}

onMounted(() => { buildings.fetchBuildings().catch(() => undefined); load() })
watch([from, to, buildingId, meterType], load)
</script>

<template>
  <div class="mx-auto max-w-5xl space-y-6">
    <PageHeader title="Phân tích tiêu thụ" description="Lượng tiêu thụ theo phòng từ chỉ số đồng hồ FINAL.">
      <template #actions>
        <RouterLink to="/ai">
          <BaseButton variant="secondary" icon="arrow-left">Trợ lý AI</BaseButton>
        </RouterLink>
      </template>
    </PageHeader>

    <BaseCard>
      <div class="grid grid-cols-1 items-end gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <BaseSelect id="consBuilding" v-model="buildingId" label="Tòa nhà">
          <option :value="null" disabled>Chọn...</option>
          <option v-for="building in buildings.buildings" :key="building.id" :value="building.id">
            {{ building.name }}
          </option>
        </BaseSelect>
        <BaseInput id="consFrom" v-model="from" label="Từ" type="month" />
        <BaseInput id="consTo" v-model="to" label="Đến" type="month" />
        <BaseSelect id="consType" v-model="meterType" label="Loại đồng hồ">
          <option value="">Tất cả</option>
          <option value="ELECTRICITY">Điện</option>
          <option value="WATER">Nước</option>
        </BaseSelect>
      </div>
    </BaseCard>

    <p v-if="store.errorMessage" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">{{ store.errorMessage }}</p>
    <p v-else-if="loadFailed" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">Không thể tải dữ liệu tiêu thụ.</p>
    <p v-else-if="store.loading" class="text-sm text-slate-500">Đang tải dữ liệu tiêu thụ...</p>
    <EmptyState
      v-else-if="store.consumptionRows.length === 0"
      icon="zap"
      title="Không có dữ liệu tiêu thụ"
      description="Không có dữ liệu tiêu thụ cho tòa nhà và khoảng thời gian này."
    />

    <BaseCard v-else :padded="false">
      <div class="overflow-x-auto">
        <table class="min-w-full divide-y divide-slate-200 text-sm">
          <thead class="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
            <tr>
              <th class="px-5 py-2.5">Phòng</th>
              <th class="px-5 py-2.5 text-right">Lượng tiêu thụ</th>
              <th class="px-5 py-2.5 text-right">Chỉ số</th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100">
            <tr v-for="row in store.consumptionRows" :key="row.roomId" class="hover:bg-slate-50">
              <td class="px-5 py-2.5 font-medium text-slate-800">{{ row.roomCode ?? `Phòng #${row.roomId}` }}</td>
              <td class="px-5 py-2.5 text-right text-slate-600">{{ row.totalConsumption }}</td>
              <td class="px-5 py-2.5 text-right text-slate-600">{{ row.readingCount }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </BaseCard>
  </div>
</template>