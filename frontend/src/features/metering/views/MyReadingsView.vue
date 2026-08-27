<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { listContracts } from '@/features/contracts/api'
import { getRoom } from '@/features/rooms/api'
import { listRoomMeters, listRoomReadings } from '../api'
import type { Meter, MeterReading } from '../types'
import { meterReadingStatusLabel, meterTypeLabel } from '@/core/ui/status'
import PageHeader from '@/core/ui/PageHeader.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseBadge from '@/core/ui/BaseBadge.vue'
import EmptyState from '@/core/ui/EmptyState.vue'

interface RoomMeterView {
  roomId: number
  roomCode: string
  meter: Meter
  readings: MeterReading[]
}

const rooms = ref<RoomMeterView[]>([])
const loading = ref(false)
const loadFailed = ref(false)
const errorMessage = ref<string | null>(null)

onMounted(load)

async function load(): Promise<void> {
  loading.value = true
  loadFailed.value = false
  errorMessage.value = null
  try {
    const contracts = await listContracts({})
    const roomIds = [...new Set(contracts.content.map((contract) => contract.roomId))]
    const views: RoomMeterView[] = []
    for (const roomId of roomIds) {
      const [meters, readings, room] = await Promise.all([
        listRoomMeters(roomId),
        listRoomReadings(roomId),
        getRoom(roomId).catch(() => null)
      ])
      const roomCode = room?.roomCode ?? `#${roomId}`
      meters.forEach((meter) =>
        views.push({ roomId, roomCode, meter, readings: readings.filter((reading) => reading.meterId === meter.id) })
      )
    }
    rooms.value = views
  } catch {
    loadFailed.value = true
  } finally {
    loading.value = false
  }
}

function readingTone(status: string): 'blue' | 'gray' {
  return status === 'DRAFT' ? 'gray' : 'blue'
}
</script>

<template>
  <div class="mx-auto max-w-4xl space-y-6">
    <PageHeader title="Chỉ số đồng hồ của tôi" description="Chế độ chỉ xem các phòng bạn đang thuê." />

    <p v-if="errorMessage" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">{{ errorMessage }}</p>
    <p v-else-if="loadFailed" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">Không thể tải danh sách chỉ số.</p>
    <p v-else-if="loading" class="text-sm text-slate-500">Đang tải chỉ số...</p>
    <EmptyState
      v-else-if="rooms.length === 0"
      icon="gauge"
      title="Không tìm thấy đồng hồ"
      description="Không tìm thấy đồng hồ nào cho các phòng của bạn."
    />

    <div v-else class="space-y-6">
      <BaseCard v-for="view in rooms" :key="`${view.roomId}-${view.meter.id}`" :padded="false">
        <div class="border-b border-slate-100 px-5 py-4">
          <h2 class="text-sm font-semibold text-slate-800">
            Phòng {{ view.roomCode }} — {{ meterTypeLabel[view.meter.meterType] }} ({{ view.meter.serialNumber }})
          </h2>
        </div>
        <p v-if="view.readings.length === 0" class="px-5 py-3 text-sm text-slate-500">Chưa có chỉ số nào được ghi nhận.</p>
        <div v-else class="overflow-x-auto">
          <table class="min-w-full divide-y divide-slate-200 text-sm">
            <thead class="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
              <tr>
                <th class="px-5 py-2">Kỳ</th>
                <th class="px-5 py-2">Ngày</th>
                <th class="px-5 py-2">Giá trị</th>
                <th class="px-5 py-2">Lượng tiêu thụ</th>
                <th class="px-5 py-2">Trạng thái</th>
                <th class="px-5 py-2">Đã tính phí</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-slate-100">
              <tr v-for="reading in view.readings" :key="reading.id" class="hover:bg-slate-50">
                <td class="px-5 py-2 font-medium text-slate-800">{{ reading.billingPeriod }}</td>
                <td class="px-5 py-2 text-slate-600">{{ reading.readingDate }}</td>
                <td class="px-5 py-2 text-slate-600">{{ reading.value }}</td>
                <td class="px-5 py-2 text-slate-600">{{ reading.consumption }}</td>
                <td class="px-5 py-2">
                  <BaseBadge :tone="readingTone(reading.status)">{{ meterReadingStatusLabel[reading.status] ?? reading.status }}</BaseBadge>
                </td>
                <td class="px-5 py-2 text-slate-600">{{ reading.eligibleForBilling ? 'Có' : 'Không' }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </BaseCard>
    </div>
  </div>
</template>