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
  const totalElements = ref(0)
  const totalPages = ref(0)
  const loading = ref(false)
  const errorMessage = ref<string | null>(null)
  const current = ref<MaintenanceRequest | null>(null)
  const currentLoading = ref(false)
  const currentError = ref<string | null>(null)

  async function fetchList(params?: { page?: number; size?: number; search?: string; status?: string; priority?: string }): Promise<void> {
    loading.value = true
    errorMessage.value = null
    try {
      const page = params?.page ?? 0
      const size = params?.size ?? 20
      const result = await listMaintenance(page, size)
      let filtered = result.content
      if (params?.search) {
        const q = params.search.toLowerCase()
        filtered = filtered.filter((r: MaintenanceRequest) =>
          r.description.toLowerCase().includes(q) || String(r.roomId).includes(q)
        )
      }
      if (params?.status) {
        filtered = filtered.filter((r: MaintenanceRequest) => r.status === params.status)
      }
      if (params?.priority) {
        filtered = filtered.filter((r: MaintenanceRequest) => r.priority === params.priority)
      }
      requests.value = filtered
      totalElements.value = result.page?.totalElements ?? filtered.length
      totalPages.value = result.page?.totalPages ?? Math.ceil(filtered.length / size)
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
    totalElements,
    totalPages,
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
