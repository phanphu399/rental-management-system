<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { listContracts } from '@/features/contracts/api'
import { listRoomMeters, listRoomReadings } from '../api'
import type { Meter, MeterReading } from '../types'

interface RoomMeterView {
  roomId: number
  meter: Meter
  readings: MeterReading[]
}

const rooms = ref<RoomMeterView[]>([])
const loading = ref(false)
const loadFailed = ref(false)
const errorMessage = ref<string | null>(null)

onMounted(load)

async function load(): Promise<void> {
  loading.value = true
  loadFailed.value = false
  errorMessage.value = null
  try {
    const contracts = await listContracts({})
    const roomIds = [...new Set(contracts.content.map((contract) => contract.roomId))]
    const views: RoomMeterView[] = []
    for (const roomId of roomIds) {
      const [meters, readings] = await Promise.all([listRoomMeters(roomId), listRoomReadings(roomId)])
      meters.forEach((meter) =>
        views.push({ roomId, meter, readings: readings.filter((reading) => reading.meterId === meter.id) })
      )
    }
    rooms.value = views
  } catch {
    loadFailed.value = true
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <main class="min-h-screen bg-slate-50">
    <div class="mx-auto max-w-4xl px-4 py-8">
      <div class="flex items-center justify-between">
        <div>
          <h1 class="text-2xl font-bold text-slate-800">My meter readings</h1>
          <p class="mt-1 text-sm text-slate-500">Read-only view of your rented rooms.</p>
        </div>
      </div>

      <RouterLink to="/me" class="mt-4 inline-block text-sm text-slate-600 hover:underline">&larr; Back to account</RouterLink>

      <p v-if="errorMessage" class="mt-4 p-3 bg-red-50 text-red-700 rounded">{{ errorMessage }}</p>
      <p v-else-if="loadFailed" class="mt-4 p-3 bg-red-50 text-red-700 rounded">Unable to load readings.</p>
      <p v-else-if="loading" class="mt-6 text-slate-500">Loading readings...</p>
      <p v-else-if="rooms.length === 0" class="mt-6 text-slate-500">No meters found for your rooms.</p>

      <div v-else class="mt-6 space-y-6">
        <section v-for="view in rooms" :key="`${view.roomId}-${view.meter.id}`"
          class="overflow-hidden rounded-lg bg-white shadow">
          <div class="border-b border-slate-200 px-4 py-3">
            <h2 class="text-sm font-semibold text-slate-800">
              Room #{{ view.roomId }} — {{ view.meter.meterType }} ({{ view.meter.serialNumber }})
            </h2>
          </div>
          <div v-if="view.readings.length === 0" class="px-4 py-3 text-sm text-slate-500">No readings recorded.</div>
          <table v-else class="min-w-full divide-y divide-slate-200 text-sm">
            <thead class="bg-slate-100 text-left text-xs uppercase text-slate-500">
              <tr>
                <th class="px-4 py-2">Period</th>
                <th class="px-4 py-2">Date</th>
                <th class="px-4 py-2">Value</th>
                <th class="px-4 py-2">Consumption</th>
                <th class="px-4 py-2">Status</th>
                <th class="px-4 py-2">Billed</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-slate-100">
              <tr v-for="reading in view.readings" :key="reading.id">
                <td class="px-4 py-2 font-medium text-slate-800">{{ reading.billingPeriod }}</td>
                <td class="px-4 py-2 text-slate-600">{{ reading.readingDate }}</td>
                <td class="px-4 py-2 text-slate-600">{{ reading.value }}</td>
                <td class="px-4 py-2 text-slate-600">{{ reading.consumption }}</td>
                <td class="px-4 py-2 text-slate-600 uppercase">{{ reading.status }}</td>
                <td class="px-4 py-2 text-slate-600">{{ reading.eligibleForBilling ? 'Yes' : 'No' }}</td>
              </tr>
            </tbody>
          </table>
        </section>
      </div>
    </div>
  </main>
</template>
