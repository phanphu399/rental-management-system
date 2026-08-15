<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getContract } from '../api'
import { listRooms } from '@/features/rooms/api'
import { listBuildings } from '@/features/buildings/api'
import { listTenants } from '@/features/tenants/api'
import { useContractsStore } from '../store'
import type { Room } from '@/features/rooms/types'
import type { Building } from '@/features/buildings/types'
import type { Tenant } from '@/features/tenants/types'
import type { Contract, CreateContractPayload, SaveContractTenant } from '../types'

const route = useRoute()
const router = useRouter()
const store = useContractsStore()

const editingId = computed(() => (typeof route.params.id === 'string' ? Number(route.params.id) : undefined))
const isEdit = computed(() => editingId.value !== undefined)
const backTo = computed(() => ({ name: 'contracts' }))

const roomId = ref<number | undefined>(undefined)
const buildingId = ref<number | undefined>(undefined)
const startDate = ref('')
const endDate = ref('')
const rentAmount = ref('')
const agreedDeposit = ref('')
const paymentDay = ref(5)
const tenants = ref<SaveContractTenant[]>([])
const submitted = ref(false)
const loadFailed = ref(false)

const rooms = ref<Room[]>([])
const buildings = ref<Building[]>([])
const tenantOptions = ref<Tenant[]>([])
const tenantIds = computed(() => tenants.value.map((t) => t.tenantId))

function onBuildingChange(): void {
  roomId.value = undefined
  rooms.value = []
  if (buildingId.value === undefined) return
  listRooms(buildingId.value, 0, 100)
    .then((page) => {
      rooms.value = page.content
    })
    .catch(() => {
      rooms.value = []
    })
}

function toggleTenant(id: number): void {
  const index = tenants.value.findIndex((t) => t.tenantId === id)
  if (index >= 0) {
    tenants.value.splice(index, 1)
    return
  }
  tenants.value.push({ tenantId: id, lead: tenants.value.length === 0 })
}

function toggleLead(id: number): void {
  tenants.value = tenants.value.map((t) => ({ tenantId: t.tenantId, lead: t.tenantId === id }))
}

onMounted(async () => {
  try {
    const [buildingPage, tenantPage] = await Promise.all([listBuildings(0, 100), listTenants(0, 100)])
    buildings.value = buildingPage.content
    tenantOptions.value = tenantPage.content
  } catch {
    // building/tenant options are non-fatal; the create payload still validates server-side
  }
  if (!isEdit.value) return
  try {
    const contract = await getContract(editingId.value as number)
    roomId.value = contract.roomId
    startDate.value = contract.startDate
    endDate.value = contract.endDate
    rentAmount.value = contract.rentAmount
    agreedDeposit.value = contract.agreedDeposit
    paymentDay.value = contract.paymentDay
    tenants.value = contract.tenants.map((t) => ({ tenantId: t.tenantId, lead: t.lead }))
  } catch {
    loadFailed.value = true
  }
})

