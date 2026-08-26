import type { InvoiceStatus } from '@/features/billing/types'
import type { ContractStatus } from '@/features/contracts/types'
import type { PaymentStatus } from '@/features/payments/types'
import type { MaintenanceStatus } from '@/features/maintenance/types'
import type { BuildingStatus } from '@/features/buildings/types'
import type { RoomStatus } from '@/features/rooms/types'

export type BadgeTone = 'gray' | 'green' | 'red' | 'amber' | 'blue' | 'violet'

export function invoiceTone(status: InvoiceStatus): BadgeTone {
  switch (status) {
    case 'PAID':
      return 'green'
    case 'ISSUED':
      return 'blue'
    case 'PARTIALLY_PAID':
      return 'amber'
    case 'CANCELLED':
      return 'red'
    default:
      return 'gray'
  }
}

export function contractTone(status: ContractStatus): BadgeTone {
  switch (status) {
    case 'ACTIVE':
      return 'green'
    case 'TERMINATED':
      return 'red'
    default:
      return 'gray'
  }
}

export function paymentTone(status: PaymentStatus): BadgeTone {
  return status === 'RECORDED' ? 'green' : 'red'
}

export function buildingTone(status: BuildingStatus): BadgeTone {
  return status === 'ACTIVE' ? 'green' : 'gray'
}

export function roomTone(status: RoomStatus): BadgeTone {
  switch (status) {
    case 'ACTIVE':
      return 'green'
    case 'MAINTENANCE':
      return 'amber'
    default:
      return 'gray'
  }
}

export function maintenanceTone(status: MaintenanceStatus): BadgeTone {
  switch (status) {
    case 'SUBMITTED':
      return 'blue'
    case 'ASSIGNED':
      return 'violet'
    case 'IN_PROGRESS':
      return 'amber'
    case 'COMPLETED':
      return 'green'
    default:
      return 'gray'
  }
}