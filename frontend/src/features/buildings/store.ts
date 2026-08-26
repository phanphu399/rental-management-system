import { defineStore } from 'pinia'
import { ref } from 'vue'
import { apiErrorMessage } from '@/core/http/api'
import { createBuilding, listBuildings, updateBuilding } from './api'
import type { Building, SaveBuildingPayload } from './types'

export const useBuildingsStore = defineStore('buildings', () => {
  const buildings = ref<Building[]>([])
  const totalElements = ref(0)
  const totalPages = ref(0)
  const loading = ref(false)
  const errorMessage = ref<string | null>(null)

  async function fetchBuildings(page = 0, size = 20): Promise<void> {
    loading.value = true
    errorMessage.value = null
    try {
      const result = await listBuildings(page, size)
      buildings.value = result.content
      totalElements.value = result.page.totalElements
      totalPages.value = result.page.totalPages
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
      throw error
    } finally {
      loading.value = false
    }
  }

  async function save(payload: SaveBuildingPayload, id?: number): Promise<Building> {
    errorMessage.value = null
    try {
      return id ? await updateBuilding(id, payload) : await createBuilding(payload)
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
      throw error
    }
  }

  return { buildings, totalElements, totalPages, loading, errorMessage, fetchBuildings, save }
})
