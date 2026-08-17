<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getRoom } from '../api'
import { useRoomsStore } from '../store'
import type { RoomType, SaveRoomPayload } from '../types'

const route = useRoute()
const router = useRouter()
const store = useRoomsStore()

const editingId = computed(() => (typeof route.params.id === 'string' ? Number(route.params.id) : undefined))
const isEdit = computed(() => editingId.value !== undefined)
const buildingId = ref<number | null>(null)
const backTo = computed(() =>
  buildingId.value !== null
    ? { name: 'rooms', params: { buildingId: buildingId.value } }
    : { name: 'buildings' }
)

const roomTypes: RoomType[] = ['BEDROOM', 'STUDIO', 'APARTMENT', 'OFFICE', 'OTHER']

const form = ref<SaveRoomPayload>({
  roomCode: '',
  floor: 1,
  roomType: 'BEDROOM',
  area: null,
  basePrice: '',
  hasWater: false,
  hasElectricity: false,
  hasInternet: false
})
const submitted = ref(false)
const loadFailed = ref(false)

onMounted(async () => {
  const routeBuildingId = Number(route.params.buildingId)
  buildingId.value = Number.isFinite(routeBuildingId) && routeBuildingId > 0 ? routeBuildingId : null
  if (!isEdit.value) return
  try {
    const room = await getRoom(editingId.value as number)
    buildingId.value = room.buildingId
    form.value = {
      roomCode: room.roomCode,
      floor: room.floor,
      roomType: room.roomType,
      area: room.area,
      basePrice: room.basePrice,
      hasWater: room.hasWater,
      hasElectricity: room.hasElectricity,
      hasInternet: room.hasInternet,
      roomStatus: room.status
    }
  } catch {
    loadFailed.value = true
  }
})

async function onSubmit(): Promise<void> {
  if (submitted.value) return
  if (buildingId.value === null) return
  submitted.value = true
  try {
    await store.save(buildingId.value, form.value, editingId.value)
    await router.replace(backTo.value)
  } catch {
    // error surfaced through store.errorMessage
  } finally {
    submitted.value = false
  }
}
</script>

<template>
  <main class="min-h-screen bg-slate-50">
    <div class="mx-auto max-w-lg px-4 py-8">
      <h1 class="text-2xl font-bold text-slate-800">{{ isEdit ? 'Edit room' : 'Add room' }}</h1>
      <p class="mt-1 text-sm text-slate-500">Building #{{ buildingId ?? '…' }}.</p>

      <p v-if="loadFailed" class="mt-4 p-3 bg-red-50 text-red-700 rounded">Unable to load the room.</p>
      <p v-else-if="store.errorMessage" class="mt-4 p-3 bg-red-50 text-red-700 rounded">{{ store.errorMessage }}</p>

      <form v-else class="mt-6 space-y-4" @submit.prevent="onSubmit">
        <div class="grid grid-cols-2 gap-4">
          <div>
            <label for="roomCode" class="block text-sm font-medium text-slate-700">Room code</label>
            <input id="roomCode" v-model="form.roomCode" type="text" required maxlength="50"
              class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none" />
          </div>
          <div>
            <label for="floor" class="block text-sm font-medium text-slate-700">Floor</label>
            <input id="floor" v-model.number="form.floor" type="number" required min="0" max="200"
              class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none" />
          </div>
        </div>
        <div class="grid grid-cols-2 gap-4">
          <div>
            <label for="roomType" class="block text-sm font-medium text-slate-700">Type</label>
            <select id="roomType" v-model="form.roomType" required
              class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none">
              <option v-for="type in roomTypes" :key="type" :value="type">{{ type }}</option>
            </select>
          </div>
          <div>
            <label for="basePrice" class="block text-sm font-medium text-slate-700">Base price (VND)</label>
            <input id="basePrice" v-model="form.basePrice" type="text" required
              inputmode="numeric" pattern="\d{1,12}(\.\d{1,2})?"
              class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none" />
          </div>
        </div>
        <div>
          <label for="area" class="block text-sm font-medium text-slate-700">Area (m², optional)</label>
          <input id="area" v-model.number="form.area" type="number" min="0.01" step="0.01"
            class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none" />
        </div>
        <fieldset class="space-y-2">
          <legend class="text-sm font-medium text-slate-700">Utilities</legend>
          <label class="flex items-center gap-2 text-sm text-slate-700">
            <input v-model="form.hasWater" type="checkbox" class="rounded border-slate-300" />
            Water
          </label>
          <label class="flex items-center gap-2 text-sm text-slate-700">
            <input v-model="form.hasElectricity" type="checkbox" class="rounded border-slate-300" />
            Electricity
          </label>
          <label class="flex items-center gap-2 text-sm text-slate-700">
            <input v-model="form.hasInternet" type="checkbox" class="rounded border-slate-300" />
            Internet
          </label>
        </fieldset>
        <div class="flex items-center justify-between pt-2">
          <RouterLink :to="backTo" class="text-sm text-slate-600 hover:underline">Cancel</RouterLink>
          <button type="submit" :disabled="submitted"
            class="rounded bg-slate-800 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700 disabled:opacity-50">
            {{ submitted ? 'Saving...' : isEdit ? 'Save changes' : 'Create room' }}
          </button>
        </div>
      </form>
    </div>
  </main>
</template>
