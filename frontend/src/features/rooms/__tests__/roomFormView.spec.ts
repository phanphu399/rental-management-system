import { beforeEach, describe, expect, it, vi } from 'vitest'
import { mount, flushPromises } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import RoomFormView from '../views/RoomFormView.vue'

vi.mock('@/features/rooms/api', () => ({
  getRoom: vi.fn(),
  createRoom: vi.fn(),
  updateRoom: vi.fn()
}))

vi.mock('@/features/rooms/store', () => ({
  useRoomsStore: () => ({ save: vi.fn().mockResolvedValue(undefined), errorMessage: null })
}))

import { getRoom } from '../api'

function buildRouter() {
  const routes = [
    { path: '/rooms/:id/edit', name: 'room-edit', component: RoomFormView },
    { path: '/buildings/:buildingId/rooms', name: 'rooms', component: { template: '<div>rooms</div>' } },
    { path: '/buildings', name: 'buildings', component: { template: '<div>buildings</div>' } }
  ]
  return createRouter({ history: createMemoryHistory(), routes })
}

describe('RoomFormView edit', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.clearAllMocks()
  })

  it('uses the room buildingId for the back link, never NaN', async () => {
    vi.mocked(getRoom).mockResolvedValue({
      id: 5,
      buildingId: 7,
      roomCode: 'B-101',
      floor: 1,
      roomType: 'BEDROOM',
      area: 20,
      basePrice: '2500000',
      status: 'ACTIVE' as const,
      hasWater: true,
      hasElectricity: true,
      hasInternet: false,
      occupied: false,
      currentTenantName: null,
      createdAt: '2026-07-01T00:00:00Z',
      updatedAt: '2026-07-01T00:00:00Z'
    })

    const router = buildRouter()
    await router.push('/rooms/5/edit')
    await router.isReady()
    const wrapper = mount(RoomFormView, {
      global: { plugins: [router, createPinia()] }
    })
    await flushPromises()

    const back = wrapper.findComponent({ name: 'RouterLink' })
    expect(back.exists()).toBe(true)
    expect(back.props('to')).toEqual({ name: 'rooms', params: { buildingId: 7 } })
    expect(wrapper.text()).toContain('Tòa nhà #7.')
  })
})