import { defineStore } from 'pinia'
import { ref } from 'vue'
import { apiErrorMessage } from '@/core/http/api'
import {
  addLineItem,
  cancelInvoice,
  createUtilityRate,
  deleteLineItem,
  generateInvoices,
  getInvoice,
  issueInvoice,
  listInvoices,
  listUtilityRates,
  regenerateInvoice,
  updateLineItem
} from './api'
import type {
  AddLineItemPayload,
  CreateUtilityRatePayload,
  GenerateInvoicesPayload,
  GenerateInvoicesResponse,
  Invoice,
  InvoiceFilters,
  MeterType,
  UpdateLineItemPayload,
  UtilityRate
} from './types'

export const useBillingStore = defineStore('billing', () => {
  const invoices = ref<Invoice[]>([])
  const totalElements = ref(0)
  const totalPages = ref(0)
  const loading = ref(false)
  const errorMessage = ref<string | null>(null)

  const utilityRates = ref<UtilityRate[]>([])
  const utilityRateLoading = ref(false)
  const utilityRateError = ref<string | null>(null)

  const lastGenerate = ref<GenerateInvoicesResponse | null>(null)

  async function fetchInvoices(filters: InvoiceFilters = {}, page = 0): Promise<void> {
    loading.value = true
    errorMessage.value = null
    try {
      const result = await listInvoices(filters, page)
      invoices.value = result.content
      totalElements.value = result.page.totalElements
      totalPages.value = result.page.totalPages
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
      throw error
    } finally {
      loading.value = false
    }
  }

  async function fetchInvoice(id: number): Promise<Invoice> {
    errorMessage.value = null
    try {
      return await getInvoice(id)
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
      throw error
    }
  }

  async function generate(payload: GenerateInvoicesPayload): Promise<GenerateInvoicesResponse> {
    errorMessage.value = null
    try {
      const result = await generateInvoices(payload)
      lastGenerate.value = result
      return result
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
      throw error
    }
  }

  async function issue(id: number): Promise<Invoice> {
    errorMessage.value = null
    try {
      return await issueInvoice(id)
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
      throw error
    }
  }

  async function cancel(id: number, reason: string): Promise<Invoice> {
    errorMessage.value = null
    try {
      return await cancelInvoice(id, reason)
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
      throw error
    }
  }

  async function regenerate(id: number): Promise<Invoice> {
    errorMessage.value = null
    try {
      return await regenerateInvoice(id)
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
      throw error
    }
  }

  async function addLine(id: number, payload: AddLineItemPayload): Promise<Invoice> {
    errorMessage.value = null
    try {
      return await addLineItem(id, payload)
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
      throw error
    }
  }

  async function updateLine(id: number, lineItemId: number, payload: UpdateLineItemPayload): Promise<Invoice> {
    errorMessage.value = null
    try {
      return await updateLineItem(id, lineItemId, payload)
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
      throw error
    }
  }

  async function removeLine(id: number, lineItemId: number): Promise<Invoice> {
    errorMessage.value = null
    try {
      return await deleteLineItem(id, lineItemId)
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
      throw error
    }
  }

  async function fetchUtilityRates(buildingId?: number, meterType?: MeterType): Promise<void> {
    utilityRateLoading.value = true
    utilityRateError.value = null
    try {
      const result = await listUtilityRates(buildingId, meterType)
      utilityRates.value = result.content
    } catch (error) {
      utilityRateError.value = apiErrorMessage(error)
      throw error
    } finally {
      utilityRateLoading.value = false
    }
  }

  async function createRate(payload: CreateUtilityRatePayload): Promise<UtilityRate> {
    utilityRateError.value = null
    try {
      return await createUtilityRate(payload)
    } catch (error) {
      utilityRateError.value = apiErrorMessage(error)
      throw error
    }
  }

  return {
    invoices,
    totalElements,
    totalPages,
    loading,
    errorMessage,
    utilityRates,
    utilityRateLoading,
    utilityRateError,
    lastGenerate,
    fetchInvoices,
    fetchInvoice,
    generate,
    issue,
    cancel,
    regenerate,
    addLine,
    updateLine,
    removeLine,
    fetchUtilityRates,
    createRate
  }
})