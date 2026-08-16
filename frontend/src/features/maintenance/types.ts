export type MaintenanceCategory = 'ELECTRICAL' | 'PLUMBING' | 'AIR_CONDITIONING' | 'APPLIANCE' | 'STRUCTURAL' | 'OTHER'
export type MaintenancePriority = 'LOW' | 'MEDIUM' | 'HIGH'
export type MaintenanceStatus = 'SUBMITTED' | 'ASSIGNED' | 'IN_PROGRESS' | 'COMPLETED' | 'REJECTED' | 'CANCELLED'

export interface MaintenanceRequest {
  id: number
  roomId: number
  submittedByTenantId: number | null
  category: MaintenanceCategory
  priority: MaintenancePriority
  status: MaintenanceStatus
  description: string
  assignedTo: number | null
  cost: string | null
  chargeToTenant: boolean
  statusReason: string | null
  resolvedAt: string | null
  createdBy: number
  createdAt: string
  updatedAt: string
}

export interface CreateMaintenancePayload {
  roomId: number
  category: MaintenanceCategory
  priority: MaintenancePriority
  description: string
  submittedByTenantId?: number | null
}

export interface CompleteMaintenancePayload {
  cost?: string | null
  chargeToTenant?: boolean
}

export interface RejectMaintenancePayload {
  reason: string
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
