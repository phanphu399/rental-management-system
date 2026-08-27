<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { getRoom } from '@/features/rooms/api'
import { getBuilding } from '@/features/buildings/api'
import { useMeteringStore } from '../store'
import type { Meter } from '../types'
import { meterStatusLabel, meterTypeLabel } from '@/core/ui/status'
import PageHeader from '@/core/ui/PageHeader.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseButton from '@/core/ui/BaseButton.vue'
import BaseBadge from '@/core/ui/BaseBadge.vue'
import EmptyState from '@/core/ui/EmptyState.vue'

const route = useRoute()
const store = useMeteringStore()

const buildingId = computed(() => Number(route.params.buildingId))
const roomId = computed(() => Number(route.params.roomId))
const loadFailed = ref(false)
const roomCode = ref('')
const buildingName = ref('')

onMounted(async () => {
  try {
    const [room, building] = await Promise.all([
      getRoom(roomId.value),
      getBuilding(buildingId.value)
    ])
    roomCode.value = room.roomCode
    buildingName.value = building.name
  } catch {
    // ignore - header will show IDs only
  }
  store.fetchMeters(roomId.value).catch(() => {
    loadFailed.value = true
  })
})

function meterTypeLabelFn(meter: Meter): string {
  return meterTypeLabel[meter.meterType]
}

function readingLink(meter: Meter) {
  return { name: 'readings', params: { buildingId: buildingId.value, roomId: roomId.value, id: meter.id } }
}

function meterTone(status: string): 'green' | 'gray' {
  return status === 'ACTIVE' ? 'green' : 'gray'
}

async function onDelete(meter: Meter): Promise<void> {
  if (!window.confirm(`Xóa đồng hồ ${meter.serialNumber}?`)) return
  try {
    await store.remove(meter.id)
    await store.fetchMeters(roomId.value)
  } catch {
    // error surfaced through store.errorMessage
  }
}
</script>

<template>
  <div class="mx-auto max-w-4xl space-y-6">
    <PageHeader :title="'Đồng hồ'" :description="roomCode ? `Phòng ${roomCode}${buildingName ? ' — ' + buildingName : ''}` : `Phòng #${roomId}.`">
      <template #actions>
        <RouterLink :to="{ name: 'meter-new', params: { buildingId, roomId } }">
          <BaseButton icon="plus">Thêm đồng hồ</BaseButton>
        </RouterLink>
      </template>
    </PageHeader>

    <p v-if="store.errorMessage" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">{{ store.errorMessage }}</p>
    <p v-else-if="loadFailed" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">Không thể tải danh sách đồng hồ.</p>
    <p v-else-if="store.loading" class="text-sm text-slate-500">Đang tải đồng hồ...</p>
    <EmptyState
      v-else-if="store.meters.length === 0"
      icon="zap"
      title="Chưa có đồng hồ"
      description="Thêm đồng hồ cho phòng này để bắt đầu theo dõi mức tiêu thụ."
    />

    <BaseCard v-else :padded="false">
      <div class="overflow-x-auto">
        <table class="min-w-full divide-y divide-slate-200 text-sm">
          <thead class="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
            <tr>
              <th class="px-5 py-2.5">Loại</th>
              <th class="px-5 py-2.5">Số sê-ri</th>
              <th class="px-5 py-2.5">Đã lắp đặt</th>
              <th class="px-5 py-2.5">Đã tháo</th>
              <th class="px-5 py-2.5">Trạng thái</th>
              <th class="px-5 py-2.5"></th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100">
            <tr v-for="meter in store.meters" :key="meter.id" class="hover:bg-slate-50">
              <td class="px-5 py-2.5 font-medium text-slate-800">{{ meterTypeLabelFn(meter) }}</td>
              <td class="px-5 py-2.5 text-slate-600">{{ meter.serialNumber }}</td>
              <td class="px-5 py-2.5 text-slate-600">{{ meter.installedAt }}</td>
              <td class="px-5 py-2.5 text-slate-600">{{ meter.removedAt ?? '—' }}</td>
              <td class="px-5 py-2.5">
                <BaseBadge :tone="meterTone(meter.status)">{{ meterStatusLabel[meter.status] ?? meter.status }}</BaseBadge>
              </td>
              <td class="whitespace-nowrap px-5 py-2.5 text-right">
                <span class="inline-flex items-center gap-3">
                  <RouterLink :to="readingLink(meter)" class="font-medium text-brand-600 hover:underline">Chỉ số</RouterLink>
                  <RouterLink
                    :to="{ name: 'meter-edit', params: { buildingId, roomId, id: meter.id } }"
                    class="text-slate-600 hover:underline"
                  >
                    Sửa
                  </RouterLink>
                  <RouterLink
                    v-if="meter.status === 'ACTIVE'"
                    :to="{ name: 'meter-replace', params: { buildingId, roomId, id: meter.id } }"
                    class="text-slate-600 hover:underline"
                  >
                    Thay
                  </RouterLink>
                  <button v-if="meter.status === 'ACTIVE'" type="button" class="text-red-600 hover:underline" @click="onDelete(meter)">
                    Xóa
                  </button>
                </span>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </BaseCard>
  </div>
</template>