<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { listCorrections, listReadings, finalizeReading, deleteReading } from '../api'
import type { MeterReading, ReadingCorrection } from '../types'
import { meterReadingStatusLabel, readingSourceLabel } from '@/core/ui/status'
import PageHeader from '@/core/ui/PageHeader.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseButton from '@/core/ui/BaseButton.vue'
import BaseBadge from '@/core/ui/BaseBadge.vue'
import EmptyState from '@/core/ui/EmptyState.vue'

const route = useRoute()

const buildingId = computed(() => Number(route.params.buildingId))
const roomId = computed(() => Number(route.params.roomId))
const meterId = computed(() => Number(route.params.id))
const backTo = computed(() => ({ name: 'meters', params: { buildingId: buildingId.value, roomId: roomId.value } }))
const readingEditLink = (reading: MeterReading) =>
  ({ name: 'reading-edit', params: { buildingId: buildingId.value, roomId: roomId.value, meterId: meterId.value, id: reading.id } })

const readings = ref<MeterReading[]>([])
const loading = ref(false)
const loadFailed = ref(false)
const errorMessage = ref<string | null>(null)
const expanded = ref<Record<number, ReadingCorrection[]>>({})
const expandedLoading = ref<Record<number, boolean>>({})

onMounted(load)

async function load(): Promise<void> {
  loading.value = true
  loadFailed.value = false
  errorMessage.value = null
  try {
    readings.value = await listReadings(meterId.value)
  } catch {
    loadFailed.value = true
  } finally {
    loading.value = false
  }
}

async function onFinalize(reading: MeterReading): Promise<void> {
  try {
    await finalizeReading(meterId.value, reading.id)
    await load()
  } catch (error) {
    errorMessage.value = 'Không thể chốt chỉ số.'
  }
}

async function onDelete(reading: MeterReading): Promise<void> {
  if (!window.confirm(`Xóa chỉ số ${reading.billingPeriod}?`)) return
  try {
    await deleteReading(meterId.value, reading.id)
    await load()
  } catch (error) {
    errorMessage.value = 'Không thể xóa chỉ số.'
  }
}

async function toggleCorrections(reading: MeterReading): Promise<void> {
  if (expanded.value[reading.id]) {
    delete expanded.value[reading.id]
    return
  }
  expandedLoading.value[reading.id] = true
  try {
    expanded.value[reading.id] = await listCorrections(meterId.value, reading.id)
  } catch {
    expanded.value[reading.id] = []
  } finally {
    delete expandedLoading.value[reading.id]
  }
}

function readingTone(status: string): 'blue' | 'gray' {
  return status === 'DRAFT' ? 'gray' : 'blue'
}
</script>

<template>
  <div class="mx-auto max-w-5xl space-y-6">
    <PageHeader :title="'Chỉ số'" :description="`Đồng hồ #${meterId} (phòng #${roomId}).`">
      <template #actions>
        <RouterLink :to="{ name: 'reading-new', params: { buildingId, roomId, meterId } }">
          <BaseButton icon="plus">Thêm chỉ số</BaseButton>
        </RouterLink>
      </template>
    </PageHeader>

    <p v-if="errorMessage" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">{{ errorMessage }}</p>
    <p v-else-if="loadFailed" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">Không thể tải danh sách chỉ số.</p>
    <p v-else-if="loading" class="text-sm text-slate-500">Đang tải chỉ số...</p>
    <EmptyState
      v-else-if="readings.length === 0"
      icon="gauge"
      title="Chưa có chỉ số"
      description="Thêm chỉ số cho đồng hồ này để bắt đầu theo dõi mức sử dụng."
    />

    <BaseCard v-else :padded="false">
      <div class="overflow-x-auto">
        <table class="min-w-full divide-y divide-slate-200 text-sm">
          <thead class="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
            <tr>
              <th class="px-5 py-2.5">Kỳ</th>
              <th class="px-5 py-2.5">Ngày</th>
              <th class="px-5 py-2.5">Giá trị</th>
              <th class="px-5 py-2.5">Trước đó</th>
              <th class="px-5 py-2.5">Lượng tiêu thụ</th>
              <th class="px-5 py-2.5">Nguồn</th>
              <th class="px-5 py-2.5">Trạng thái</th>
              <th class="px-5 py-2.5">Đã tính phí</th>
              <th class="px-5 py-2.5"></th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100">
            <template v-for="reading in readings" :key="reading.id">
              <tr class="hover:bg-slate-50">
                <td class="px-5 py-2.5 font-medium text-slate-800">{{ reading.billingPeriod }}</td>
                <td class="px-5 py-2.5 text-slate-600">{{ reading.readingDate }}</td>
                <td class="px-5 py-2.5 text-slate-600">{{ reading.value }}</td>
                <td class="px-5 py-2.5 text-slate-500">{{ reading.previousValue }}</td>
                <td class="px-5 py-2.5 text-slate-600">{{ reading.consumption }}</td>
                <td class="px-5 py-2.5 text-slate-600">{{ readingSourceLabel[reading.source] ?? reading.source }}</td>
                <td class="px-5 py-2.5">
                  <BaseBadge :tone="readingTone(reading.status)">{{ meterReadingStatusLabel[reading.status] ?? reading.status }}</BaseBadge>
                </td>
                <td class="px-5 py-2.5 text-slate-600">{{ reading.eligibleForBilling ? 'Có' : 'Không' }}</td>
                <td class="whitespace-nowrap px-5 py-2.5 text-right">
                  <span class="inline-flex items-center gap-3">
                    <template v-if="reading.status === 'DRAFT'">
                      <RouterLink :to="readingEditLink(reading)" class="text-slate-600 hover:underline">Sửa</RouterLink>
                      <button type="button" class="text-slate-600 hover:underline" @click="onFinalize(reading)">Chốt</button>
                      <button type="button" class="text-red-600 hover:underline" @click="onDelete(reading)">Xóa</button>
                    </template>
                    <template v-else>
                      <RouterLink
                        :to="{ name: 'reading-correct', params: { buildingId, roomId, meterId, id: reading.id } }"
                        class="text-slate-600 hover:underline"
                      >
                        Hiệu chỉnh
                      </RouterLink>
                      <button type="button" class="text-slate-600 hover:underline" @click="toggleCorrections(reading)">
                        {{ expanded[reading.id] ? 'Ẩn' : 'Lịch sử' }}
                      </button>
                    </template>
                  </span>
                </td>
              </tr>
              <tr v-if="expanded[reading.id]">
                <td colspan="9" class="bg-slate-50 px-6 py-3">
                  <p v-if="expandedLoading[reading.id]" class="text-sm text-slate-500">Đang tải...</p>
                  <p v-else-if="expanded[reading.id].length === 0" class="text-sm text-slate-500">Không có lần hiệu chỉnh nào.</p>
                  <ul v-else class="space-y-1 text-sm text-slate-700">
                    <li v-for="correction in expanded[reading.id]" :key="correction.id">
                      {{ correction.correctedValue }} (trước là {{ correction.originalValue }}) — {{ correction.reason }}
                    </li>
                  </ul>
                </td>
              </tr>
            </template>
          </tbody>
        </table>
      </div>
    </BaseCard>
  </div>
</template>