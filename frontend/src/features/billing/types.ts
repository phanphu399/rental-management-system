export type InvoiceStatus = 'DRAFT' | 'ISSUED' | 'PARTIALLY_PAID' | 'PAID' | 'CANCELLED'

export type InvoiceLineType = 'RENT' | 'ELECTRICITY' | 'WATER' | 'INTERNET' | 'OTHER' | 'LATE_FEE'

export type MeterType = 'ELECTRICITY' | 'WATER'

export interface InvoiceLineItem {
  id: number
  type: InvoiceLineType
  description: string
  quantity: string
  unit: string
  unitPrice: string
  rawAmount: string
  amount: string
  sourceMeterReadingId: number | null
  sourceUtilityRateId: number | null
}

/** Money fields are strings (spec section 10); lineItems are empty in list responses. */
export interface Invoice {
  id: number
  contractId: number
  roomId: number
  buildingId: number | null
  buildingName: string | null
  buildingAddress: string | null
  roomCode: string | null
  billingPeriod: string
  issueDate: string | null
  dueDate: string | null
  status: InvoiceStatus
  subtotal: string
  total: string
  /** Phase 6 payment counter (string VND); outstanding = total - paid. */
  paid: string
  outstanding: string
  finalizedAt: string | null
  cancelledAt: string | null
  cancellationReason: string | null
  lineItems: InvoiceLineItem[]
  createdAt: string
  updatedAt: string
}

export interface UtilityRate {
  id: number
  buildingId: number
  meterType: MeterType
  rate: string
  effectiveFrom: string
  createdBy: number
  createdAt: string
}

export interface InvoiceFilters {
  billingPeriod?: string
  status?: InvoiceStatus
  buildingId?: number
  roomId?: number
  tenantId?: number
  contractId?: number
}

export interface GenerateInvoicesPayload {
  billingPeriod: string
  buildingId?: number
}

export interface GenerateInvoicesResponse {
  billingPeriod: string
  generated: InvoiceSummary[]
  skipped: SkipEntry[]
  failed: FailEntry[]
}

export interface InvoiceSummary {
  id: number
  contractId: number
  roomId: number
  billingPeriod: string
  total: string
}

export interface SkipEntry {
  contractId: number
  roomId: number
  reason: string
}

export interface FailEntry {
  contractId: number
  roomId: number
  code: string
  message: string
}

export interface AddLineItemPayload {
  type: 'INTERNET' | 'OTHER'
  description: string
  amount: string
}

export interface UpdateLineItemPayload {
  description: string
  amount: string
}

export interface CreateUtilityRatePayload {
  buildingId: number
  meterType: MeterType
  rate: string
  effectiveFrom: string
}

export interface Paged<T> {
  content: T[]
  page: {
    size: number
    number: number
    totalElements: number
    totalPages: number
  }
}