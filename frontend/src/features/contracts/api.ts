import http from '@/core/http/api'
import type {
  Contract,
  ContractFilters,
  CreateContractPayload,
  Paged,
  TerminateContractPayload,
  UpdateContractPayload
} from './types'

export async function listContracts(filters: ContractFilters = {}, page = 0, size = 20): Promise<Paged<Contract>> {
  const params: Record<string, string | number> = { page, size, sort: 'id' }
  if (filters.roomId !== undefined) params.roomId = filters.roomId
  if (filters.buildingId !== undefined) params.buildingId = filters.buildingId
  if (filters.tenantId !== undefined) params.tenantId = filters.tenantId
  if (filters.status !== undefined) params.status = filters.status
  if (filters.from !== undefined) params.from = filters.from
  if (filters.to !== undefined) params.to = filters.to
  const { data } = await http.get<Paged<Contract>>('/contracts', { params })
  return data
}

export async function getContract(id: number): Promise<Contract> {
  const { data } = await http.get<Contract>(`/contracts/${id}`)
  return data
}

export async function createContract(payload: CreateContractPayload): Promise<Contract> {
  const { data } = await http.post<Contract>('/contracts', payload)
  return data
}

export async function updateContract(id: number, payload: UpdateContractPayload): Promise<Contract> {
  const { data } = await http.put<Contract>(`/contracts/${id}`, payload)
  return data
}

export async function terminateContract(id: number, payload: TerminateContractPayload): Promise<Contract> {
  const { data } = await http.post<Contract>(`/contracts/${id}/terminate`, payload)
  return data
}
