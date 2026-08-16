import { defineStore } from 'pinia'
import { ref } from 'vue'
import { apiErrorMessage } from '@/core/http/api'
import {
  getMyDebt,
  getPayment,
  listDebt,
  listPaymentsByContract,
  recordPayment,
  reversePayment
} from './api'
import type { DebtContract, Payment, RecordPaymentPayload } from './types'

export const usePaymentStore = defineStore('payments', () => {
  const payments = ref<Payment[]>([])
  const totalElements = ref(0)
  const loading = ref(false)
  const errorMessage = ref<string | null>(null)

  const currentPayment = ref<Payment | null>(null)
  const currentLoading = ref(false)
  const currentError = ref<string | null>(null)

  const debt = ref<DebtContract[]>([])
  const debtLoading = ref(false)
  const debtError = ref<string | null>(null)

  const recording = ref(false)
  const recordingError = ref<string | null>(null)

  async function fetchByContract(contractId: number, page = 0): Promise<void> {
    loading.value = true
    errorMessage.value = null
    try {
      const result = await listPaymentsByContract(contractId, page)
      payments.value = result.content
      totalElements.value = result.page.totalElements
    } catch (error) {
      errorMessage.value = apiErrorMessage(error)
      throw error
    } finally {
      loading.value = false
    }
  }

  async function fetchPayment(id: number): Promise<Payment> {
    currentLoading.value = true
    currentError.value = null
    try {
      const payment = await getPayment(id)
      currentPayment.value = payment
      return payment
    } catch (error) {
      currentError.value = apiErrorMessage(error)
      throw error
    } finally {
      currentLoading.value = false
    }
  }

  /**
   * Records a payment with an idempotency key generated once per logical
   * submit, so a retry after a network error or a 409 CONFLICT race replays
   * the stored payment instead of double-charging.
   */
  async function record(payload: RecordPaymentPayload): Promise<Payment> {
    recording.value = true
    recordingError.value = null
    const idempotencyKey = crypto.randomUUID()
    try {
      return await recordPayment(payload, idempotencyKey)
    } catch (error) {
      recordingError.value = apiErrorMessage(error)
      throw error
    } finally {
      recording.value = false
    }
  }

  async function reverse(id: number, reason: string): Promise<Payment> {
    currentError.value = null
    try {
      const payment = await reversePayment(id, { reason })
      currentPayment.value = payment
      return payment
    } catch (error) {
      currentError.value = apiErrorMessage(error)
      throw error
    }
  }

  async function fetchDebt(): Promise<void> {
    debtLoading.value = true
    debtError.value = null
    try {
      debt.value = await listDebt()
    } catch (error) {
      debtError.value = apiErrorMessage(error)
      throw error
    } finally {
      debtLoading.value = false
    }
  }

  async function fetchMyDebt(): Promise<void> {
    debtLoading.value = true
    debtError.value = null
    try {
      debt.value = await getMyDebt()
    } catch (error) {
      debtError.value = apiErrorMessage(error)
      throw error
    } finally {
      debtLoading.value = false
    }
  }

  return {
    payments,
    totalElements,
    loading,
    errorMessage,
    currentPayment,
    currentLoading,
    currentError,
    debt,
    debtLoading,
    debtError,
    recording,
    recordingError,
    fetchByContract,
    fetchPayment,
    record,
    reverse,
    fetchDebt,
    fetchMyDebt
  }
})