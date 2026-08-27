import http from '@/core/http/api'
import type {
  CompleteMaintenancePayload,
  CreateMaintenancePayload,
  MaintenanceRequest,
  Paged,
  RejectMaintenancePayload
} from './types'

export async function listMaintenance(
  page = 0,
  size = 20,
  status?: string,
  priority?: string
): Promise<Paged<MaintenanceRequest>> {
  const params: Record<string, string | number> = { page, size, sort: 'id,desc' }
  if (status) params.status = status
  if (priority) params.priority = priority
  const { data } = await http.get<Paged<MaintenanceRequest>>('/maintenance', { params })
  return data
}

export async function getMaintenance(id: number): Promise<MaintenanceRequest> {
  const { data } = await http.get<MaintenanceRequest>(`/maintenance/${id}`)
  return data
}

export async function createMaintenance(payload: CreateMaintenancePayload): Promise<MaintenanceRequest> {
  const { data } = await http.post<MaintenanceRequest>('/maintenance', payload)
  return data
}

export async function assignMaintenance(id: number): Promise<MaintenanceRequest> {
  const { data } = await http.post<MaintenanceRequest>(`/maintenance/${id}/assign`)
  return data
}

export async function startMaintenance(id: number): Promise<MaintenanceRequest> {
  const { data } = await http.post<MaintenanceRequest>(`/maintenance/${id}/start`)
  return data
}

export async function completeMaintenance(
  id: number,
  payload: CompleteMaintenancePayload
): Promise<MaintenanceRequest> {
  const { data } = await http.post<MaintenanceRequest>(`/maintenance/${id}/complete`, payload)
  return data
}

export async function rejectMaintenance(
  id: number,
  payload: RejectMaintenancePayload
): Promise<MaintenanceRequest> {
  const { data } = await http.post<MaintenanceRequest>(`/maintenance/${id}/reject`, payload)
  return data
}

export async function cancelMaintenance(
  id: number,
  payload: RejectMaintenancePayload
): Promise<MaintenanceRequest> {
  const { data } = await http.post<MaintenanceRequest>(`/maintenance/${id}/cancel`, payload)
  return data
}
