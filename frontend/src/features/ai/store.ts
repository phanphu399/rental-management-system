import { defineStore } from 'pinia'
import { ref } from 'vue'
import { apiErrorMessage } from '@/core/http/api'
import { fetchAnomalies, fetchConsumptionAnalysis, queryAi } from './api'
import type { AiAnomalyRow, AiChatMessage, AiConsumptionRow, MeterType } from './types'

export const useAiStore = defineStore('ai', () => {
  const chatMessages = ref<AiChatMessage[]>([])
  const querying = ref(false)
  const errorMessage = ref<string | null>(null)

  const consumptionRows = ref<AiConsumptionRow[]>([])
  const anomalyRows = ref<AiAnomalyRow[]>([])
  const loading = ref(false)

  async function sendQuery(message: string): Promise<void> {
    querying.value = true
    errorMessage.value = null
    chatMessages.value.push({ role: 'user', text: message })
    try {
      const response = await queryAi(message)
      chatMessages.value.push({ role: 'assistant', text: response.answer })
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
      throw error
    } finally {
      querying.value = false
    }
  }

  async function loadConsumption(buildingId: number, from?: string, to?: string, meterType?: MeterType): Promise<void> {
    loading.value = true
    errorMessage.value = null
    try {
      consumptionRows.value = await fetchConsumptionAnalysis(buildingId, from, to, meterType)
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
      throw error
    } finally {
      loading.value = false
    }
  }

  async function loadAnomalies(buildingId: number, period?: string, meterType?: MeterType): Promise<void> {
    loading.value = true
    errorMessage.value = null
    try {
      anomalyRows.value = await fetchAnomalies(buildingId, period, meterType)
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
      throw error
    } finally {
      loading.value = false
    }
  }

  return { chatMessages, querying, errorMessage, consumptionRows, anomalyRows, loading, sendQuery, loadConsumption, loadAnomalies }
})