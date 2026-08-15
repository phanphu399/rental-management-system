<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getMeter } from '../api'
import { useMeteringStore } from '../store'
import type { ReadingSource, ReplaceMeterPayload } from '../types'

const route = useRoute()
const router = useRouter()
const store = useMeteringStore()

const buildingId = computed(() => Number(route.params.buildingId))
const roomId = computed(() => Number(route.params.roomId))
const meterId = computed(() => Number(route.params.id))
const backTo = computed(() => ({ name: 'meters', params: { buildingId: buildingId.value, roomId: roomId.value } }))

const readingSources: ReadingSource[] = ['MANUAL', 'IMPORTED', 'ESTIMATED']

const form = ref<ReplaceMeterPayload>({
  closingReadingDate: new Date().toISOString().slice(0, 10),
  closingReadingValue: '',
  closingReadingSource: 'MANUAL',
  newSerialNumber: '',
  newInstalledAt: new Date().toISOString().slice(0, 10),
  initialReadingValue: undefined,
  initialReadingDate: undefined,
  initialReadingSource: 'MANUAL'
})
const submitted = ref(false)
const loadFailed = ref(false)
const replaced = ref(false)

onMounted(() => {
  getMeter(meterId.value).catch(() => {
    loadFailed.value = true
  })
})

async function onSubmit(): Promise<void> {
  if (submitted.value) return
  submitted.value = true
  try {
    await store.replace(roomId.value, meterId.value, form.value)
    replaced.value = true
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
      <h1 class="text-2xl font-bold text-slate-800">Replace meter</h1>
      <p class="mt-1 text-sm text-slate-500">Room #{{ roomId }}, meter #{{ meterId }}.</p>

      <p v-if="loadFailed" class="mt-4 p-3 bg-red-50 text-red-700 rounded">Unable to load the meter.</p>
      <p v-else-if="replaced" class="mt-4 p-3 bg-green-50 text-green-800 rounded">
        Meter replaced successfully.
        <RouterLink :to="backTo" class="ml-1 font-medium text-green-700 hover:underline">Back to meters</RouterLink>
      </p>
      <p v-else-if="store.errorMessage" class="mt-4 p-3 bg-red-50 text-red-700 rounded">{{ store.errorMessage }}</p>

      <form v-else class="mt-6 space-y-4" @submit.prevent="onSubmit">
        <fieldset class="space-y-4 rounded border border-slate-200 p-4">
          <legend class="text-sm font-medium text-slate-700">Closing reading (old meter, mandatory)</legend>
          <div class="grid grid-cols-2 gap-4">
            <div>
              <label for="closingReadingDate" class="block text-sm font-medium text-slate-700">Date</label>
              <input id="closingReadingDate" v-model="form.closingReadingDate" type="date" required
                class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none" />
            </div>
            <div>
              <label for="closingReadingValue" class="block text-sm font-medium text-slate-700">Value</label>
              <input id="closingReadingValue" v-model="form.closingReadingValue" type="text" inputmode="decimal"
                required pattern="\d{1,15}(\.\d{1,3})?"
                class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none" />
            </div>
          </div>
          <div>
            <label for="closingReadingSource" class="block text-sm font-medium text-slate-700">Source</label>
            <select id="closingReadingSource" v-model="form.closingReadingSource" required
              class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none">
              <option v-for="source in readingSources" :key="source" :value="source">{{ source }}</option>
            </select>
          </div>
        </fieldset>

        <div class="grid grid-cols-2 gap-4">
          <div>
            <label for="newSerialNumber" class="block text-sm font-medium text-slate-700">New serial number</label>
            <input id="newSerialNumber" v-model="form.newSerialNumber" type="text" required maxlength="100"
              class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none" />
          </div>
          <div>
            <label for="newInstalledAt" class="block text-sm font-medium text-slate-700">Install date</label>
            <input id="newInstalledAt" v-model="form.newInstalledAt" type="date" required
              class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none" />
          </div>
        </div>

        <fieldset class="space-y-4 rounded border border-slate-200 p-4">
          <legend class="text-sm font-medium text-slate-700">Opening reading (new meter, optional)</legend>
          <div class="grid grid-cols-2 gap-4">
            <div>
              <label for="initialReadingValue" class="block text-sm font-medium text-slate-700">Value</label>
              <input id="initialReadingValue" v-model="form.initialReadingValue" type="text" inputmode="decimal"
                pattern="\d{1,15}(\.\d{1,3})?"
                class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none" />
            </div>
            <div>
              <label for="initialReadingDate" class="block text-sm font-medium text-slate-700">Reading date</label>
              <input id="initialReadingDate" v-model="form.initialReadingDate" type="date"
                class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none" />
            </div>
          </div>
          <div>
            <label for="initialReadingSource" class="block text-sm font-medium text-slate-700">Source</label>
            <select id="initialReadingSource" v-model="form.initialReadingSource"
              class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none">
              <option v-for="source in readingSources" :key="source" :value="source">{{ source }}</option>
            </select>
          </div>
        </fieldset>

        <div class="flex items-center justify-between pt-2">
          <RouterLink :to="backTo" class="text-sm text-slate-600 hover:underline">Cancel</RouterLink>
          <button type="submit" :disabled="submitted"
            class="rounded bg-slate-800 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700 disabled:opacity-50">
            {{ submitted ? 'Replacing...' : 'Replace meter' }}
          </button>
        </div>
      </form>
    </div>
  </main>
</template>
