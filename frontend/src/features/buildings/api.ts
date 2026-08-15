import http from '@/core/http/api'
import type { Building, Paged, SaveBuildingPayload } from './types'

export async function listBuildings(page = 0, size = 20): Promise<Paged<Building>> {
  const { data } = await http.get<Paged<Building>>('/buildings', { params: { page, size, sort: 'id' } })
  return data
}

export async function getBuilding(id: number): Promise<Building> {
  const { data } = await http.get<Building>(`/buildings/${id}`)
  return data
}

export async function createBuilding(payload: SaveBuildingPayload): Promise<Building> {
  const { data } = await http.post<Building>('/buildings', payload)
  return data
}

export async function updateBuilding(id: number, payload: SaveBuildingPayload): Promise<Building> {
  const { data } = await http.put<Building>(`/buildings/${id}`, payload)
  return data
}
