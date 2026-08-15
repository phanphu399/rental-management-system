<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { listCorrections, listReadings, finalizeReading, deleteReading } from '../api'
import type { MeterReading, ReadingCorrection } from '../types'

const route = useRoute()
const router = useRouter()

const buildingId = computed(() => Number(route.params.buildingId))
const roomId = computed(() => Number(route.params.roomId))
const meterId = computed(() => Number(route.params.id))
const backTo = computed(() => ({ name: 'meters', params: { buildingId: buildingId.value, roomId: roomId.value } }))
const readingEditLink = (reading: MeterReading) =>
  ({ name: 'reading-edit', params: { buildingId: buildingId.value, roomId: roomId.value, meterId: meterId.value, id: reading.id } })

const readings = ref<MeterReading[]>([])
const loading = ref(false)
const loadFailed = ref(false)
const errorMessage = ref<string | null>(null)
const expanded = ref<Record<number, ReadingCorrection[]>>({})
const expandedLoading = ref<Record<number, boolean>>({})

onMounted(load)

async function load(): Promise<void> {
  loading.value = true
  loadFailed.value = false
  errorMessage.value = null
  try {
    readings.value = await listReadings(meterId.value)
  } catch {
    loadFailed.value = true
  } finally {
    loading.value = false
  }
}

async function onFinalize(reading: MeterReading): Promise<void> {
  try {
    await finalizeReading(meterId.value, reading.id)
    await load()
  } catch (error) {
    errorMessage.value = 'Unable to finalize the reading.'
  }
}

async function onDelete(reading: MeterReading): Promise<void> {
  if (!window.confirm(`Delete reading ${reading.billingPeriod}?`)) return
  try {
    await deleteReading(meterId.value, reading.id)
    await load()
  } catch (error) {
    errorMessage.value = 'Unable to delete the reading.'
  }
}

async function toggleCorrections(reading: MeterReading): Promise<void> {
  if (expanded.value[reading.id]) {
    delete expanded.value[reading.id]
    return
  }
  expandedLoading.value[reading.id] = true
  try {
    expanded.value[reading.id] = await listCorrections(meterId.value, reading.id)
  } catch {
    expanded.value[reading.id] = []
  } finally {
    delete expandedLoading.value[reading.id]
  }
}
</script>

<template>
  <main class="min-h-screen bg-slate-50">
    <div class="mx-auto max-w-5xl px-4 py-8">
      <div class="flex items-center justify-between">
        <div>
          <h1 class="text-2xl font-bold text-slate-800">Readings</h1>
          <p class="mt-1 text-sm text-slate-500">Meter #{{ meterId }} (room #{{ roomId }}).</p>
        </div>
        <RouterLink
          :to="{ name: 'reading-new', params: { buildingId, roomId, meterId } }"
          class="rounded bg-slate-800 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700"
        >
          Add reading
        </RouterLink>
      </div>

      <RouterLink :to="backTo" class="mt-4 inline-block text-sm text-slate-600 hover:underline">
        &larr; Back to meters
      </RouterLink>

      <p v-if="errorMessage" class="mt-4 p-3 bg-red-50 text-red-700 rounded">{{ errorMessage }}</p>
      <p v-else-if="loadFailed" class="mt-4 p-3 bg-red-50 text-red-700 rounded">Unable to load readings.</p>
      <p v-else-if="loading" class="mt-6 text-slate-500">Loading readings...</p>
      <p v-else-if="readings.length === 0" class="mt-6 text-slate-500">No readings for this meter yet.</p>

      <div v-else class="mt-6 overflow-hidden rounded-lg bg-white shadow">
        <table class="min-w-full divide-y divide-slate-200 text-sm">
          <thead class="bg-slate-100 text-left text-xs uppercase text-slate-500">
            <tr>
              <th class="px-4 py-3">Period</th>
              <th class="px-4 py-3">Date</th>
              <th class="px-4 py-3">Value</th>
              <th class="px-4 py-3">Previous</th>
              <th class="px-4 py-3">Consumption</th>
              <th class="px-4 py-3">Source</th>
              <th class="px-4 py-3">Status</th>
              <th class="px-4 py-3">Billed</th>
              <th class="px-4 py-3"></th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100">
            <template v-for="reading in readings" :key="reading.id">
              <tr>
                <td class="px-4 py-3 font-medium text-slate-800">{{ reading.billingPeriod }}</td>
                <td class="px-4 py-3 text-slate-600">{{ reading.readingDate }}</td>
                <td class="px-4 py-3 text-slate-600">{{ reading.value }}</td>
                <td class="px-4 py-3 text-slate-500">{{ reading.previousValue }}</td>
                <td class="px-4 py-3 text-slate-600">{{ reading.consumption }}</td>
                <td class="px-4 py-3 text-slate-600">{{ reading.source }}</td>
                <td class="px-4 py-3">
                  <span class="inline-block rounded bg-slate-100 px-2 py-0.5 text-xs font-medium text-slate-600 uppercase">
                    {{ reading.status }}
                  </span>
                </td>
                <td class="px-4 py-3 text-slate-600">{{ reading.eligibleForBilling ? 'Yes' : 'No' }}</td>
                <td class="px-4 py-3 text-right whitespace-nowrap space-x-3">
                  <template v-if="reading.status === 'DRAFT'">
                    <RouterLink :to="readingEditLink(reading)" class="text-slate-700 hover:underline">Edit</RouterLink>
                    <button type="button" class="text-slate-700 hover:underline" @click="onFinalize(reading)">Finalize</button>
                    <button type="button" class="text-red-600 hover:underline" @click="onDelete(reading)">Delete</button>
                  </template>
                  <template v-else>
                    <RouterLink
                      :to="{ name: 'reading-correct', params: { buildingId, roomId, meterId, id: reading.id } }"
                      class="text-slate-700 hover:underline"
                    >
                      Correct
                    </RouterLink>
                    <button type="button" class="text-slate-700 hover:underline" @click="toggleCorrections(reading)">
                      {{ expanded[reading.id] ? 'Hide' : 'History' }}
                    </button>
                  </template>
                </td>
              </tr>
              <tr v-if="expanded[reading.id]">
                <td colspan="9" class="bg-slate-50 px-6 py-3">
                  <p v-if="expandedLoading[reading.id]" class="text-sm text-slate-500">Loading...</p>
                  <p v-else-if="expanded[reading.id].length === 0" class="text-sm text-slate-500">No corrections.</p>
                  <ul v-else class="space-y-1 text-sm text-slate-700">
                    <li v-for="correction in expanded[reading.id]" :key="correction.id">
                      {{ correction.correctedValue }} (was {{ correction.originalValue }}) — {{ correction.reason }}
                    </li>
                  </ul>
                </td>
              </tr>
            </template>
          </tbody>
        </table>
      </div>
    </div>
  </main>
</template>
