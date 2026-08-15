import { defineStore } from 'pinia'
import { ref } from 'vue'
import { apiErrorMessage } from '@/core/http/api'
import { createMeter, deleteMeter, listMeters, replaceMeter, updateMeter } from './api'
import type { CreateMeterPayload, Meter, MeterReplacement, ReplaceMeterPayload, UpdateMeterPayload } from './types'

export const useMeteringStore = defineStore('metering', () => {
  const meters = ref<Meter[]>([])
  const loading = ref(false)
  const errorMessage = ref<string | null>(null)

  async function fetchMeters(roomId: number): Promise<void> {
    loading.value = true
    errorMessage.value = null
    try {
      meters.value = await listMeters(roomId)
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
      throw error
    } finally {
      loading.value = false
    }
  }

  async function save(roomId: number, payload: CreateMeterPayload, id?: number): Promise<Meter> {
    errorMessage.value = null
    try {
      const meter = id ? await updateMeter(id, { serialNumber: payload.serialNumber }) : await createMeter(payload)
      await fetchMeters(roomId)
      return meter
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
      throw error
    }
  }

  async function remove(id: number): Promise<void> {
    errorMessage.value = null
    try {
      await deleteMeter(id)
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
      throw error
    }
  }

  async function replace(roomId: number, id: number, payload: ReplaceMeterPayload): Promise<MeterReplacement> {
    errorMessage.value = null
    try {
      const result = await replaceMeter(id, payload)
      await fetchMeters(roomId)
      return result
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
      throw error
    }
  }

  return { meters, loading, errorMessage, fetchMeters, save, remove, replace }
})
