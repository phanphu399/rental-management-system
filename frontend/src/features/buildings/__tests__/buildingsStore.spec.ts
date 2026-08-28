import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { useBuildingsStore } from '../store'
import { createBuilding, listBuildings, updateBuilding } from '../api'
import type { Building } from '../types'

vi.mock('@/features/buildings/api', () => ({
  listBuildings: vi.fn(),
  createBuilding: vi.fn(),
  updateBuilding: vi.fn(),
  getBuilding: vi.fn()
}))

const building: Building = {
  id: 1,
  name: 'Sky Tower',
  addressLine1: '12 Le Loi',
  ward: 'Ben Nghe',
  district: 'District 1',
  city: 'Ho Chi Minh',
  status: 'ACTIVE',
  ownerId: 1,
  roomCount: 0,
  occupiedCount: 0,
  createdAt: '2026-08-15T00:00:00Z',
  updatedAt: '2026-08-15T00:00:00Z'
}

describe('buildingsStore', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.clearAllMocks()
  })

  it('fetchBuildings stores the page content', async () => {
    vi.mocked(listBuildings).mockResolvedValue({
      content: [building],
      page: { size: 20, number: 0, totalElements: 1, totalPages: 1 }
    })
    const store = useBuildingsStore()
    await store.fetchBuildings()

    expect(store.buildings).toEqual([building])
    expect(store.totalElements).toBe(1)
    expect(store.loading).toBe(false)
  })

  it('save creates a new building when no id is given', async () => {
    const payload = { name: 'Sky Tower', addressLine1: '12 Le Loi', ward: 'Ben Nghe', district: 'District 1', city: 'Ho Chi Minh' }
    vi.mocked(createBuilding).mockResolvedValue(building)
    const store = useBuildingsStore()

    await expect(store.save(payload)).resolves.toEqual(building)
    expect(createBuilding).toHaveBeenCalledWith(payload)
    expect(updateBuilding).not.toHaveBeenCalled()
  })

  it('save updates when an id is given', async () => {
    const payload = { name: 'Sky Tower 2', addressLine1: '12 Le Loi', ward: 'Ben Nghe', district: 'District 1', city: 'Ho Chi Minh' }
    vi.mocked(updateBuilding).mockResolvedValue({ ...building, name: 'Sky Tower 2' })
    const store = useBuildingsStore()

    await expect(store.save(payload, 1)).resolves.toEqual({ ...building, name: 'Sky Tower 2' })
    expect(updateBuilding).toHaveBeenCalledWith(1, payload)
  })

  it('fetchBuildings surfaces the backend error message', async () => {
    vi.mocked(listBuildings).mockRejectedValue({
      isAxiosError: true,
      response: { status: 403, data: { code: 'ACCESS_DENIED', message: 'Access denied', errors: [] } }
    })
    const store = useBuildingsStore()

    await expect(store.fetchBuildings()).rejects.toBeDefined()
    expect(store.errorMessage).toBe('Access denied')
  })
})
