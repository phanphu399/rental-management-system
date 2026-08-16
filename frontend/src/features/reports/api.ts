import http from '@/core/http/api'
import type { DebtRow, OccupancyRow, Paged, RevenueRow } from './types'

export async function fetchRevenue(
  from?: string,
  to?: string,
  buildingId?: number,
  page = 0,
  size = 20
): Promise<Paged<RevenueRow>> {
  const { data } = await http.get<Paged<RevenueRow>>('/reports/revenue', {
    params: { from, to, buildingId, page, size }
  })
  return data
}

export async function fetchOccupancy(
  from?: string,
  to?: string,
  buildingId?: number,
  page = 0,
  size = 20
): Promise<Paged<OccupancyRow>> {
  const { data } = await http.get<Paged<OccupancyRow>>('/reports/occupancy', {
    params: { from, to, buildingId, page, size }
  })
  return data
}

export async function fetchDebt(buildingId?: number, overdueOnly = false): Promise<DebtRow[]> {
  const { data } = await http.get<DebtRow[]>('/reports/debt', {
    params: { buildingId, overdueOnly }
  })
  return data
}