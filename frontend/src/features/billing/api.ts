import http from '@/core/http/api'
import type {
  AddLineItemPayload,
  CreateUtilityRatePayload,
  GenerateInvoicesPayload,
  GenerateInvoicesResponse,
  Invoice,
  InvoiceFilters,
  MeterType,
  Paged,
  UpdateLineItemPayload,
  UtilityRate
} from './types'

export interface VietQrConfig {
  bankId: string
  bankName: string
  accountNo: string
  accountName: string
  configured: boolean
}

export async function getVietQrConfig(): Promise<VietQrConfig> {
  const { data } = await http.get<VietQrConfig>('/config/vietqr')
  return data
}

export async function listInvoices(filters: InvoiceFilters = {}, page = 0, size = 20): Promise<Paged<Invoice>> {
  const params: Record<string, string | number> = { page, size, sort: 'id' }
  if (filters.billingPeriod) params.billingPeriod = filters.billingPeriod
  if (filters.status) params.status = filters.status
  if (filters.buildingId !== undefined) params.buildingId = filters.buildingId
  if (filters.roomId !== undefined) params.roomId = filters.roomId
  if (filters.tenantId !== undefined) params.tenantId = filters.tenantId
  if (filters.contractId !== undefined) params.contractId = filters.contractId
  const { data } = await http.get<Paged<Invoice>>('/invoices', { params })
  return data
}

export async function getInvoice(id: number): Promise<Invoice> {
  const { data } = await http.get<Invoice>(`/invoices/${id}`)
  return data
}

export async function listInvoicesByContract(contractId: number, page = 0, size = 20): Promise<Paged<Invoice>> {
  const { data } = await http.get<Paged<Invoice>>(`/contracts/${contractId}/invoices`, {
    params: { page, size, sort: 'id' }
  })
  return data
}

export async function generateInvoices(payload: GenerateInvoicesPayload): Promise<GenerateInvoicesResponse> {
  const { data } = await http.post<GenerateInvoicesResponse>('/invoices/generate', payload)
  return data
}

export async function issueInvoice(id: number): Promise<Invoice> {
  const { data } = await http.post<Invoice>(`/invoices/${id}/issue`)
  return data
}

export async function cancelInvoice(id: number, reason: string): Promise<Invoice> {
  const { data } = await http.post<Invoice>(`/invoices/${id}/cancel`, { reason })
  return data
}

export async function regenerateInvoice(id: number): Promise<Invoice> {
  const { data } = await http.post<Invoice>(`/invoices/${id}/regenerate`)
  return data
}

export async function addLineItem(id: number, payload: AddLineItemPayload): Promise<Invoice> {
  const { data } = await http.post<Invoice>(`/invoices/${id}/line-items`, payload)
  return data
}

export async function updateLineItem(id: number, lineItemId: number, payload: UpdateLineItemPayload): Promise<Invoice> {
  const { data } = await http.put<Invoice>(`/invoices/${id}/line-items/${lineItemId}`, payload)
  return data
}

export async function deleteLineItem(id: number, lineItemId: number): Promise<Invoice> {
  const { data } = await http.delete<Invoice>(`/invoices/${id}/line-items/${lineItemId}`)
  return data
}

export async function listUtilityRates(
  buildingId?: number,
  meterType?: MeterType,
  page = 0,
  size = 20
): Promise<Paged<UtilityRate>> {
  const params: Record<string, string | number> = { page, size, sort: 'id' }
  if (buildingId !== undefined) params.buildingId = buildingId
  if (meterType) params.meterType = meterType
  const { data } = await http.get<Paged<UtilityRate>>('/utility-rates', { params })
  return data
}

export async function getUtilityRate(id: number): Promise<UtilityRate> {
  const { data } = await http.get<UtilityRate>(`/utility-rates/${id}`)
  return data
}

export async function createUtilityRate(payload: CreateUtilityRatePayload): Promise<UtilityRate> {
  const { data } = await http.post<UtilityRate>('/utility-rates', payload)
  return data
}