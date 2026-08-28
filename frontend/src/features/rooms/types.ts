export type RoomStatus = 'ACTIVE' | 'MAINTENANCE' | 'RETIRED'

export type RoomType = 'BEDROOM' | 'STUDIO' | 'APARTMENT' | 'OFFICE' | 'OTHER'

export interface Room {
  id: number
  buildingId: number
  roomCode: string
  floor: number
  roomType: RoomType
  area: number | null
  basePrice: string
  hasWater: boolean
  hasElectricity: boolean
  hasInternet: boolean
  status: RoomStatus
  occupied: boolean
  currentTenantName: string | null
  createdAt: string
  updatedAt: string
}

/** Shared payload for create and edit; roomStatus is optional (kept on edit). */
export interface SaveRoomPayload {
  roomCode: string
  floor: number
  roomType: RoomType
  area: number | null
  basePrice: string
  hasWater: boolean
  hasElectricity: boolean
  hasInternet: boolean
  roomStatus?: RoomStatus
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
