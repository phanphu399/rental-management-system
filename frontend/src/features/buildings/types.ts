export type BuildingStatus = 'ACTIVE' | 'RETIRED'

export interface Building {
  id: number
  name: string
  addressLine1: string
  ward: string
  district: string
  city: string
  status: BuildingStatus
  ownerId: number
  roomCount: number
  occupiedCount: number
  createdAt: string
  updatedAt: string
}

/** Shared payload for create and edit; status is optional (kept on edit). */
export interface SaveBuildingPayload {
  name: string
  addressLine1: string
  ward: string
  district: string
  city: string
  status?: BuildingStatus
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
