import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { useReportsStore } from '../store'
import { fetchDebt, fetchOccupancy, fetchRevenue } from '../api'
import type { DebtRow, OccupancyRow, RevenueRow } from '../types'

vi.mock('@/features/reports/api', () => ({
  fetchRevenue: vi.fn(),
  fetchOccupancy: vi.fn(),
  fetchDebt: vi.fn()
}))

const revenue: RevenueRow = { billingPeriod: '2026-08', totalInvoiced: '2500000', totalCollected: '2500000' }
const occupancy: OccupancyRow = { billingPeriod: '2026-08', occupiedRooms: 1, totalRooms: 2, occupancyRate: 0.5 }
const debt: DebtRow = {
  buildingId: 7,
  totalOutstanding: '5000000',
  overdueAmount: '2500000',
  invoiceCount: 3,
  overdueInvoiceCount: 1
}

function paged<T>(content: T[]) {
  return { content, page: { size: 20, number: 0, totalElements: content.length, totalPages: 1 } }
}

describe('reportsStore', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.clearAllMocks()
  })

  it('loadRevenue stores revenue rows from the paged response', async () => {
    vi.mocked(fetchRevenue).mockResolvedValue(paged([revenue]))
    const store = useReportsStore()

    await store.loadRevenue('2026-08', '2026-11', 7)

    expect(fetchRevenue).toHaveBeenCalledWith('2026-08', '2026-11', 7)
    expect(store.revenueRows).toEqual([revenue])
    expect(store.loading).toBe(false)
  })

  it('loadOccupancy stores occupancy rows', async () => {
    vi.mocked(fetchOccupancy).mockResolvedValue(paged([occupancy]))
    const store = useReportsStore()

    await store.loadOccupancy('2026-08', '2026-11')

    expect(fetchOccupancy).toHaveBeenCalledWith('2026-08', '2026-11', undefined)
    expect(store.occupancyRows).toEqual([occupancy])
  })

  it('loadDebt stores debt rows and honours the overdueOnly flag', async () => {
    vi.mocked(fetchDebt).mockResolvedValue([debt])
    const store = useReportsStore()

    await store.loadDebt(7, true)

    expect(fetchDebt).toHaveBeenCalledWith(7, true)
    expect(store.debtRows).toEqual([debt])
  })

  it('surfaces a failure message on error', async () => {
    vi.mocked(fetchRevenue).mockRejectedValue({
      isAxiosError: true,
      response: { status: 403, data: { code: 'ACCESS_DENIED', message: 'Access denied', errors: [] } }
    })
    const store = useReportsStore()

    await expect(store.loadRevenue()).rejects.toBeDefined()
    expect(store.errorMessage).toBe('Access denied')
  })
})