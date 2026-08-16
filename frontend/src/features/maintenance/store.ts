import { defineStore } from 'pinia'
import { ref } from 'vue'
import { apiErrorMessage } from '@/core/http/api'
import {
  assignMaintenance,
  cancelMaintenance,
  completeMaintenance,
  createMaintenance,
  getMaintenance,
  listMaintenance,
  rejectMaintenance,
  startMaintenance
} from './api'
import type {
  CompleteMaintenancePayload,
  CreateMaintenancePayload,
  MaintenanceRequest,
  RejectMaintenancePayload
} from './types'

export const useMaintenanceStore = defineStore('maintenance', () => {
  const requests = ref<MaintenanceRequest[]>([])
  const loading = ref(false)
  const errorMessage = ref<string | null>(null)
  const current = ref<MaintenanceRequest | null>(null)
  const currentLoading = ref(false)
  const currentError = ref<string | null>(null)

  async function fetchList(): Promise<void> {
    loading.value = true
    errorMessage.value = null
    try {
      requests.value = (await listMaintenance()).content
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
      throw error
    } finally {
      loading.value = false
    }
  }

  async function fetchDetail(id: number): Promise<MaintenanceRequest> {
    currentLoading.value = true
    currentError.value = null
    try {
      const request = await getMaintenance(id)
      current.value = request
      return request
    } catch (error) {
      currentError.value = apiErrorMessage(error)
      throw error
    } finally {
      currentLoading.value = false
    }
  }

  async function create(payload: CreateMaintenancePayload): Promise<MaintenanceRequest> {
    errorMessage.value = null
    try {
      const request = await createMaintenance(payload)
      await fetchList()
      return request
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
      throw error
    }
  }

  async function transition(action: () => Promise<MaintenanceRequest>): Promise<MaintenanceRequest> {
    currentError.value = null
    try {
      const request = await action()
      current.value = request
      await fetchList()
      return request
    } catch (error) {
      currentError.value = apiErrorMessage(error)
      throw error
    }
  }

  function assign(id: number): Promise<MaintenanceRequest> {
    return transition(() => assignMaintenance(id))
  }

  function start(id: number): Promise<MaintenanceRequest> {
    return transition(() => startMaintenance(id))
  }

  function complete(id: number, payload: CompleteMaintenancePayload): Promise<MaintenanceRequest> {
    return transition(() => completeMaintenance(id, payload))
  }

  function reject(id: number, payload: RejectMaintenancePayload): Promise<MaintenanceRequest> {
    return transition(() => rejectMaintenance(id, payload))
  }

  function cancel(id: number, payload: RejectMaintenancePayload): Promise<MaintenanceRequest> {
    return transition(() => cancelMaintenance(id, payload))
  }

  return {
    requests,
    loading,
    errorMessage,
    current,
    currentLoading,
    currentError,
    fetchList,
    fetchDetail,
    create,
    assign,
    start,
    complete,
    reject,
    cancel
  }
})
