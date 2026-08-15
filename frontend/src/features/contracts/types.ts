export type ContractStatus = 'ACTIVE' | 'EXPIRED' | 'TERMINATED'

export interface ContractTenant {
  tenantId: number
  lead: boolean
}

export interface Contract {
  id: number
  roomId: number
  startDate: string
  endDate: string
  rentAmount: string
  agreedDeposit: string
  paymentDay: number
  status: ContractStatus
  terminatedDate: string | null
  terminationReason: string | null
  tenants: ContractTenant[]
  createdAt: string
  updatedAt: string
}

/** One contract party. Exactly one entry across the list must be the lead. */
export interface SaveContractTenant {
  tenantId: number
  lead: boolean
}

/** Create payload. Money travels as a string (spec section 10). */
export interface CreateContractPayload {
  roomId: number
  startDate: string
  endDate: string
  rentAmount: string
  agreedDeposit: string
  paymentDay: number
  tenants: SaveContractTenant[]
}

/** Update payload: roomId and startDate are immutable; tenants are not editable. */
export interface UpdateContractPayload {
  rentAmount: string
  agreedDeposit: string
  paymentDay: number
  endDate: string
}

export interface TerminateContractPayload {
  terminationDate: string
  reason: string
}

export interface ContractFilters {
  roomId?: number
  buildingId?: number
  tenantId?: number
  status?: ContractStatus
  from?: string
  to?: string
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
