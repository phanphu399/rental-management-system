<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { correctReading } from '../api'
import type { CorrectReadingPayload } from '../types'

const route = useRoute()
const router = useRouter()

const buildingId = computed(() => Number(route.params.buildingId))
const roomId = computed(() => Number(route.params.roomId))
const meterId = computed(() => Number(route.params.meterId))
const readingId = computed(() => Number(route.params.id))
const backTo = computed(() => ({
  name: 'readings',
  params: { buildingId: buildingId.value, roomId: roomId.value, id: meterId.value }
}))

const form = ref<CorrectReadingPayload>({ correctedValue: '', reason: '' })
const submitted = ref(false)
const errorMessage = ref<string | null>(null)

async function onSubmit(): Promise<void> {
  if (submitted.value) return
  submitted.value = true
  errorMessage.value = null
  try {
    await correctReading(meterId.value, readingId.value, form.value)
    await router.replace(backTo.value)
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : 'Unable to correct the reading.'
  } finally {
    submitted.value = false
  }
}
</script>

<template>
  <main class="min-h-screen bg-slate-50">
    <div class="mx-auto max-w-lg px-4 py-8">
      <h1 class="text-2xl font-bold text-slate-800">Correct reading</h1>
      <p class="mt-1 text-sm text-slate-500">Reading #{{ readingId }}.</p>

      <p v-if="errorMessage" class="mt-4 p-3 bg-red-50 text-red-700 rounded">{{ errorMessage }}</p>

      <form class="mt-6 space-y-4" @submit.prevent="onSubmit">
        <div>
          <label for="correctedValue" class="block text-sm font-medium text-slate-700">Corrected value</label>
          <input id="correctedValue" v-model="form.correctedValue" type="text" inputmode="decimal"
            required pattern="\d{1,15}(\.\d{1,3})?"
            class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none" />
        </div>
        <div>
          <label for="reason" class="block text-sm font-medium text-slate-700">Reason</label>
          <textarea id="reason" v-model="form.reason" rows="3" required maxlength="500"
            class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none"></textarea>
        </div>
        <div class="flex items-center justify-between pt-2">
          <RouterLink :to="backTo" class="text-sm text-slate-600 hover:underline">Cancel</RouterLink>
          <button type="submit" :disabled="submitted"
            class="rounded bg-slate-800 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700 disabled:opacity-50">
            {{ submitted ? 'Saving...' : 'Save correction' }}
          </button>
        </div>
      </form>
    </div>
  </main>
</template>
