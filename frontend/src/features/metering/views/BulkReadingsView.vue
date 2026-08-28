<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { listBulkReadings, createReading, updateReading } from '../api'
import type { BulkReadingEntry, CreateReadingPayload } from '../types'
import { meterTypeLabel, meterReadingStatusLabel } from '@/core/ui/status'
import { useBuildingsStore } from '@/features/buildings/store'
import PageHeader from '@/core/ui/PageHeader.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseBadge from '@/core/ui/BaseBadge.vue'
import BaseSelect from '@/core/ui/BaseSelect.vue'
import BaseInput from '@/core/ui/BaseInput.vue'
import EmptyState from '@/core/ui/EmptyState.vue'

const buildingsStore = useBuildingsStore()

const buildingId = ref<number | undefined>(undefined)
const period = ref(new Date().toISOString().slice(0, 7))

const entries = ref<BulkReadingEntry[]>([])
const loading = ref(false)
const loadFailed = ref(false)
const errorMessage = ref<string | null>(null)
const savedNotice = ref<string | null>(null)

const values = ref<Record<string, string>>({})
const rowErrors = ref<Record<string, string>>({})
const rowSaving = ref<Record<string, boolean>>({})

onMounted(async () => {
  await buildingsStore.fetchBuildings(0, 200).catch(() => {})
  if (buildingsStore.buildings.length > 0 && buildingId.value === undefined) {
    buildingId.value = buildingsStore.buildings[0].id
  }
})

watch([buildingId, period], () => {
  load()
})

async function load(): Promise<void> {
  if (buildingId.value === undefined) {
    entries.value = []
    return
  }
  loading.value = true
  loadFailed.value = false
  errorMessage.value = null
  savedNotice.value = null
  try {
    entries.value = await listBulkReadings(buildingId.value, period.value)
    const next: Record<string, string> = {}
    for (const entry of entries.value) {
      if (entry.currentValue !== null) next[String(entry.meterId)] = entry.currentValue
    }
    values.value = next
  } catch {
    loadFailed.value = true
  } finally {
    loading.value = false
  }
}

const keyOf = (entry: BulkReadingEntry): string => String(entry.meterId)

function meterTone(entry: BulkReadingEntry): 'amber' | 'blue' {
  return entry.meterType === 'ELECTRICITY' ? 'amber' : 'blue'
}

function validate(entry: BulkReadingEntry, raw: string): string | null {
  const normalized = raw.replace(/,/g, '.').trim()
  if (!/^\d{1,15}(\.\d{1,3})?$/.test(normalized)) {
    return 'Giá trị không hợp lệ: tối đa 15 chữ số nguyên và 3 chữ số thập phân.'
  }
  if (entry.lastReadingValue !== null) {
    const prev = Number(entry.lastReadingValue)
    const cur = Number(normalized)
    if (!Number.isNaN(prev) && !Number.isNaN(cur) && cur < prev) {
      return `Nhỏ hơn chỉ số trước (${entry.lastReadingValue}).`
    }
  }
  return null
}

async function saveRow(entry: BulkReadingEntry): Promise<void> {
  const key = keyOf(entry)
  const raw = values.value[key] ?? ''
  const error = validate(entry, raw)
  if (error) {
    rowErrors.value = { ...rowErrors.value, [key]: error }
    return
  }
  rowSaving.value = { ...rowSaving.value, [key]: true }
  rowErrors.value = { ...rowErrors.value, [key]: '' }
  errorMessage.value = null
  savedNotice.value = null
  try {
    const payload: CreateReadingPayload = {
      readingDate: new Date().toISOString().slice(0, 10),
      billingPeriod: period.value,
      value: raw,
      source: 'MANUAL',
      note: null
    }
    if (entry.readingId !== null) {
      await updateReading(entry.meterId, entry.readingId, payload)
    } else {
      await createReading(entry.meterId, payload)
    }
    savedNotice.value = `Đã lưu chỉ số ${entry.roomCode} · ${entry.serialNumber} (kỳ ${period.value}).`
    await load()
  } catch {
    rowErrors.value = { ...rowErrors.value, [key]: 'Không thể lưu chỉ số.' }
  } finally {
    const next = { ...rowSaving.value }
    delete next[key]
    rowSaving.value = next
  }
}

function resetRow(entry: BulkReadingEntry): void {
  const key = keyOf(entry)
  const nextValues = { ...values.value }
  delete nextValues[key]
  const nextErrors = { ...rowErrors.value }
  delete nextErrors[key]
  values.value = nextValues
  rowErrors.value = nextErrors
}

function inputError(entry: BulkReadingEntry): string | null {
  return rowErrors.value[keyOf(entry)] || null
}
</script>

