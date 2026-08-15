import http from '@/core/http/api'
import type { Paged, Room, SaveRoomPayload } from './types'

export async function listRooms(buildingId: number, page = 0, size = 20): Promise<Paged<Room>> {
  const { data } = await http.get<Paged<Room>>(`/buildings/${buildingId}/rooms`, {
    params: { page, size, sort: 'id' }
  })
  return data
}

export async function getRoom(id: number): Promise<Room> {
  const { data } = await http.get<Room>(`/rooms/${id}`)
  return data
}

export async function createRoom(buildingId: number, payload: SaveRoomPayload): Promise<Room> {
  const { data } = await http.post<Room>(`/buildings/${buildingId}/rooms`, payload)
  return data
}

export async function updateRoom(id: number, payload: SaveRoomPayload): Promise<Room> {
  const { data } = await http.put<Room>(`/rooms/${id}`, payload)
  return data
}
