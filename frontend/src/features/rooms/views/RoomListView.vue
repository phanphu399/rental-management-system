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
const occupiedCount = ref<number | null>(null)
const totalRooms = ref<number | null>(null)
const loadFailed = ref(false)

type OccupancyFilter = 'all' | 'occupied' | 'vacant' | 'maintenance'
const occupancyFilter = ref<OccupancyFilter>('all')

onMounted(async () => {
  try {
    const [building] = await Promise.all([
      getBuilding(buildingId.value),
      store.fetchRooms(buildingId.value)
    ])
    buildingName.value = building.name
    occupiedCount.value = building.occupiedCount
    totalRooms.value = building.roomCount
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

/** Rented rooms first, then by floor — mirrors how a landlord scans the building. */
const visibleRooms = computed<Room[]>(() => {
  const all = store.rooms
  const filtered =
    occupancyFilter.value === 'all'
      ? all
      : all.filter((room) => {
          if (occupancyFilter.value === 'maintenance') return room.status === 'MAINTENANCE'
          if (occupancyFilter.value === 'occupied') return room.occupied
          return !room.occupied
        })
  return [...filtered].sort((a, b) => Number(b.occupied) - Number(a.occupied) || a.floor - b.floor)
})

const occupancySummary = computed(() => {
  if (occupiedCount.value === null || totalRooms.value === null) return null
  return { occupied: occupiedCount.value, total: totalRooms.value }
})

const filterChip = (label: string, tone: string): string =>
  `inline-flex items-center gap-1.5 rounded-full px-3 py-1 text-xs font-medium transition-colors ${tone}`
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

    <div
      v-if="occupancySummary"
      class="flex flex-wrap items-center gap-4 rounded-xl border border-slate-200 bg-white p-4 shadow-card"
    >
      <BaseBadge tone="green">
        {{ occupancySummary.occupied }} phòng đang thuê
      </BaseBadge>
      <BaseBadge tone="gray">
        {{ occupancySummary.total - occupancySummary.occupied }} phòng trống
      </BaseBadge>
      <span class="text-sm text-slate-500">Tổng {{ occupancySummary.total }} phòng</span>
    </div>

    <div class="flex flex-wrap items-center gap-2">
      <button
        type="button"
        :class="filterChip('', occupancyFilter === 'all' ? 'bg-brand-600 text-white' : 'bg-white text-slate-600 border border-slate-300 hover:border-slate-400')"
        @click="occupancyFilter = 'all'"
      >
        Tất cả ({{ store.rooms.length }})
      </button>
      <button
        type="button"
        :class="filterChip('', occupancyFilter === 'occupied' ? 'bg-emerald-600 text-white' : 'bg-white text-slate-600 border border-slate-300 hover:border-slate-400')"
        @click="occupancyFilter = 'occupied'"
      >
        Đang thuê
      </button>
      <button
        type="button"
        :class="filterChip('', occupancyFilter === 'vacant' ? 'bg-slate-700 text-white' : 'bg-white text-slate-600 border border-slate-300 hover:border-slate-400')"
        @click="occupancyFilter = 'vacant'"
      >
        Trống
      </button>
      <button
        type="button"
        :class="filterChip('', occupancyFilter === 'maintenance' ? 'bg-amber-600 text-white' : 'bg-white text-slate-600 border border-slate-300 hover:border-slate-400')"
        @click="occupancyFilter = 'maintenance'"
      >
        Bảo trì
      </button>
    </div>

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

    <EmptyState
      v-else-if="!loadFailed && visibleRooms.length === 0"
      icon="home"
      :title="`Không có phòng nào trong bộ lọc “${occupancyFilter === 'all' ? 'Tất cả' : occupancyFilter === 'occupied' ? 'Đang thuê' : occupancyFilter === 'vacant' ? 'Trống' : 'Bảo trì'}”`"
      description="Chọn bộ lọc khác hoặc xem toàn bộ phòng."
    />

    <div v-else class="grid grid-cols-1 gap-4 md:grid-cols-2 xl:grid-cols-3">
      <BaseCard
        v-for="room in visibleRooms"
        :key="room.id"
        :padded="false"
        :class="room.occupied ? 'ring-1 ring-emerald-200' : ''"
      >
        <div class="p-5">
          <div class="flex items-start justify-between gap-3">
            <div>
              <h2 class="text-base font-bold text-slate-900">{{ room.roomCode }}</h2>
              <p class="mt-0.5 text-sm text-slate-500">
                {{ typeLabel(room) }} &middot; Tầng {{ room.floor }} &middot; {{ room.area ?? '—' }} m²
              </p>
            </div>
            <div class="flex flex-col items-end gap-1.5">
              <BaseBadge :tone="room.occupied ? 'green' : 'gray'">
                {{ room.occupied ? (room.currentTenantName ?? 'Đang thuê') : 'Trống' }}
              </BaseBadge>
              <BaseBadge :tone="roomTone(room.status)">{{ roomStatusLabel[room.status] ?? room.status }}</BaseBadge>
            </div>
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