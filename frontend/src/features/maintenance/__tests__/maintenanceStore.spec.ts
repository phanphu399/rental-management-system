import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { useMaintenanceStore } from '../store'
import {
  assignMaintenance,
  cancelMaintenance,
  completeMaintenance,
  createMaintenance,
  getMaintenance,
  listMaintenance,
  rejectMaintenance,
  startMaintenance
} from '../api'
import type { MaintenanceRequest } from '../types'

vi.mock('@/features/maintenance/api', () => ({
  listMaintenance: vi.fn(),
  getMaintenance: vi.fn(),
  createMaintenance: vi.fn(),
  assignMaintenance: vi.fn(),
  startMaintenance: vi.fn(),
  completeMaintenance: vi.fn(),
  rejectMaintenance: vi.fn(),
  cancelMaintenance: vi.fn()
}))

const request: MaintenanceRequest = {
  id: 1,
  roomId: 1,
  submittedByTenantId: 1,
  category: 'PLUMBING',
  priority: 'HIGH',
  status: 'SUBMITTED',
  description: 'Leaking pipe under the sink',
  assignedTo: null,
  cost: null,
  chargeToTenant: false,
  statusReason: null,
  resolvedAt: null,
  createdBy: 2,
  createdAt: '2026-08-16T00:00:00Z',
  updatedAt: '2026-08-16T00:00:00Z'
}

function paged(content: MaintenanceRequest[]) {
  return {
    content,
    page: { size: 20, number: 0, totalElements: content.length, totalPages: 1 }
  }
}

describe('maintenanceStore', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.clearAllMocks()
  })

  it('fetchList stores the requests for the caller', async () => {
    vi.mocked(listMaintenance).mockResolvedValue(paged([request]))
    const store = useMaintenanceStore()
    await store.fetchList()

    expect(listMaintenance).toHaveBeenCalledWith(0, 20, undefined, undefined)
    expect(store.requests).toEqual([request])
  })

  it('fetchDetail stores the current request', async () => {
    vi.mocked(getMaintenance).mockResolvedValue(request)
    const store = useMaintenanceStore()

    await expect(store.fetchDetail(1)).resolves.toEqual(request)
    expect(store.current).toEqual(request)
  })

  it('create posts the payload and refreshes the list', async () => {
    const payload = {
      roomId: 1,
      category: 'PLUMBING' as const,
      priority: 'HIGH' as const,
      description: 'Leaking pipe under the sink'
    }
    vi.mocked(createMaintenance).mockResolvedValue(request)
    vi.mocked(listMaintenance).mockResolvedValue(paged([request]))
    const store = useMaintenanceStore()

    await expect(store.create(payload)).resolves.toEqual(request)
    expect(createMaintenance).toHaveBeenCalledWith(payload)
    expect(store.requests).toEqual([request])
  })

  it('assign delegates and refreshes the list', async () => {
    const assigned = { ...request, status: 'ASSIGNED' as const, assignedTo: 2 }
    vi.mocked(assignMaintenance).mockResolvedValue(assigned)
    vi.mocked(listMaintenance).mockResolvedValue(paged([assigned]))
    const store = useMaintenanceStore()

    await expect(store.assign(1)).resolves.toEqual(assigned)
    expect(assignMaintenance).toHaveBeenCalledWith(1)
    expect(store.current).toEqual(assigned)
    expect(store.requests).toEqual([assigned])
  })

  it('complete passes the cost and charge flag', async () => {
    const completed = { ...request, status: 'COMPLETED' as const, cost: '500000', chargeToTenant: true }
    vi.mocked(completeMaintenance).mockResolvedValue(completed)
    vi.mocked(listMaintenance).mockResolvedValue(paged([completed]))
    const store = useMaintenanceStore()

    await store.complete(1, { cost: '500000', chargeToTenant: true })
    expect(completeMaintenance).toHaveBeenCalledWith(1, { cost: '500000', chargeToTenant: true })
  })

  it('reject and cancel post the reason', async () => {
    const rejected = { ...request, status: 'REJECTED' as const, statusReason: 'No spare parts' }
    vi.mocked(rejectMaintenance).mockResolvedValue(rejected)
    vi.mocked(listMaintenance).mockResolvedValue(paged([rejected]))
    const store = useMaintenanceStore()

    await store.reject(1, { reason: 'No spare parts' })
    expect(rejectMaintenance).toHaveBeenCalledWith(1, { reason: 'No spare parts' })

    const cancelled = { ...request, status: 'CANCELLED' as const, statusReason: 'User request' }
    vi.mocked(cancelMaintenance).mockResolvedValue(cancelled)
    vi.mocked(listMaintenance).mockResolvedValue(paged([cancelled]))

    await store.cancel(1, { reason: 'User request' })
    expect(cancelMaintenance).toHaveBeenCalledWith(1, { reason: 'User request' })
  })

  it('create surfaces a service error message', async () => {
    vi.mocked(createMaintenance).mockRejectedValue({
      isAxiosError: true,
      response: { status: 422, data: { code: 'MAINTENANCE_COST_INVALID', message: 'Cost must be a valid whole-VND number', errors: [] } }
    })
    const store = useMaintenanceStore()

    await expect(store.create({ roomId: 1, category: 'OTHER', priority: 'LOW', description: 'x' })).rejects.toBeDefined()
    expect(store.errorMessage).toBe('Cost must be a valid whole-VND number')
  })
})