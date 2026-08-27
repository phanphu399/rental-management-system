import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { useAuthStore } from '../authStore'
import { getMe, login, logout } from '../authApi'
import { clearAuthTokens, getAccessToken } from '@/core/http/api'

vi.mock('@/features/auth/authApi', () => ({
  login: vi.fn(),
  logout: vi.fn(),
  getMe: vi.fn()
}))

describe('authStore', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    clearAuthTokens()
    vi.clearAllMocks()
  })

  const session = {
    accessToken: 'access-1',
    tokenType: 'Bearer',
    expiresInSeconds: 900,
    user: { id: 1, email: 'landlord@example.com', fullName: 'landlord@example.com', role: 'LANDLORD' as const }
  }

  const unauthorizedError = () => ({
    isAxiosError: true,
    response: {
      status: 401,
      data: { code: 'UNAUTHORIZED', message: 'Unauthorized', errors: [] }
    }
  })

  it('starts idle and unauthenticated', () => {
    const store = useAuthStore()
    expect(store.status).toBe('idle')
    expect(store.isAuthenticated).toBe(false)
    expect(store.user).toBeNull()
  })

  it('signIn stores tokens and user', async () => {
    vi.mocked(login).mockResolvedValue(session)
    const store = useAuthStore()
    await store.signIn('landlord@example.com', 'Password1')

    expect(store.status).toBe('authenticated')
    expect(store.isAuthenticated).toBe(true)
    expect(store.user).toEqual(session.user)
    expect(store.isLandlord).toBe(true)
    expect(store.isTenant).toBe(false)
    expect(getAccessToken()).toBe('access-1')
  })

  it('signIn failure surfaces the backend message', async () => {
    vi.mocked(login).mockRejectedValue({
      isAxiosError: true,
      response: {
        status: 401,
        data: { code: 'INVALID_CREDENTIALS', message: 'Invalid email or password', errors: [] }
      }
    })
    const store = useAuthStore()
    await expect(store.signIn('nobody@example.com', 'Wrong1')).rejects.toBeDefined()

    expect(store.status).toBe('error')
    expect(store.errorMessage).toBe('Invalid email or password')
    expect(store.isAuthenticated).toBe(false)
  })

  it('signOut revokes the refresh token and clears state', async () => {
    vi.mocked(login).mockResolvedValue(session)
    vi.mocked(logout).mockResolvedValue(undefined)
    const store = useAuthStore()
    await store.signIn('landlord@example.com', 'Password1')

    await store.signOut()

    expect(logout).toHaveBeenCalledWith(1)
    expect(store.status).toBe('idle')
    expect(store.user).toBeNull()
    expect(store.isAuthenticated).toBe(false)
    expect(getAccessToken()).toBeNull()
  })

  it('signOut clears state even when revocation fails', async () => {
    vi.mocked(login).mockResolvedValue(session)
    vi.mocked(logout).mockRejectedValue(new Error('network down'))
    const store = useAuthStore()
    await store.signIn('landlord@example.com', 'Password1')

    await expect(store.signOut()).resolves.toBeUndefined()

    expect(store.status).toBe('idle')
    expect(store.user).toBeNull()
    expect(getAccessToken()).toBeNull()
  })

  it('fetchMe populates the user', async () => {
    vi.mocked(getMe).mockResolvedValue(session.user)
    const store = useAuthStore()
    const me = await store.fetchMe()

    expect(me).toEqual(session.user)
    expect(store.user).toEqual(session.user)
    expect(store.status).toBe('authenticated')
  })

  it('fetchMe clears the session on unauthorized', async () => {
    vi.mocked(getMe).mockRejectedValue(unauthorizedError())
    const store = useAuthStore()
    await expect(store.fetchMe()).rejects.toBeDefined()

    expect(store.status).toBe('idle')
    expect(store.user).toBeNull()
    expect(store.isAuthenticated).toBe(false)
    expect(getAccessToken()).toBeNull()
  })

  it('resetSession clears user, status and tokens', async () => {
    vi.mocked(login).mockResolvedValue(session)
    const store = useAuthStore()
    await store.signIn('landlord@example.com', 'Password1')

    store.resetSession()

    expect(store.status).toBe('idle')
    expect(store.user).toBeNull()
    expect(getAccessToken()).toBeNull()
  })
})