<template>
  <div class="space-y-6">
    <PageHeader title="Ghi chỉ số hàng loạt" description="Nhập chỉ số cho toàn bộ đồng hồ của một tòa nhà trong kỳ." />

    <BaseCard>
      <div class="flex flex-wrap items-end gap-4">
        <div class="w-64">
          <BaseSelect v-model.number="buildingId" label="Tòa nhà">
            <option v-if="buildingsStore.buildings.length === 0" :value="undefined" disabled>Tải tòa nhà...</option>
            <option v-for="building in buildingsStore.buildings" :key="building.id" :value="building.id">
              {{ building.name }}
            </option>
          </BaseSelect>
        </div>
        <div class="w-44">
          <BaseInput id="period" v-model="period" label="Kỳ thanh toán" type="month" required />
        </div>
      </div>
    </BaseCard>

    <p v-if="errorMessage" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">{{ errorMessage }}</p>
    <p v-if="loadFailed" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">Không thể tải danh sách đồng hồ.</p>
    <p v-if="savedNotice" class="rounded-lg bg-emerald-50 p-4 text-sm text-emerald-700">{{ savedNotice }}</p>

    <div
      v-if="entries.length"
      class="flex flex-wrap items-center gap-3 rounded-xl border border-slate-200 bg-white p-4 text-sm shadow-card"
    >
      <BaseBadge tone="gray">Tổng {{ entries.length }} đồng hồ</BaseBadge>
      <BaseBadge tone="green">{{ entries.filter((e) => e.readingId !== null).length }} đã có chỉ số kỳ này</BaseBadge>
      <BaseBadge tone="amber">{{ entries.filter((e) => e.readingId === null).length }} chưa có</BaseBadge>
    </div>

    <EmptyState
      v-if="!loading && !loadFailed && buildingId !== undefined && entries.length === 0"
      icon="gauge"
      title="Không có đồng hồ nào"
      description="Tòa nhà chưa có đồng hồ hoạt động hoặc không có phòng. Thêm đồng hồ để bắt đầu ghi chỉ số."
    />

    <EmptyState
      v-if="!loading && !loadFailed && buildingId === undefined"
      icon="building"
      title="Chưa chọn tòa nhà"
      description="Chọn tòa nhà để bắt đầu ghi chỉ số hàng loạt."
    />

    <BaseCard v-if="!loading && entries.length" :padded="false">
      <div class="overflow-x-auto">
        <table class="min-w-full divide-y divide-slate-200 text-sm">
          <thead class="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
            <tr>
              <th class="px-5 py-2.5">Phòng</th>
              <th class="px-5 py-2.5">Loại</th>
              <th class="px-5 py-2.5">Đồng hồ</th>
              <th class="px-5 py-2.5">Chỉ số trước</th>
              <th class="px-5 py-2.5">Chỉ số kỳ này</th>
              <th class="px-5 py-2.5">Trạng thái</th>
              <th class="px-5 py-2.5 text-right">Thao tác</th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100">
            <tr v-for="entry in entries" :key="entry.meterId" class="align-top hover:bg-slate-50">
              <td class="px-5 py-2.5">
                <p class="font-medium text-slate-800">{{ entry.roomCode }}</p>
                <p class="text-xs text-slate-500">Tầng {{ entry.floor }}</p>
              </td>
              <td class="px-5 py-2.5">
                <BaseBadge :tone="meterTone(entry)">{{ meterTypeLabel[entry.meterType] ?? entry.meterType }}</BaseBadge>
              </td>
              <td class="px-5 py-2.5 text-slate-600">{{ entry.serialNumber }}</td>
              <td class="px-5 py-2.5 text-slate-600">
                <template v-if="entry.lastReadingValue !== null">
                  <span class="font-medium text-slate-700">{{ entry.lastReadingValue }}</span>
                  <span class="text-xs text-slate-400"> (kỳ {{ entry.lastReadingPeriod ?? '—' }})</span>
                </template>
                <span v-else class="text-slate-400">—</span>
              </td>
              <td class="px-5 py-2.5">
                <input
                  type="text"
                  inputmode="decimal"
                  :value="values[String(entry.meterId)] ?? ''"
                  :placeholder="entry.currentValue ?? 'Nhập chỉ số'"
                  class="w-36 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm text-slate-800 shadow-sm focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500"
                  @input="(e) => (values = { ...values, [String(entry.meterId)]: (e.target as HTMLInputElement).value })"
                  @keydown.enter="saveRow(entry)"
                  @blur="saveRow(entry)"
                />
                <p v-if="inputError(entry)" class="mt-1 text-xs text-red-600">{{ inputError(entry) }}</p>
              </td>
              <td class="px-5 py-2.5">
                <BaseBadge v-if="entry.readingId !== null" :tone="entry.status === 'FINAL' ? 'blue' : 'gray'">
                  {{ meterReadingStatusLabel[entry.status ?? 'DRAFT'] ?? entry.status }}
                </BaseBadge>
                <span v-else class="text-slate-300">—</span>
              </td>
              <td class="whitespace-nowrap px-5 py-2.5 text-right">
                <button
                  type="button"
                  class="text-sm font-medium text-brand-600 hover:text-brand-700 disabled:opacity-50"
                  :disabled="rowSaving[String(entry.meterId)]"
                  @click="saveRow(entry)"
                >
                  {{ rowSaving[String(entry.meterId)] ? 'Đang lưu...' : 'Lưu' }}
                </button>
                <button
                  type="button"
                  class="ml-3 text-sm text-slate-500 hover:text-slate-700"
                  @click="resetRow(entry)"
                >
                  Đặt lại
                </button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </BaseCard>
  </div>
</template>