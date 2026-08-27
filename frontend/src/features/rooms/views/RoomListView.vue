<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { formatVndWithSymbol } from '@/core/money'
import { getBuilding } from '@/features/buildings/api'
import { useRoomsStore } from '../store'
import type { Room } from '../types'
import PageHeader from '@/core/ui/PageHeader.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseButton from '@/core/ui/BaseButton.vue'
import BaseBadge from '@/core/ui/BaseBadge.vue'
import EmptyState from '@/core/ui/EmptyState.vue'
import AppIcon from '@/core/ui/AppIcon.vue'
import { roomTone, roomTypeLabel, roomStatusLabel } from '@/core/ui/status'

const route = useRoute()
const store = useRoomsStore()

const buildingId = computed(() => Number(route.params.buildingId))
const buildingName = ref('')
const loadFailed = ref(false)

onMounted(async () => {
  try {
    const [building] = await Promise.all([
      getBuilding(buildingId.value),
      store.fetchRooms(buildingId.value)
    ])
    buildingName.value = building.name
  } catch {
    loadFailed.value = true
  }
})

function typeLabel(room: Room): string {
  return roomTypeLabel[room.roomType] ?? room.roomType
}

const utilityCount = (room: Room): string => {
  const names: string[] = []
  if (room.hasElectricity) names.push('Điện')
  if (room.hasWater) names.push('Nước')
  if (room.hasInternet) names.push('Internet')
  return names.join(' · ') || 'Không có tiện ích'
}
</script>

<template>
  <div class="space-y-6">
    <PageHeader title="Phòng" :description="buildingName ? `${buildingName} — Tòa nhà #${buildingId}` : `Tòa nhà #${buildingId}`">
      <template #actions>
        <RouterLink :to="{ name: 'buildings' }">
          <BaseButton variant="secondary" icon="arrow-left">Tòa nhà</BaseButton>
        </RouterLink>
        <RouterLink :to="{ name: 'room-new', params: { buildingId } }">
          <BaseButton icon="plus">Thêm phòng</BaseButton>
        </RouterLink>
      </template>
    </PageHeader>

    <p v-if="store.errorMessage" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">{{ store.errorMessage }}</p>
    <p v-else-if="loadFailed" class="rounded-lg bg-red-50 p-4 text-sm text-red-700">Không thể tải danh sách phòng.</p>

    <div v-if="store.loading" class="grid grid-cols-1 gap-4 md:grid-cols-2 xl:grid-cols-3">
      <div v-for="i in 3" :key="i" class="h-40 animate-pulse rounded-xl border border-slate-200 bg-white shadow-card" />
    </div>

    <EmptyState
      v-else-if="!loadFailed && store.rooms.length === 0"
      icon="home"
      title="Chưa có phòng nào"
      description="Thêm phòng đầu tiên cho tòa nhà này để bắt đầu theo dõi đồng hồ và hóa đơn."
    >
      <RouterLink :to="{ name: 'room-new', params: { buildingId } }">
        <BaseButton icon="plus">Thêm phòng</BaseButton>
      </RouterLink>
    </EmptyState>

    <div v-else class="grid grid-cols-1 gap-4 md:grid-cols-2 xl:grid-cols-3">
      <BaseCard v-for="room in store.rooms" :key="room.id" :padded="false">
        <div class="p-5">
          <div class="flex items-start justify-between gap-3">
            <div>
              <h2 class="text-base font-bold text-slate-900">{{ room.roomCode }}</h2>
              <p class="mt-0.5 text-sm text-slate-500">
                {{ typeLabel(room) }} &middot; Tầng {{ room.floor }} &middot; {{ room.area ?? '—' }} m²
              </p>
            </div>
            <BaseBadge :tone="roomTone(room.status)">{{ roomStatusLabel[room.status] ?? room.status }}</BaseBadge>
          </div>
          <div class="mt-4 flex items-center justify-between">
            <p class="text-xs font-medium uppercase tracking-wide text-slate-400">{{ utilityCount(room) }}</p>
            <p class="text-lg font-bold text-slate-900">{{ formatVndWithSymbol(room.basePrice) }}</p>
          </div>
        </div>
        <div class="flex items-center justify-between border-t border-slate-100 bg-slate-50/60 px-5 py-3">
          <RouterLink
            :to="{ name: 'meters', params: { buildingId, roomId: room.id } }"
            class="inline-flex items-center gap-1.5 text-sm font-medium text-brand-600 hover:text-brand-700"
          >
            <AppIcon name="gauge" :size="16" /> Đồng hồ
          </RouterLink>
          <RouterLink
            :to="{ name: 'room-edit', params: { id: room.id } }"
            class="text-sm font-medium text-slate-500 hover:text-slate-700"
          >
            Sửa
          </RouterLink>
        </div>
      </BaseCard>
    </div>
  </div>
</template>