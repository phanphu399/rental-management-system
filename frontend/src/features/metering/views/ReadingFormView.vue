<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { createReading, getReading, updateReading } from '../api'
import type { CreateReadingPayload, ReadingSource } from '../types'

const route = useRoute()
const router = useRouter()

const buildingId = computed(() => Number(route.params.buildingId))
const roomId = computed(() => Number(route.params.roomId))
const meterId = computed(() => Number(route.params.meterId))
const editingId = computed(() => (typeof route.params.id === 'string' ? Number(route.params.id) : undefined))
const isEdit = computed(() => editingId.value !== undefined)
const backTo = computed(() => ({
  name: 'readings',
  params: { buildingId: buildingId.value, roomId: roomId.value, id: meterId.value }
}))

const readingSources: ReadingSource[] = ['MANUAL', 'IMPORTED', 'ESTIMATED']

const form = ref<CreateReadingPayload>({
  readingDate: new Date().toISOString().slice(0, 10),
  billingPeriod: new Date().toISOString().slice(0, 7),
  value: '',
  source: 'MANUAL',
  note: null
})
const submitted = ref(false)
const loadFailed = ref(false)
const errorMessage = ref<string | null>(null)

onMounted(async () => {
  if (!isEdit.value) return
  try {
    const reading = await getReading(meterId.value, editingId.value as number)
    form.value = {
      readingDate: reading.readingDate,
      billingPeriod: reading.billingPeriod,
      value: reading.value,
      source: reading.source,
      note: reading.note
    }
  } catch {
    loadFailed.value = true
  }
})

async function onSubmit(): Promise<void> {
  if (submitted.value) return
  submitted.value = true
  errorMessage.value = null
  try {
    if (editingId.value !== undefined) {
      await updateReading(meterId.value, editingId.value, form.value)
    } else {
      await createReading(meterId.value, form.value)
    }
    await router.replace(backTo.value)
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : 'Unable to save the reading.'
  } finally {
    submitted.value = false
  }
}
</script>

<template>
  <main class="min-h-screen bg-slate-50">
    <div class="mx-auto max-w-lg px-4 py-8">
      <h1 class="text-2xl font-bold text-slate-800">{{ isEdit ? 'Edit reading' : 'Add reading' }}</h1>
      <p class="mt-1 text-sm text-slate-500">Meter #{{ meterId }}.</p>

      <p v-if="loadFailed" class="mt-4 p-3 bg-red-50 text-red-700 rounded">Unable to load the reading.</p>
      <p v-else-if="errorMessage" class="mt-4 p-3 bg-red-50 text-red-700 rounded">{{ errorMessage }}</p>

      <form v-else class="mt-6 space-y-4" @submit.prevent="onSubmit">
        <div class="grid grid-cols-2 gap-4">
          <div>
            <label for="readingDate" class="block text-sm font-medium text-slate-700">Reading date</label>
            <input id="readingDate" v-model="form.readingDate" type="date" required
              class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none" />
          </div>
          <div>
            <label for="billingPeriod" class="block text-sm font-medium text-slate-700">Billing period</label>
            <input id="billingPeriod" v-model="form.billingPeriod" type="month" required
              class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none" />
          </div>
        </div>
        <div class="grid grid-cols-2 gap-4">
          <div>
            <label for="value" class="block text-sm font-medium text-slate-700">Meter value</label>
            <input id="value" v-model="form.value" type="text" inputmode="decimal" required pattern="\d{1,15}(\.\d{1,3})?"
              class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none" />
          </div>
          <div>
            <label for="source" class="block text-sm font-medium text-slate-700">Source</label>
            <select id="source" v-model="form.source" required
              class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none">
              <option v-for="source in readingSources" :key="source" :value="source">{{ source }}</option>
            </select>
          </div>
        </div>
        <div>
          <label for="note" class="block text-sm font-medium text-slate-700">Note (optional)</label>
          <textarea id="note" v-model="form.note" rows="3" maxlength="500"
            class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none"></textarea>
        </div>
        <div class="flex items-center justify-between pt-2">
          <RouterLink :to="backTo" class="text-sm text-slate-600 hover:underline">Cancel</RouterLink>
          <button type="submit" :disabled="submitted"
            class="rounded bg-slate-800 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700 disabled:opacity-50">
            {{ submitted ? 'Saving...' : isEdit ? 'Save changes' : 'Create reading' }}
          </button>
        </div>
      </form>
    </div>
  </main>
</template>
