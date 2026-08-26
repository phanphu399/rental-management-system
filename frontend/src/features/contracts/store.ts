import { defineStore } from 'pinia'
import { ref } from 'vue'
import { apiErrorMessage } from '@/core/http/api'
import {
  createContract,
  listContracts,
  terminateContract,
  updateContract
} from './api'
import type {
  Contract,
  ContractFilters,
  CreateContractPayload,
  TerminateContractPayload,
  UpdateContractPayload
} from './types'

export const useContractsStore = defineStore('contracts', () => {
  const contracts = ref<Contract[]>([])
  const totalElements = ref(0)
  const totalPages = ref(0)
  const loading = ref(false)
  const errorMessage = ref<string | null>(null)

  async function fetchContracts(filters: ContractFilters = {}, page = 0, size = 20): Promise<void> {
    loading.value = true
    errorMessage.value = null
    try {
      const result = await listContracts(filters, page, size)
      contracts.value = result.content
      totalElements.value = result.page.totalElements
      totalPages.value = result.page.totalPages
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
      throw error
    } finally {
      loading.value = false
    }
  }

  async function create(payload: CreateContractPayload): Promise<Contract> {
    errorMessage.value = null
    try {
      return await createContract(payload)
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
      throw error
    }
  }

  async function update(id: number, payload: UpdateContractPayload): Promise<Contract> {
    errorMessage.value = null
    try {
      return await updateContract(id, payload)
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
      throw error
    }
  }

  async function terminate(id: number, payload: TerminateContractPayload): Promise<Contract> {
    errorMessage.value = null
    try {
      return await terminateContract(id, payload)
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
      throw error
    }
  }

  return { contracts, totalElements, totalPages, loading, errorMessage, fetchContracts, create, update, terminate }
})
