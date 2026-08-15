<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getBuilding } from '../api'
import { useBuildingsStore } from '../store'
import type { SaveBuildingPayload } from '../types'

const route = useRoute()
const router = useRouter()
const store = useBuildingsStore()

const editingId = computed(() => (typeof route.params.id === 'string' ? Number(route.params.id) : undefined))
const isEdit = computed(() => editingId.value !== undefined)

const form = ref<SaveBuildingPayload>({
  name: '',
  addressLine1: '',
  ward: '',
  district: '',
  city: ''
})
const submitted = ref(false)
const loadFailed = ref(false)

onMounted(async () => {
  if (!isEdit.value) return
  try {
    const building = await getBuilding(editingId.value as number)
    form.value = {
      name: building.name,
      addressLine1: building.addressLine1,
      ward: building.ward,
      district: building.district,
      city: building.city,
      status: building.status
    }
  } catch {
    loadFailed.value = true
  }
})

async function onSubmit(): Promise<void> {
  if (submitted.value) return
  submitted.value = true
  try {
    await store.save(form.value, editingId.value)
    await router.replace({ name: 'buildings' })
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
      <h1 class="text-2xl font-bold text-slate-800">{{ isEdit ? 'Edit building' : 'Add building' }}</h1>
      <p class="mt-1 text-sm text-slate-500">Building ownership is assigned to your account automatically.</p>

      <p v-if="loadFailed" class="mt-4 p-3 bg-red-50 text-red-700 rounded">Unable to load the building.</p>
      <p v-else-if="store.errorMessage" class="mt-4 p-3 bg-red-50 text-red-700 rounded">{{ store.errorMessage }}</p>

      <form v-else class="mt-6 space-y-4" @submit.prevent="onSubmit">
        <div>
          <label for="name" class="block text-sm font-medium text-slate-700">Name</label>
          <input id="name" v-model="form.name" type="text" required maxlength="255"
            class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none" />
        </div>
        <div>
          <label for="addressLine1" class="block text-sm font-medium text-slate-700">Address</label>
          <input id="addressLine1" v-model="form.addressLine1" type="text" required maxlength="255"
            class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none" />
        </div>
        <div class="grid grid-cols-3 gap-4">
          <div>
            <label for="ward" class="block text-sm font-medium text-slate-700">Ward</label>
            <input id="ward" v-model="form.ward" type="text" required maxlength="100"
              class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none" />
          </div>
          <div>
            <label for="district" class="block text-sm font-medium text-slate-700">District</label>
            <input id="district" v-model="form.district" type="text" required maxlength="100"
              class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none" />
          </div>
          <div>
            <label for="city" class="block text-sm font-medium text-slate-700">City</label>
            <input id="city" v-model="form.city" type="text" required maxlength="100"
              class="mt-1 w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-slate-500 focus:outline-none" />
          </div>
        </div>
        <div class="flex items-center justify-between pt-2">
          <RouterLink :to="{ name: 'buildings' }" class="text-sm text-slate-600 hover:underline">Cancel</RouterLink>
          <button type="submit" :disabled="submitted"
            class="rounded bg-slate-800 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700 disabled:opacity-50">
            {{ submitted ? 'Saving...' : isEdit ? 'Save changes' : 'Create building' }}
          </button>
        </div>
      </form>
    </div>
  </main>
</template>
