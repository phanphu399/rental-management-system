<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { formatVnd } from '@/core/money'
import { getContract } from '../api'
import { useContractsStore } from '../store'
import type { Contract } from '../types'

const route = useRoute()
const router = useRouter()
const store = useContractsStore()

const contractId = computed(() => Number(route.params.id))
const backTo = computed(() => ({ name: 'contracts' }))

const contract = ref<Contract | null>(null)
const terminationDate = ref('')
const reason = ref('')
const loadFailed = ref(false)
const submitted = ref(false)

onMounted(async () => {
  try {
    contract.value = await getContract(contractId.value)
    terminationDate.value = new Date().toISOString().slice(0, 10)
  } catch {
    loadFailed.value = true
  }
})

async function onSubmit(): Promise<void> {
  if (submitted.value) return
  if (!terminationDate.value || !reason.value.trim()) return
  submitted.value = true
  try {
    await store.terminate(contractId.value, {
      terminationDate: terminationDate.value,
      reason: reason.value.trim()
    })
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
      <h1 class="text-2xl font-bold text-slate-800">Terminate contract</h1>

      <p v-if="loadFailed" class="mt-4 p-3 bg-red-50 text-red-700 rounded">Unable to load the contract.</p>
      <p v-else-if="store.errorMessage" class="mt-4 p-3 bg-red-50 text-red-700 rounded">{{ store.errorMessage }}</p>

      <form v-else-if="contract" class="mt-6 space-y-4" @submit.prevent="onSubmit">
        <div class="rounded bg-slate-100 p-3 text-sm text-slate-700">
          Room #{{ contract.roomId }} &middot; {{ contract.startDate }} &rarr; {{ contract.endDate }} &middot;
          {{ formatVnd(contract.rentAmount) }} VND/month
        </div>

        <div>
          <label for="terminationDate" class="block text-sm font-medium text-slate-700">Termination date</label>
          <input id="terminationDate" v-model="terminationDate" type="date" required
            class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none" />
          <p class="mt-1 text-xs text-slate-400">Must fall within the contract period.</p>
        </div>

        <div>
          <label for="reason" class="block text-sm font-medium text-slate-700">Reason</label>
          <textarea id="reason" v-model="reason" required maxlength="500" rows="3"
            class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none"></textarea>
        </div>

        <div class="flex items-center justify-between pt-2">
          <RouterLink :to="backTo" class="text-sm text-slate-600 hover:underline">Cancel</RouterLink>
          <button type="submit" :disabled="submitted"
            class="rounded bg-red-600 px-4 py-2 text-sm font-medium text-white hover:bg-red-500 disabled:opacity-50">
            {{ submitted ? 'Terminating...' : 'Terminate contract' }}
          </button>
        </div>
      </form>
    </div>
  </main>
</template>
