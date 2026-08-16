<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { formatVnd } from '@/core/money'
import { listBuildings } from '@/features/buildings/api'
import { listRooms } from '@/features/rooms/api'
import { listTenants } from '@/features/tenants/api'
import { useBillingStore } from '../store'
import type { Building } from '@/features/buildings/types'
import type { Room } from '@/features/rooms/types'
import type { Tenant } from '@/features/tenants/types'
import type { Invoice, InvoiceStatus } from '../types'

const store = useBillingStore()
const loadFailed = ref(false)

const billingPeriod = ref('')
const status = ref<InvoiceStatus | ''>('')
const buildingId = ref<number | undefined>(undefined)
const roomId = ref<number | undefined>(undefined)
const tenantId = ref<number | undefined>(undefined)
const contractId = ref<string>('')

const buildings = ref<Building[]>([])
const rooms = ref<Room[]>([])
const tenants = ref<Tenant[]>([])

const statusOptions: { value: InvoiceStatus | ''; label: string }[] = [
  { value: '', label: 'All statuses' },
  { value: 'DRAFT', label: 'Draft' },
  { value: 'ISSUED', label: 'Issued' },
  { value: 'PARTIALLY_PAID', label: 'Partially paid' },
  { value: 'PAID', label: 'Paid' },
  { value: 'CANCELLED', label: 'Cancelled' }
]

const monthOptions = computed(() => {
  const now = new Date()
  const options: string[] = []
  for (let i = 0; i < 12; i++) {
    const d = new Date(now.getFullYear(), now.getMonth() - i, 1)
    options.push(`${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`)
  }
  return options
})

function applyFilters(): void {
  store
    .fetchInvoices({
      billingPeriod: billingPeriod.value || undefined,
      status: status.value || undefined,
      buildingId: buildingId.value,
      roomId: roomId.value,
      tenantId: tenantId.value,
      contractId: contractId.value ? Number(contractId.value) : undefined
    })
    .catch(() => {
      loadFailed.value = true
    })
}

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

onMounted(() => {
  applyFilters()
  Promise.all([listBuildings(0, 100), listTenants(0, 100)])
    .then(([buildingPage, tenantPage]) => {
      buildings.value = buildingPage.content
      tenants.value = tenantPage.content
    })
    .catch(() => {
      // filter options are non-fatal; the API still validates authorization
    })
})
</script>

