import { describe, it, expect, vi, beforeEach } from 'vitest'
import { mount, flushPromises } from '@vue/test-utils'
import HealthView from '../HealthView.vue'

vi.mock('@/core/http/api', () => ({
  getHealth: vi.fn()
}))

import { getHealth } from '@/core/http/api'

describe('HealthView', () => {
  beforeEach(() => {
    vi.mocked(getHealth).mockReset()
  })

  it('renders backend health when the API responds', async () => {
    vi.mocked(getHealth).mockResolvedValue({
      status: 'UP',
      service: 'rental-management-backend',
      time: '2026-08-15T00:00:00Z'
    })

    const wrapper = mount(HealthView)
    await flushPromises()

    expect(wrapper.text()).toContain('UP')
    expect(wrapper.text()).toContain('rental-management-backend')
  })

  it('shows an error when the API call fails', async () => {
    vi.mocked(getHealth).mockRejectedValue(new Error('Backend unreachable'))

    const wrapper = mount(HealthView)
    await flushPromises()

    expect(wrapper.text()).toContain('Backend unreachable')
  })
})