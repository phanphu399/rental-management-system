<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/features/auth/authStore'
import { listBuildings } from '@/features/buildings/api'
import type { Building } from '@/features/buildings/types'
import { listContracts } from '@/features/contracts/api'
import { listRooms } from '@/features/rooms/api'
import type { Room } from '@/features/rooms/types'
import { useMaintenanceStore } from '../store'
import { maintenanceCategoryLabel, maintenancePriorityLabel } from '@/core/ui/status'
import type { MaintenanceCategory, MaintenancePriority } from '../types'
import PageHeader from '@/core/ui/PageHeader.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseButton from '@/core/ui/BaseButton.vue'
import BaseSelect from '@/core/ui/BaseSelect.vue'
import BaseTextarea from '@/core/ui/BaseTextarea.vue'

const router = useRouter()
const store = useMaintenanceStore()
const auth = useAuthStore()

const isLandlord = computed(() => auth.user?.role === 'LANDLORD')

const categories: MaintenanceCategory[] = ['ELECTRICAL', 'PLUMBING', 'AIR_CONDITIONING', 'APPLIANCE', 'STRUCTURAL', 'OTHER']
const priorities: MaintenancePriority[] = ['LOW', 'MEDIUM', 'HIGH']

const tenantRooms = ref<number[]>([])
const buildings = ref<Building[]>([])
const selectedBuildingId = ref<number | null>(null)
const rooms = ref<Room[]>([])

const roomId = ref<number | null>(null)
const category = ref<MaintenanceCategory>('ELECTRICAL')
const priority = ref<MaintenancePriority>('MEDIUM')
const description = ref('')

const submitting = ref(false)
const errorMessage = ref<string | null>(null)

const roomOptions = computed(() => {
  if (isLandlord.value) {
    return rooms.value.map((room) => ({ value: room.id, label: `Room #${room.id}` }))
  }
  return tenantRooms.value.map((id) => ({ value: id, label: `Room #${id}` }))
})

onMounted(async () => {
  try {
    if (isLandlord.value) {
      buildings.value = (await listBuildings()).content
    } else {
      const contracts = await listContracts({})
      tenantRooms.value = [...new Set(contracts.content.map((contract) => contract.roomId))]
      if (tenantRooms.value.length === 1) roomId.value = tenantRooms.value[0]
    }
  } catch {
    errorMessage.value = 'Không thể tải danh sách phòng cho yêu cầu này.'
  }
})

async function onBuildingChange(): Promise<void> {
  rooms.value = []
  roomId.value = null
  if (selectedBuildingId.value === null) return
  rooms.value = (await listRooms(selectedBuildingId.value)).content
  if (rooms.value.length === 1) roomId.value = rooms.value[0].id
}

async function onSubmit(): Promise<void> {
  errorMessage.value = null
  if (roomId.value === null || description.value.trim() === '') {
    errorMessage.value = 'Vui lòng chọn phòng và nhập mô tả.'
    return
  }
  submitting.value = true
  try {
    const request = await store.create({
      roomId: roomId.value,
      category: category.value,
      priority: priority.value,
      description: description.value.trim()
    })
    await router.replace({ name: 'maintenance-detail', params: { id: request.id } })
  } catch {
    errorMessage.value = store.errorMessage
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="mx-auto max-w-2xl space-y-6">
    <PageHeader title="Yêu cầu bảo trì mới" description="Mô tả sự cố để chủ nhà có thể xử lý.">
      <template #actions>
        <RouterLink to="/maintenance">
          <BaseButton variant="secondary" icon="arrow-left">Yêu cầu</BaseButton>
        </RouterLink>
      </template>
    </PageHeader>

    <BaseCard>
      <form class="space-y-4" @submit.prevent="onSubmit">
        <div v-if="isLandlord">
          <BaseSelect id="mtBuilding" v-model="selectedBuildingId" label="Tòa nhà" @change="onBuildingChange">
            <option :value="null" disabled>Chọn tòa nhà</option>
            <option v-for="building in buildings" :key="building.id" :value="building.id">{{ building.name }}</option>
          </BaseSelect>
        </div>
        <p v-else class="text-sm text-slate-500">Các phòng trong hợp đồng đang hiệu lực của bạn.</p>

        <BaseSelect id="mtRoom" v-model="roomId" label="Phòng" required>
          <option :value="null" disabled>Chọn phòng</option>
          <option v-for="room in roomOptions" :key="room.value" :value="room.value">{{ room.label }}</option>
        </BaseSelect>

        <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <BaseSelect id="mtCategory" v-model="category" label="Loại">
            <option v-for="option in categories" :key="option" :value="option">{{ maintenanceCategoryLabel[option] }}</option>
          </BaseSelect>
          <BaseSelect id="mtPriority" v-model="priority" label="Mức ưu tiên">
            <option v-for="option in priorities" :key="option" :value="option">{{ maintenancePriorityLabel[option] }}</option>
          </BaseSelect>
        </div>

        <BaseTextarea
          id="mtDescription"
          v-model="description"
          label="Mô tả"
          :rows="4"
          placeholder="Mô tả sự cố..."
        />

        <p v-if="errorMessage" class="rounded-lg bg-red-50 p-3 text-sm text-red-700">{{ errorMessage }}</p>

        <BaseButton type="submit" class="w-full" :disabled="submitting" :loading="submitting">
          {{ submitting ? 'Đang gửi...' : 'Gửi yêu cầu' }}
        </BaseButton>
      </form>
    </BaseCard>
  </div>
</template>