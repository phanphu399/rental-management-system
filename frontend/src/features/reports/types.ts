/** Revenue read-model row (Phase 8 / ADR-0011): money values are strings. */
export interface RevenueRow {
  billingPeriod: string
  totalInvoiced: string
  totalCollected: string
}

/** Occupancy read-model row (Phase 8 / ADR-0011). */
export interface OccupancyRow {
  billingPeriod: string
  occupiedRooms: number
  totalRooms: number
  occupancyRate: number
}

/** Debt read-model row per building (Phase 8 / ADR-0011): money values are strings. */
export interface DebtRow {
  buildingId: number
  totalOutstanding: string
  overdueAmount: string
  invoiceCount: number
  overdueInvoiceCount: number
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