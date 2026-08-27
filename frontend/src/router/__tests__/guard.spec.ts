import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { setAuthTokens, clearAuthTokens } from '@/core/http/api'

vi.mock('@/features/auth/authApi', () => ({
  getMe: vi.fn(),
  login: vi.fn(),
  logout: vi.fn()
}))

import { getMe } from '@/features/auth/authApi'
import { authGuard } from '@/router'
import { useAuthStore } from '@/features/auth/authStore'

function route(to: { meta: { requiresAuth?: boolean; roles?: string[] }; fullPath?: string; name?: string }) {
  return { meta: to.meta, fullPath: to.fullPath ?? '/', name: to.name ?? null }
}

describe('router auth guard', () => {
  beforeEach(() => {
    clearAuthTokens()
    vi.clearAllMocks()
    setActivePinia(createPinia())
  })

  it('loads the current user before enforcing roles on a deep link', async () => {
    vi.mocked(getMe).mockResolvedValue({ id: 1, email: 'tenant@example.com', fullName: 'tenant@example.com', role: 'TENANT' })
    setAuthTokens(1, 'hard-reload-token')

    const result = await authGuard(route({ meta: { requiresAuth: true, roles: ['LANDLORD'] } }))

    expect(getMe).toHaveBeenCalledTimes(1)
    expect(useAuthStore().user?.role).toBe('TENANT')
    expect(result).toEqual({ name: 'me' })
  })

  it('redirects to login when the bootstrap user cannot be loaded', async () => {
    vi.mocked(getMe).mockRejectedValue(
      new Error('unauthorized')
    )
    setAuthTokens(1, 'stale-token')

    const result = await authGuard(route({ meta: { requiresAuth: true, roles: ['LANDLORD'] }, fullPath: '/buildings' }))

    expect(result).toEqual({ name: 'login', query: { redirect: '/buildings' } })
  })
})
