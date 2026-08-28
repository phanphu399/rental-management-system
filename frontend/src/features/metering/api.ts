import http from '@/core/http/api'
import type {
  BulkReadingEntry,
  CorrectReadingPayload,
  CreateMeterPayload,
  CreateReadingPayload,
  Meter,
  MeterReading,
  MeterReplacement,
  Paged,
  ReadingCorrection,
  ReplaceMeterPayload,
  UpdateMeterPayload
} from './types'

export async function listBulkReadings(buildingId: number | undefined, period: string): Promise<BulkReadingEntry[]> {
  const params: Record<string, string | number> = { period }
  if (buildingId !== undefined) params.buildingId = buildingId
  const { data } = await http.get<BulkReadingEntry[]>(`/metering/bulk-readings`, { params })
  return data
}

export async function listMeters(roomId: number, type?: string, status?: string): Promise<Meter[]> {
  const params: Record<string, string | number> = { roomId }
  if (type) params.type = type
  if (status) params.status = status
  const { data } = await http.get<Paged<Meter>>(`/meters`, { params })
  return data.content
}

export async function getMeter(id: number): Promise<Meter> {
  const { data } = await http.get<Meter>(`/meters/${id}`)
  return data
}

export async function createMeter(payload: CreateMeterPayload): Promise<Meter> {
  const { data } = await http.post<Meter>(`/meters`, payload)
  return data
}

export async function updateMeter(id: number, payload: UpdateMeterPayload): Promise<Meter> {
  const { data } = await http.put<Meter>(`/meters/${id}`, payload)
  return data
}

export async function deleteMeter(id: number): Promise<void> {
  await http.delete(`/meters/${id}`)
}

export async function replaceMeter(id: number, payload: ReplaceMeterPayload): Promise<MeterReplacement> {
  const { data } = await http.post<MeterReplacement>(`/meters/${id}/replace`, payload)
  return data
}

export async function listReadings(meterId: number, status?: string, from?: string, to?: string): Promise<MeterReading[]> {
  const params: Record<string, string> = {}
  if (status) params.status = status
  if (from) params.from = from
  if (to) params.to = to
  const { data } = await http.get<Paged<MeterReading>>(`/meters/${meterId}/readings`, { params })
  return data.content
}

export async function getReading(meterId: number, id: number): Promise<MeterReading> {
  const { data } = await http.get<MeterReading>(`/meters/${meterId}/readings/${id}`)
  return data
}

export async function createReading(meterId: number, payload: CreateReadingPayload): Promise<MeterReading> {
  const { data } = await http.post<MeterReading>(`/meters/${meterId}/readings`, payload)
  return data
}

export async function updateReading(
  meterId: number,
  id: number,
  payload: CreateReadingPayload
): Promise<MeterReading> {
  const { data } = await http.put<MeterReading>(`/meters/${meterId}/readings/${id}`, payload)
  return data
}

export async function finalizeReading(meterId: number, id: number): Promise<MeterReading> {
  const { data } = await http.post<MeterReading>(`/meters/${meterId}/readings/${id}/finalize`)
  return data
}

export async function correctReading(
  meterId: number,
  id: number,
  payload: CorrectReadingPayload
): Promise<MeterReading> {
  const { data } = await http.post<MeterReading>(`/meters/${meterId}/readings/${id}/correct`, payload)
  return data
}

export async function deleteReading(meterId: number, id: number): Promise<void> {
  await http.delete(`/meters/${meterId}/readings/${id}`)
}

export async function listCorrections(meterId: number, id: number): Promise<ReadingCorrection[]> {
  const { data } = await http.get<ReadingCorrection[]>(`/meters/${meterId}/readings/${id}/corrections`)
  return data
}

export async function listRoomMeters(roomId: number): Promise<Meter[]> {
  const { data } = await http.get<Meter[]>(`/rooms/${roomId}/meters`)
  return data
}

export async function listRoomReadings(roomId: number): Promise<MeterReading[]> {
  const { data } = await http.get<Paged<MeterReading>>(`/rooms/${roomId}/readings`)
  return data.content
}
