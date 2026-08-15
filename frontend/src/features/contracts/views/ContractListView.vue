<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { formatVnd } from '@/core/money'
import { useContractsStore } from '../store'
import type { Contract, ContractStatus } from '../types'

const store = useContractsStore()
const loadFailed = ref(false)
const status = ref<ContractStatus | ''>('')

const statusOptions: { value: ContractStatus | ''; label: string }[] = [
  { value: '', label: 'All statuses' },
  { value: 'ACTIVE', label: 'Active' },
  { value: 'EXPIRED', label: 'Expired' },
  { value: 'TERMINATED', label: 'Terminated' }
]

onMounted(() => {
  store.fetchContracts().catch(() => {
    loadFailed.value = true
  })
})

function onStatusChange(): void {
  store.fetchContracts(status.value ? { status: status.value } : {}).catch(() => {
    loadFailed.value = true
  })
}

function tenantNames(contract: Contract): string {
  const leads = contract.tenants.filter((t) => t.lead)
  const others = contract.tenants.filter((t) => !t.lead)
  return [...leads, ...others].map((t) => `#${t.tenantId}`).join(', ')
}

function canTerminate(contract: Contract): boolean {
  return contract.status === 'ACTIVE'
}
</script>

<template>
  <main class="min-h-screen bg-slate-50">
    <div class="mx-auto max-w-5xl px-4 py-8">
      <div class="flex items-center justify-between">
        <div>
          <h1 class="text-2xl font-bold text-slate-800">Contracts</h1>
          <p class="mt-1 text-sm text-slate-500">Lease agreements and occupancy periods.</p>
        </div>
        <RouterLink
          :to="{ name: 'contract-new' }"
          class="rounded bg-slate-800 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700"
        >
          Add contract
        </RouterLink>
      </div>

      <div class="mt-4 flex items-center gap-3">
        <label for="statusFilter" class="text-sm text-slate-600">Status</label>
        <select id="statusFilter" v-model="status" @change="onStatusChange"
          class="rounded border border-slate-300 px-3 py-1.5 text-sm focus:border-slate-500 focus:outline-none">
          <option v-for="option in statusOptions" :key="option.value" :value="option.value">
            {{ option.label }}
          </option>
        </select>
      </div>

      <p v-if="store.errorMessage" class="mt-4 p-3 bg-red-50 text-red-700 rounded">{{ store.errorMessage }}</p>
      <p v-else-if="loadFailed" class="mt-4 p-3 bg-red-50 text-red-700 rounded">Unable to load contracts.</p>
      <p v-else-if="store.loading" class="mt-6 text-slate-500">Loading contracts...</p>
      <p v-else-if="store.contracts.length === 0" class="mt-6 text-slate-500">No contracts found.</p>

      <div v-else class="mt-6 overflow-hidden rounded-lg bg-white shadow">
        <table class="min-w-full divide-y divide-slate-200 text-sm">
          <thead class="bg-slate-100 text-left text-xs uppercase text-slate-500">
            <tr>
              <th class="px-4 py-3">Room</th>
              <th class="px-4 py-3">Period</th>
              <th class="px-4 py-3">Rent</th>
              <th class="px-4 py-3">Tenants</th>
              <th class="px-4 py-3">Status</th>
              <th class="px-4 py-3"></th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100">
            <tr v-for="contract in store.contracts" :key="contract.id">
              <td class="px-4 py-3 font-medium text-slate-800">Room #{{ contract.roomId }}</td>
              <td class="px-4 py-3 text-slate-600">{{ contract.startDate }} &rarr; {{ contract.endDate }}</td>
              <td class="px-4 py-3 text-slate-600">{{ formatVnd(contract.rentAmount) }} VND</td>
              <td class="px-4 py-3 text-slate-600">{{ tenantNames(contract) }}</td>
              <td class="px-4 py-3">
                <span
                  class="inline-block rounded bg-slate-100 px-2 py-0.5 text-xs font-medium text-slate-600 uppercase"
                >
                  {{ contract.status }}
                </span>
              </td>
              <td class="px-4 py-3 text-right whitespace-nowrap">
                <RouterLink
                  :to="{ name: 'contract-edit', params: { id: contract.id } }"
                  class="text-slate-700 hover:underline"
                >
                  Edit
                </RouterLink>
                <template v-if="canTerminate(contract)">
                  <span class="mx-2 text-slate-300">|</span>
                  <RouterLink
                    :to="{ name: 'contract-terminate', params: { id: contract.id } }"
                    class="text-red-600 hover:underline"
                  >
                    Terminate
                  </RouterLink>
                </template>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>
  </main>
</template>
