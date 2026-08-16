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
import type { MaintenanceCategory, MaintenancePriority } from '../types'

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
    errorMessage.value = 'Unable to load rooms for this request.'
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
    errorMessage.value = 'Room and description are required.'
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
  <main class="min-h-screen bg-slate-50">
    <div class="mx-auto max-w-2xl px-4 py-8">
      <h1 class="text-2xl font-bold text-slate-800">New maintenance request</h1>
      <p class="mt-1 text-sm text-slate-500">Describe the issue so your landlord can act on it.</p>

      <RouterLink to="/maintenance" class="mt-4 inline-block text-sm text-slate-600 hover:underline">&larr; Back to requests</RouterLink>

      <div class="mt-6 rounded-lg bg-white p-6 shadow">
        <form @submit.prevent="onSubmit" class="space-y-4">
          <div>
            <label class="block text-sm font-medium text-slate-700">Building</label>
            <select
              v-if="isLandlord"
              v-model="selectedBuildingId"
              class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm"
              @change="onBuildingChange"
            >
              <option :value="null" disabled>Select a building</option>
              <option v-for="building in buildings" :key="building.id" :value="building.id">{{ building.name }}</option>
            </select>
            <p v-else class="mt-1 text-sm text-slate-500">Rooms from your active contracts.</p>
          </div>

          <div>
            <label class="block text-sm font-medium text-slate-700">Room</label>
            <select v-model="roomId" class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm">
              <option :value="null" disabled>Select a room</option>
              <option v-for="room in roomOptions" :key="room.value" :value="room.value">{{ room.label }}</option>
            </select>
          </div>

          <div class="grid grid-cols-2 gap-4">
            <div>
              <label class="block text-sm font-medium text-slate-700">Category</label>
              <select v-model="category" class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm">
                <option v-for="option in categories" :key="option" :value="option">{{ option }}</option>
              </select>
            </div>
            <div>
              <label class="block text-sm font-medium text-slate-700">Priority</label>
              <select v-model="priority" class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm">
                <option v-for="option in priorities" :key="option" :value="option">{{ option }}</option>
              </select>
            </div>
          </div>

          <div>
            <label class="block text-sm font-medium text-slate-700">Description</label>
            <textarea
              v-model="description"
              rows="4"
              class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm"
              placeholder="Describe the problem..."
            ></textarea>
          </div>

          <p v-if="errorMessage" class="p-3 bg-red-50 text-red-700 rounded text-sm">{{ errorMessage }}</p>

          <button
            type="submit"
            :disabled="submitting"
            class="w-full rounded bg-slate-800 py-2 text-sm font-medium text-white hover:bg-slate-700 disabled:opacity-50"
          >
            {{ submitting ? 'Submitting...' : 'Submit request' }}
          </button>
        </form>
      </div>
    </div>
  </main>
</template>
