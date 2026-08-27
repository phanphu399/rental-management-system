<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { formatVndWithSymbol } from '@/core/money'
import { listBuildings } from '@/features/buildings/api'
import { useBillingStore } from '../store'
import type { Building } from '@/features/buildings/types'
import type { MeterType, UtilityRate } from '../types'
import { meterTypeLabel } from '@/core/ui/status'
import PageHeader from '@/core/ui/PageHeader.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseButton from '@/core/ui/BaseButton.vue'
import BaseInput from '@/core/ui/BaseInput.vue'
import BaseSelect from '@/core/ui/BaseSelect.vue'
import EmptyState from '@/core/ui/EmptyState.vue'

const store = useBillingStore()
const loadFailed = ref(false)

const buildingId = ref<number | undefined>(undefined)
const meterType = ref<MeterType | ''>('')
const buildings = ref<Building[]>([])

function buildingName(id: number): string {
  return buildings.value.find((b) => b.id === id)?.name ?? `#${id}`
}

const rateBuildingId = ref<number | undefined>(undefined)
const rateMeterType = ref<MeterType>('ELECTRICITY')
const rate = ref('')
const effectiveFrom = ref('')
const submitted = ref(false)

const meterTypeOptions: { value: MeterType | ''; label: string }[] = [
  { value: '', label: 'Tất cả loại' },
  { value: 'ELECTRICITY', label: meterTypeLabel.ELECTRICITY },
  { value: 'WATER', label: meterTypeLabel.WATER }
]

function applyFilters(): void {
  store
    .fetchUtilityRates(buildingId.value, meterType.value || undefined)
    .catch(() => {
      loadFailed.value = true
    })
}

async function onSubmit(): Promise<void> {
  if (submitted.value) return
  if (rateBuildingId.value === undefined) return
  submitted.value = true
  try {
    await store.createRate({
      buildingId: rateBuildingId.value,
      meterType: rateMeterType.value,
      rate: rate.value.trim(),
      effectiveFrom: effectiveFrom.value
    })
    rate.value = ''
    effectiveFrom.value = ''
    await applyFilters()
  } catch {
    // error surfaced through store.utilityRateError
  } finally {
    submitted.value = false
  }
}

onMounted(() => {
  applyFilters()
  listBuildings(0, 100)
    .then((page) => {
      buildings.value = page.content
    })
    .catch(() => {
      // building options are non-fatal
    })
})
</script>

<template>
  <div class="mx-auto max-w-5xl space-y-6">
    <PageHeader title="Biểu giá tiện ích" description="Biểu giá theo từng tòa nhà (chỉ thêm mới), có hiệu lực theo tháng.">
      <template #actions>
        <RouterLink to="/invoices">
          <BaseButton variant="secondary" icon="arrow-left">Hóa đơn</BaseButton>
        </RouterLink>
      </template>
    </PageHeader>

    <p v-if="store.utilityRateError" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">{{ store.utilityRateError }}</p>
    <p v-else-if="loadFailed" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">Không thể tải biểu giá.</p>

    <BaseCard>
      <h2 class="text-sm font-semibold uppercase tracking-wide text-slate-500">Thêm giá</h2>
      <form class="mt-4 space-y-4" @submit.prevent="onSubmit">
        <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <BaseSelect id="rateBuildingId" v-model="rateBuildingId" label="Tòa nhà" required>
            <option :value="undefined" disabled>Chọn tòa nhà</option>
            <option v-for="building in buildings" :key="building.id" :value="building.id">{{ building.name }}</option>
          </BaseSelect>
          <BaseSelect id="rateMeterType" v-model="rateMeterType" label="Loại">
            <option value="ELECTRICITY">{{ meterTypeLabel.ELECTRICITY }}</option>
            <option value="WATER">{{ meterTypeLabel.WATER }}</option>
          </BaseSelect>
          <BaseInput
            id="rate"
            v-model="rate"
            label="Giá (VND/đơn vị)"
            type="text"
            inputmode="decimal"
            pattern="\d{1,12}(\.\d{1,2})?"
            required
          />
          <BaseInput id="effectiveFrom" v-model="effectiveFrom" label="Có hiệu lực từ" type="month" required />
        </div>
        <div class="flex items-center justify-end">
          <BaseButton type="submit" icon="plus" :disabled="submitted" :loading="submitted">
            {{ submitted ? 'Đang lưu...' : 'Tạo giá' }}
          </BaseButton>
        </div>
      </form>
    </BaseCard>

    <BaseCard :padded="false">
      <div class="flex flex-wrap items-center gap-3 border-b border-slate-100 px-5 py-4">
        <BaseSelect id="buildingFilter" v-model="buildingId" label="Tòa nhà" class="!mb-0 w-48" @change="applyFilters">
          <option :value="undefined">Tất cả tòa nhà</option>
          <option v-for="building in buildings" :key="building.id" :value="building.id">{{ building.name }}</option>
        </BaseSelect>
        <BaseSelect id="typeFilter" v-model="meterType" label="Loại" class="!mb-0 w-48" @change="applyFilters">
          <option v-for="option in meterTypeOptions" :key="option.value" :value="option.value">{{ option.label }}</option>
        </BaseSelect>
      </div>

      <p v-if="store.utilityRateLoading" class="px-5 py-6 text-sm text-slate-500">Đang tải biểu giá...</p>
      <EmptyState
        v-else-if="store.utilityRates.length === 0"
        icon="zap"
        title="Không tìm thấy biểu giá tiện ích."
        description="Thêm giá ở trên để bắt đầu tính tiền tiện ích."
      />
      <div v-else class="overflow-x-auto">
        <table class="min-w-full divide-y divide-slate-200 text-sm">
          <thead class="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
            <tr>
              <th class="px-5 py-2.5">Tòa nhà</th>
              <th class="px-5 py-2.5">Loại</th>
              <th class="px-5 py-2.5">Giá</th>
              <th class="px-5 py-2.5">Có hiệu lực từ</th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100">
            <tr v-for="item in store.utilityRates" :key="item.id" class="hover:bg-slate-50">
              <td class="px-5 py-2.5 font-medium text-slate-800">{{ buildingName(item.buildingId) }}</td>
              <td class="px-5 py-2.5 text-slate-600">{{ meterTypeLabel[item.meterType] }}</td>
              <td class="px-5 py-2.5 text-slate-600">{{ formatVndWithSymbol(item.rate) }}</td>
              <td class="px-5 py-2.5 text-slate-600">{{ item.effectiveFrom }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </BaseCard>
  </div>
</template>