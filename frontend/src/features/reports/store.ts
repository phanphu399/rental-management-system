import { defineStore } from 'pinia'
import { ref } from 'vue'
import { apiErrorMessage } from '@/core/http/api'
import { fetchDebt, fetchOccupancy, fetchRevenue } from './api'
import type { DebtRow, OccupancyRow, RevenueRow } from './types'

export const useReportsStore = defineStore('reports', () => {
  const revenueRows = ref<RevenueRow[]>([])
  const occupancyRows = ref<OccupancyRow[]>([])
  const debtRows = ref<DebtRow[]>([])
  const loading = ref(false)
  const errorMessage = ref<string | null>(null)

  async function loadRevenue(from?: string, to?: string, buildingId?: number): Promise<void> {
    loading.value = true
    errorMessage.value = null
    try {
      revenueRows.value = (await fetchRevenue(from, to, buildingId)).content
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
      throw error
    } finally {
      loading.value = false
    }
  }

  async function loadOccupancy(from?: string, to?: string, buildingId?: number): Promise<void> {
    loading.value = true
    errorMessage.value = null
    try {
      occupancyRows.value = (await fetchOccupancy(from, to, buildingId)).content
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
      throw error
    } finally {
      loading.value = false
    }
  }

  async function loadDebt(buildingId?: number, overdueOnly = false): Promise<void> {
    loading.value = true
    errorMessage.value = null
    try {
      debtRows.value = await fetchDebt(buildingId, overdueOnly)
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
      throw error
    } finally {
      loading.value = false
    }
  }

  return { revenueRows, occupancyRows, debtRows, loading, errorMessage, loadRevenue, loadOccupancy, loadDebt }
})