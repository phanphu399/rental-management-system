export type PaymentStatus = 'RECORDED' | 'REVERSED'

export type PaymentMethod = 'CASH' | 'BANK_TRANSFER' | 'E_WALLET'

/** Payment allocation (append-only audit ledger row). Money fields are strings. */
export interface PaymentAllocation {
  id: number
  invoiceId: number
  amount: string
}

/** Payment read model (approved Phase 6 decisions). Money fields are strings. */
export interface Payment {
  id: number
  contractId: number
  createdBy: number
  amount: string
  method: PaymentMethod
  status: PaymentStatus
  reference: string | null
  notes: string | null
  paymentDate: string
  allocations: PaymentAllocation[]
  reversedAt: string | null
  reversalReason: string | null
  createdAt: string
  updatedAt: string
}

export interface AllocationPayload {
  invoiceId: number
  amount: string
}

/** Record a payment. invoiceIds/allocations are optional: when neither is given the server waterfalls over all outstanding invoices. */
export interface RecordPaymentPayload {
  contractId: number
  amount: string
  method: PaymentMethod
  paymentDate: string
  reference?: string
  notes?: string
  invoiceIds?: number[]
  allocations?: AllocationPayload[]
}

export interface ReversePaymentPayload {
  reason: string
}

/** Per-invoice debt (derived: total - paid; overdue derived on read). */
export interface InvoiceDebt {
  invoiceId: number
  contractId: number
  billingPeriod: string
  dueDate: string
  status: 'ISSUED' | 'PARTIALLY_PAID'
  total: string
  paid: string
  outstanding: string
  overdue: boolean
}

/** Aggregate debt for one contract; never divided between tenants. */
export interface DebtContract {
  contractId: number
  totalOutstanding: string
  overdueAmount: string
  invoices: InvoiceDebt[]
}