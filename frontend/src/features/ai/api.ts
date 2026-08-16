import http from '@/core/http/api'
import type { AiAnomalyRow, AiConsumptionRow, AiQueryResponse, MeterType } from './types'

export async function queryAi(message: string): Promise<AiQueryResponse> {
  const { data } = await http.post<AiQueryResponse>('/ai/query', { message })
  return data
}

export async function fetchConsumptionAnalysis(
  buildingId: number,
  from?: string,
  to?: string,
  meterType?: MeterType
): Promise<AiConsumptionRow[]> {
  const { data } = await http.get<AiConsumptionRow[]>('/ai/analysis/consumption', {
    params: { buildingId, from, to, meterType }
  })
  return data
}

export async function fetchAnomalies(
  buildingId: number,
  period?: string,
  meterType?: MeterType
): Promise<AiAnomalyRow[]> {
  const { data } = await http.get<AiAnomalyRow[]>('/ai/anomalies', {
    params: { buildingId, period, meterType }
  })
  return data
}