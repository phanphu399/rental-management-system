import http from '@/core/http/api'
import type { Payment, RecordPaymentPayload, ReversePaymentPayload, DebtContract } from './types'
import type { Paged } from '@/features/contracts/types'

export async function listPaymentsByContract(contractId: number, page = 0, size = 20): Promise<Paged<Payment>> {
  const { data } = await http.get<Paged<Payment>>(`/contracts/${contractId}/payments`, {
    params: { page, size, sort: 'id' }
  })
  return data
}

export async function listPaymentsByInvoice(invoiceId: number): Promise<Payment[]> {
  const { data } = await http.get<Payment[]>(`/invoices/${invoiceId}/payments`)
  return data
}

export async function getPayment(id: number): Promise<Payment> {
  const { data } = await http.get<Payment>(`/payments/${id}`)
  return data
}

/**
 * Records a payment. The Idempotency-Key header is optional but recommended:
 * a replay returns the stored payment, so callers can safely retry on network
 * errors or a 409 CONFLICT race using the same key.
 */
export async function recordPayment(payload: RecordPaymentPayload, idempotencyKey?: string): Promise<Payment> {
  const headers = idempotencyKey ? { 'Idempotency-Key': idempotencyKey } : undefined
  const { data } = await http.post<Payment>('/payments', payload, { headers })
  return data
}

export async function reversePayment(id: number, payload: ReversePaymentPayload): Promise<Payment> {
  const { data } = await http.post<Payment>(`/payments/${id}/reverse`, payload)
  return data
}

export async function listDebt(): Promise<DebtContract[]> {
  const { data } = await http.get<DebtContract[]>('/debt')
  return data
}

export async function getDebtByContract(contractId: number): Promise<DebtContract> {
  const { data } = await http.get<DebtContract>(`/debt/contracts/${contractId}`)
  return data
}

export async function getMyDebt(): Promise<DebtContract[]> {
  const { data } = await http.get<DebtContract[]>('/debt/me')
  return data
}