<template>
  <main class="min-h-screen bg-slate-50">
    <div class="mx-auto max-w-6xl px-4 py-8">
      <div class="flex items-center justify-between">
        <div>
          <h1 class="text-2xl font-bold text-slate-800">Invoices</h1>
          <p class="mt-1 text-sm text-slate-500">Monthly bills for your rooms.</p>
        </div>
        <div class="space-x-3">
          <RouterLink
            :to="{ name: 'utility-rates' }"
            class="rounded border border-slate-300 bg-white px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-100"
          >
            Utility rates
          </RouterLink>
          <RouterLink
            :to="{ name: 'invoice-new' }"
            class="rounded bg-slate-800 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700"
          >
            Generate invoices
          </RouterLink>
        </div>
      </div>

      <RouterLink to="/me" class="mt-4 inline-block text-sm text-slate-600 hover:underline">&larr; Back to account</RouterLink>

      <div class="mt-4 flex flex-wrap items-end gap-3 rounded-lg bg-white p-4 shadow">
        <div>
          <label for="periodFilter" class="block text-xs font-medium text-slate-600">Billing period</label>
          <select id="periodFilter" v-model="billingPeriod" @change="applyFilters"
            class="mt-1 rounded border border-slate-300 px-3 py-1.5 text-sm focus:border-slate-500 focus:outline-none">
            <option value="">All periods</option>
            <option v-for="month in monthOptions" :key="month" :value="month">{{ month }}</option>
          </select>
        </div>
        <div>
          <label for="statusFilter" class="block text-xs font-medium text-slate-600">Status</label>
          <select id="statusFilter" v-model="status" @change="applyFilters"
            class="mt-1 rounded border border-slate-300 px-3 py-1.5 text-sm focus:border-slate-500 focus:outline-none">
            <option v-for="option in statusOptions" :key="option.value" :value="option.value">
              {{ option.label }}
            </option>
          </select>
        </div>
        <div>
          <label for="buildingFilter" class="block text-xs font-medium text-slate-600">Building</label>
          <select id="buildingFilter" v-model="buildingId" @change="onBuildingChange; applyFilters()"
            class="mt-1 rounded border border-slate-300 px-3 py-1.5 text-sm focus:border-slate-500 focus:outline-none">
            <option :value="undefined">All buildings</option>
            <option v-for="building in buildings" :key="building.id" :value="building.id">{{ building.name }}</option>
          </select>
        </div>
        <div>
          <label for="roomFilter" class="block text-xs font-medium text-slate-600">Room</label>
          <select id="roomFilter" v-model="roomId" @change="applyFilters"
            class="mt-1 rounded border border-slate-300 px-3 py-1.5 text-sm focus:border-slate-500 focus:outline-none">
            <option :value="undefined">All rooms</option>
            <option v-for="room in rooms" :key="room.id" :value="room.id">{{ room.roomCode }} (#{{ room.id }})</option>
          </select>
        </div>
        <div>
          <label for="tenantFilter" class="block text-xs font-medium text-slate-600">Tenant</label>
          <select id="tenantFilter" v-model="tenantId" @change="applyFilters"
            class="mt-1 rounded border border-slate-300 px-3 py-1.5 text-sm focus:border-slate-500 focus:outline-none">
            <option :value="undefined">All tenants</option>
            <option v-for="tenant in tenants" :key="tenant.id" :value="tenant.id">{{ tenant.fullName }}</option>
          </select>
        </div>
        <div>
          <label for="contractFilter" class="block text-xs font-medium text-slate-600">Contract id</label>
          <input id="contractFilter" v-model="contractId" type="number" min="1" placeholder="Any"
            class="mt-1 w-28 rounded border border-slate-300 px-3 py-1.5 text-sm focus:border-slate-500 focus:outline-none"
            @change="applyFilters" />
        </div>
      </div>

      <p v-if="store.errorMessage" class="mt-4 p-3 bg-red-50 text-red-700 rounded">{{ store.errorMessage }}</p>
      <p v-else-if="loadFailed" class="mt-4 p-3 bg-red-50 text-red-700 rounded">Unable to load invoices.</p>
      <p v-else-if="store.loading" class="mt-6 text-slate-500">Loading invoices...</p>
      <p v-else-if="store.invoices.length === 0" class="mt-6 text-slate-500">No invoices found.</p>

      <div v-else class="mt-6 overflow-hidden rounded-lg bg-white shadow">
        <table class="min-w-full divide-y divide-slate-200 text-sm">
          <thead class="bg-slate-100 text-left text-xs uppercase text-slate-500">
            <tr>
              <th class="px-4 py-3">Id</th>
              <th class="px-4 py-3">Period</th>
              <th class="px-4 py-3">Room</th>
              <th class="px-4 py-3">Status</th>
              <th class="px-4 py-3">Total</th>
              <th class="px-4 py-3">Issue date</th>
              <th class="px-4 py-3">Due date</th>
              <th class="px-4 py-3"></th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100">
            <tr v-for="invoice in store.invoices" :key="invoice.id">
              <td class="px-4 py-3 font-medium text-slate-800">#{{ invoice.id }}</td>
              <td class="px-4 py-3 text-slate-600">{{ invoice.billingPeriod }}</td>
              <td class="px-4 py-3 text-slate-600">Room #{{ invoice.roomId }}</td>
              <td class="px-4 py-3">
                <span
                  class="inline-block rounded bg-slate-100 px-2 py-0.5 text-xs font-medium text-slate-600 uppercase"
                >
                  {{ invoice.status }}
                </span>
              </td>
              <td class="px-4 py-3 text-slate-600">{{ formatVnd(invoice.total) }} VND</td>
              <td class="px-4 py-3 text-slate-600">{{ invoice.issueDate ?? '—' }}</td>
              <td class="px-4 py-3 text-slate-600">{{ invoice.dueDate ?? '—' }}</td>
              <td class="px-4 py-3 text-right whitespace-nowrap">
                <RouterLink
                  :to="{ name: 'invoice-detail', params: { id: invoice.id } }"
                  class="text-slate-700 hover:underline"
                >
                  View
                </RouterLink>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <p v-if="store.totalElements > 0" class="mt-3 text-sm text-slate-500">
        {{ store.totalElements }} invoice{{ store.totalElements === 1 ? '' : 's' }}.
      </p>
    </div>
  </main>
</template>