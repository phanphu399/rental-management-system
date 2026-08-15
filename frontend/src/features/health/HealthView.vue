<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { getHealth, type HealthResponse } from '@/core/http/api'

const health = ref<HealthResponse | null>(null)
const error = ref<string | null>(null)
const loading = ref(true)

onMounted(async () => {
  try {
    health.value = await getHealth()
  } catch (e) {
    error.value = e instanceof Error ? e.message : 'Backend unreachable'
  } finally {
    loading.value = false
  }
})
</script>

<template>
  <main class="min-h-screen flex items-center justify-center bg-slate-50">
    <div class="bg-white p-8 rounded-lg shadow max-w-md w-full text-center">
      <h1 class="text-2xl font-bold text-slate-800">Rental Management System</h1>
      <p class="mt-2 text-slate-500">Frontend is running.</p>
      <div v-if="loading" class="mt-4 text-slate-500">Checking backend health...</div>
      <div v-else-if="error" class="mt-4 p-3 bg-red-50 text-red-700 rounded">{{ error }}</div>
      <div v-else class="mt-4 p-3 bg-green-50 text-green-700 rounded">
        <p>Backend: <span class="font-semibold">{{ health?.status }}</span></p>
        <p class="text-sm">{{ health?.service }} &middot; {{ health?.time }}</p>
      </div>
    </div>
  </main>
</template>