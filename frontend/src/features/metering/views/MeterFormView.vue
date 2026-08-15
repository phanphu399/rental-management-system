<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getMeter } from '../api'
import { useMeteringStore } from '../store'
import type { CreateMeterPayload, MeterType, ReadingSource } from '../types'

const route = useRoute()
const router = useRouter()
const store = useMeteringStore()

const buildingId = computed(() => Number(route.params.buildingId))
const roomId = computed(() => Number(route.params.roomId))
const editingId = computed(() => (typeof route.params.id === 'string' ? Number(route.params.id) : undefined))
const isEdit = computed(() => editingId.value !== undefined)
const backTo = computed(() => ({ name: 'meters', params: { buildingId: buildingId.value, roomId: roomId.value } }))

const meterTypes: MeterType[] = ['ELECTRICITY', 'WATER']
const readingSources: ReadingSource[] = ['MANUAL', 'IMPORTED', 'ESTIMATED']

const form = ref<CreateMeterPayload>({
  roomId: 0,
  meterType: 'ELECTRICITY',
  serialNumber: '',
  installedAt: new Date().toISOString().slice(0, 10),
  initialReadingValue: undefined,
  initialReadingDate: undefined,
  initialReadingSource: 'MANUAL'
})
const submitted = ref(false)
const loadFailed = ref(false)

onMounted(async () => {
  form.value.roomId = roomId.value
  if (!isEdit.value) return
  try {
    const meter = await getMeter(editingId.value as number)
    form.value.serialNumber = meter.serialNumber
    form.value.meterType = meter.meterType
    form.value.installedAt = meter.installedAt
  } catch {
    loadFailed.value = true
  }
})

async function onSubmit(): Promise<void> {
  if (submitted.value) return
  submitted.value = true
  try {
    await store.save(roomId.value, form.value, editingId.value)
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
      <h1 class="text-2xl font-bold text-slate-800">{{ isEdit ? 'Edit meter' : 'Add meter' }}</h1>
      <p class="mt-1 text-sm text-slate-500">Room #{{ roomId }}.</p>

      <p v-if="loadFailed" class="mt-4 p-3 bg-red-50 text-red-700 rounded">Unable to load the meter.</p>
      <p v-else-if="store.errorMessage" class="mt-4 p-3 bg-red-50 text-red-700 rounded">{{ store.errorMessage }}</p>

      <form v-else class="mt-6 space-y-4" @submit.prevent="onSubmit">
        <div class="grid grid-cols-2 gap-4">
          <div>
            <label for="meterType" class="block text-sm font-medium text-slate-700">Type</label>
            <select id="meterType" v-model="form.meterType" :disabled="isEdit" required
              class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none disabled:bg-slate-100">
              <option v-for="type in meterTypes" :key="type" :value="type">{{ type }}</option>
            </select>
          </div>
          <div>
            <label for="installedAt" class="block text-sm font-medium text-slate-700">Installed date</label>
            <input id="installedAt" v-model="form.installedAt" type="date" :disabled="isEdit" required
              class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none disabled:bg-slate-100" />
          </div>
        </div>
        <div>
          <label for="serialNumber" class="block text-sm font-medium text-slate-700">Serial number</label>
          <input id="serialNumber" v-model="form.serialNumber" type="text" required maxlength="100"
            class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none" />
        </div>

        <fieldset v-if="!isEdit" class="space-y-4 rounded border border-slate-200 p-4">
          <legend class="text-sm font-medium text-slate-700">Initial reading (optional)</legend>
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
            {{ submitted ? 'Saving...' : isEdit ? 'Save changes' : 'Create meter' }}
          </button>
        </div>
      </form>
    </div>
  </main>
</template>
