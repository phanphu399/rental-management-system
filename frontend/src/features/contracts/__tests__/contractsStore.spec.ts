import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { useContractsStore } from '../store'
import { createContract, listContracts, terminateContract, updateContract } from '../api'
import type { Contract } from '../types'

vi.mock('@/features/contracts/api', () => ({
  listContracts: vi.fn(),
  createContract: vi.fn(),
  updateContract: vi.fn(),
  terminateContract: vi.fn(),
  getContract: vi.fn()
}))

const contract: Contract = {
  id: 1,
  roomId: 1,
  startDate: '2026-08-01',
  endDate: '2026-08-31',
  rentAmount: '2500000',
  agreedDeposit: '2500000',
  paymentDay: 5,
  status: 'ACTIVE',
  terminatedDate: null,
  terminationReason: null,
  tenants: [{ tenantId: 1, lead: true }],
  createdAt: '2026-08-15T00:00:00Z',
  updatedAt: '2026-08-15T00:00:00Z'
}

describe('contractsStore', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.clearAllMocks()
  })

  it('fetchContracts stores the page content', async () => {
    vi.mocked(listContracts).mockResolvedValue({
      content: [contract],
      page: { size: 20, number: 0, totalElements: 1, totalPages: 1 }
    })
    const store = useContractsStore()
    await store.fetchContracts({ status: 'ACTIVE' })

    expect(listContracts).toHaveBeenCalledWith({ status: 'ACTIVE' }, 0, 20)
    expect(store.contracts).toEqual([contract])
    expect(store.totalElements).toBe(1)
  })

  it('create sends the payload and stores the result', async () => {
    vi.mocked(createContract).mockResolvedValue(contract)
    const store = useContractsStore()
    const payload = {
      roomId: 1,
      startDate: '2026-08-01',
      endDate: '2026-08-31',
      rentAmount: '2500000',
      agreedDeposit: '2500000',
      paymentDay: 5,
      tenants: [{ tenantId: 1, lead: true }]
    }

    await expect(store.create(payload)).resolves.toEqual(contract)
    expect(createContract).toHaveBeenCalledWith(payload)
  })

  it('update sends the payload for a contract', async () => {
    vi.mocked(updateContract).mockResolvedValue({ ...contract, endDate: '2026-09-30' })
    const store = useContractsStore()
    const payload = { rentAmount: '3000000', agreedDeposit: '2500000', paymentDay: 5, endDate: '2026-09-30' }

    await expect(store.update(7, payload)).resolves.toEqual({ ...contract, endDate: '2026-09-30' })
    expect(updateContract).toHaveBeenCalledWith(7, payload)
  })

  it('terminate sends the payload for a contract', async () => {
    vi.mocked(terminateContract).mockResolvedValue({
      ...contract,
      status: 'TERMINATED',
      terminatedDate: '2026-08-15',
      terminationReason: 'Tenant moved out'
    })
    const store = useContractsStore()
    const payload = { terminationDate: '2026-08-15', reason: 'Tenant moved out' }

    await expect(store.terminate(1, payload)).resolves.toMatchObject({ status: 'TERMINATED' })
    expect(terminateContract).toHaveBeenCalledWith(1, payload)
  })

  it('create surfaces a room-overlap conflict message', async () => {
    vi.mocked(createContract).mockRejectedValue({
      isAxiosError: true,
      response: { status: 409, data: { code: 'ROOM_NOT_AVAILABLE', message: 'The room already has a contract for the requested period', errors: [] } }
    })
    const store = useContractsStore()
    const payload = {
      roomId: 1,
      startDate: '2026-08-01',
      endDate: '2026-08-31',
      rentAmount: '2500000',
      agreedDeposit: '2500000',
      paymentDay: 5,
      tenants: [{ tenantId: 1, lead: true }]
    }

    await expect(store.create(payload)).rejects.toBeDefined()
    expect(store.errorMessage).toBe('The room already has a contract for the requested period')
  })
})