async function onSubmit(): Promise<void> {
  if (submitted.value) return
  if (!isEdit.value && roomId.value === undefined) return
  if (!isEdit.value && tenants.value.length === 0) return
  submitted.value = true
  try {
    if (isEdit.value) {
      await store.update(editingId.value as number, {
        rentAmount: rentAmount.value,
        agreedDeposit: agreedDeposit.value,
        paymentDay: paymentDay.value,
        endDate: endDate.value
      })
    } else {
      const payload: CreateContractPayload = {
        roomId: roomId.value as number,
        startDate: startDate.value,
        endDate: endDate.value,
        rentAmount: rentAmount.value,
        agreedDeposit: agreedDeposit.value,
        paymentDay: paymentDay.value,
        tenants: tenants.value
      }
      await store.create(payload)
    }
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
      <h1 class="text-2xl font-bold text-slate-800">{{ isEdit ? 'Edit contract' : 'Add contract' }}</h1>
      <p class="mt-1 text-sm text-slate-500">Room and start date cannot be changed after creation.</p>

      <p v-if="loadFailed" class="mt-4 p-3 bg-red-50 text-red-700 rounded">Unable to load the contract.</p>
      <p v-else-if="store.errorMessage" class="mt-4 p-3 bg-red-50 text-red-700 rounded">{{ store.errorMessage }}</p>

      <form v-else class="mt-6 space-y-4" @submit.prevent="onSubmit">
        <div v-if="!isEdit">
          <label for="buildingId" class="block text-sm font-medium text-slate-700">Building</label>
          <select id="buildingId" v-model.number="buildingId" @change="onBuildingChange"
            class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none">
            <option :value="undefined" disabled>Select a building</option>
            <option v-for="building in buildings" :key="building.id" :value="building.id">
              {{ building.name }}
            </option>
          </select>
        </div>

        <div v-if="!isEdit">
          <label for="roomId" class="block text-sm font-medium text-slate-700">Room</label>
          <select id="roomId" v-model.number="roomId" required :disabled="buildingId === undefined"
            class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none">
            <option :value="undefined" disabled>Select a room</option>
            <option v-for="room in rooms" :key="room.id" :value="room.id">
              {{ room.roomCode }} (Room #{{ room.id }})
            </option>
          </select>
        </div>
        <p v-else class="text-sm text-slate-600">Room #{{ roomId }}</p>

        <div v-if="!isEdit" class="grid grid-cols-2 gap-4">
          <div>
            <label for="startDate" class="block text-sm font-medium text-slate-700">Start date</label>
            <input id="startDate" v-model="startDate" type="date" required
              class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none" />
          </div>
          <div>
            <label for="endDate" class="block text-sm font-medium text-slate-700">End date</label>
            <input id="endDate" v-model="endDate" type="date" required
              class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none" />
          </div>
        </div>
        <div v-else>
          <label for="endDateEdit" class="block text-sm font-medium text-slate-700">End date</label>
          <input id="endDateEdit" v-model="endDate" type="date" required
            class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none" />
          <p class="mt-1 text-xs text-slate-400">Start date {{ startDate }} is immutable.</p>
        </div>

        <div class="grid grid-cols-2 gap-4">
          <div>
            <label for="rentAmount" class="block text-sm font-medium text-slate-700">Monthly rent (VND)</label>
            <input id="rentAmount" v-model="rentAmount" type="text" required
              inputmode="numeric" pattern="\d{1,12}(\.\d{1,2})?"
              class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none" />
          </div>
          <div>
            <label for="agreedDeposit" class="block text-sm font-medium text-slate-700">Agreed deposit (VND)</label>
            <input id="agreedDeposit" v-model="agreedDeposit" type="text" required
              inputmode="numeric" pattern="\d{1,12}(\.\d{1,2})?"
              class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none" />
          </div>
        </div>

        <div>
          <label for="paymentDay" class="block text-sm font-medium text-slate-700">Payment day of month</label>
          <input id="paymentDay" v-model.number="paymentDay" type="number" required min="1" max="31"
            class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none" />
        </div>

        <div v-if="!isEdit">
          <span class="text-sm font-medium text-slate-700">Tenants (exactly one lead)</span>
          <p v-if="tenants.length === 0" class="mt-1 text-xs text-amber-600">Select at least one tenant.</p>
          <ul class="mt-2 space-y-1">
            <li v-for="tenant in tenantOptions" :key="tenant.id" class="flex items-center gap-3 text-sm text-slate-700">
              <input type="checkbox" :checked="tenantIds.includes(tenant.id)" @change="toggleTenant(tenant.id)"
                class="rounded border-slate-300" />
              <span>{{ tenant.fullName }}</span>
              <label v-if="tenantIds.includes(tenant.id)" class="ml-auto flex items-center gap-1 text-xs">
                <input type="radio" name="lead" :checked="tenants.find((t) => t.tenantId === tenant.id)?.lead"
                  @change="toggleLead(tenant.id)" class="rounded-full border-slate-300" />
                Lead
              </label>
            </li>
          </ul>
          <p v-if="tenantOptions.length === 0" class="mt-1 text-xs text-slate-400">
            No tenants available. Add tenants before creating a contract.
          </p>
        </div>
        <p v-else class="text-sm text-slate-600">
          Tenants: {{ tenants.map((t) => `#${t.tenantId}${t.lead ? ' (lead)' : ''}`).join(', ') }}
        </p>

        <div class="flex items-center justify-between pt-2">
          <RouterLink :to="backTo" class="text-sm text-slate-600 hover:underline">Cancel</RouterLink>
          <button type="submit" :disabled="submitted"
            class="rounded bg-slate-800 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700 disabled:opacity-50">
            {{ submitted ? 'Saving...' : isEdit ? 'Save changes' : 'Create contract' }}
          </button>
        </div>
      </form>
    </div>
  </main>
</template>
