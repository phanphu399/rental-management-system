import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { useRoomsStore } from '../store'
import { createRoom, listRooms, updateRoom } from '../api'
import type { Room } from '../types'

vi.mock('@/features/rooms/api', () => ({
  listRooms: vi.fn(),
  createRoom: vi.fn(),
  updateRoom: vi.fn(),
  getRoom: vi.fn()
}))

const room: Room = {
  id: 1,
  buildingId: 1,
  roomCode: '101',
  floor: 1,
  roomType: 'BEDROOM',
  area: 20,
  basePrice: '2500000',
  hasWater: true,
  hasElectricity: true,
  hasInternet: false,
  status: 'ACTIVE',
  occupied: false,
  currentTenantName: null,
  createdAt: '2026-08-15T00:00:00Z',
  updatedAt: '2026-08-15T00:00:00Z'
}

describe('roomsStore', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.clearAllMocks()
  })

  it('fetchRooms stores the page content for a building', async () => {
    vi.mocked(listRooms).mockResolvedValue({
      content: [room],
      page: { size: 20, number: 0, totalElements: 1, totalPages: 1 }
    })
    const store = useRoomsStore()
    await store.fetchRooms(1)

    expect(listRooms).toHaveBeenCalledWith(1, 0)
    expect(store.rooms).toEqual([room])
    expect(store.totalElements).toBe(1)
  })

  it('save creates a room under the building when no id is given', async () => {
    const payload = {
      roomCode: '101', floor: 1, roomType: 'BEDROOM' as const, area: null,
      basePrice: '2500000', hasWater: true, hasElectricity: true, hasInternet: false
    }
    vi.mocked(createRoom).mockResolvedValue(room)
    const store = useRoomsStore()

    await expect(store.save(1, payload)).resolves.toEqual(room)
    expect(createRoom).toHaveBeenCalledWith(1, payload)
  })

  it('save updates a room when an id is given', async () => {
    const payload = {
      roomCode: '101', floor: 1, roomType: 'BEDROOM' as const, area: null,
      basePrice: '3000000', hasWater: true, hasElectricity: true, hasInternet: false
    }
    vi.mocked(updateRoom).mockResolvedValue({ ...room, basePrice: '3000000' })
    const store = useRoomsStore()

    await expect(store.save(1, payload, 7)).resolves.toEqual({ ...room, basePrice: '3000000' })
    expect(updateRoom).toHaveBeenCalledWith(7, payload)
  })

  it('save surfaces a duplicate-code conflict message', async () => {
    const payload = {
      roomCode: '101', floor: 1, roomType: 'BEDROOM' as const, area: null,
      basePrice: '2500000', hasWater: false, hasElectricity: false, hasInternet: false
    }
    vi.mocked(createRoom).mockRejectedValue({
      isAxiosError: true,
      response: { status: 409, data: { code: 'ROOM_CODE_ALREADY_EXISTS', message: 'A room with this code already exists in the building', errors: [] } }
    })
    const store = useRoomsStore()

    await expect(store.save(1, payload)).rejects.toBeDefined()
    expect(store.errorMessage).toBe('A room with this code already exists in the building')
  })
})
