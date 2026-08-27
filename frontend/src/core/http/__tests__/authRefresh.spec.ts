import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { AxiosError, type AxiosAdapter } from 'axios'
import http, {
  clearAuthTokens,
  getAccessToken,
  onAuthCleared,
  setAuthTokens
} from '../api'

function envelope(code: string, message: string) {
  return { requestId: 'req-1', code, message, errors: [] }
}

describe('axios auth interceptors', () => {
  const handler = vi.fn()

  beforeEach(() => {
    clearAuthTokens()
    handler.mockReset()
    http.defaults.adapter = (async (config) => {
      const result = await handler(config)
      const response = { ...result, config }
      if (response.status < 200 || response.status >= 300) {
        throw new AxiosError(
          `Request failed with status code ${response.status}`,
          AxiosError.ERR_BAD_RESPONSE,
          config,
          undefined,
          response
        )
      }
      return response
    }) as AxiosAdapter
  })

  afterEach(() => {
    http.defaults.adapter = undefined as unknown as AxiosAdapter
    clearAuthTokens()
  })

  it('performs a single refresh for concurrent 401s and retries both', async () => {
    let refreshCalls = 0
    handler.mockImplementation(async (config: { url?: string; headers?: { get: (name: string) => string | undefined } }) => {
      if (config.url === '/auth/refresh') {
        refreshCalls++
        return {
          status: 200,
          statusText: 'OK',
          headers: {},
          data: { accessToken: 'new-access' }
        }
      }
      const authorization = config.headers?.get('Authorization')
      if (authorization !== 'Bearer new-access') {
        return { status: 401, statusText: 'Unauthorized', headers: {}, data: envelope('UNAUTHORIZED', 'Unauthorized') }
      }
      return {
        status: 200,
        statusText: 'OK',
        headers: {},
        data: { id: 1, email: 'landlord@example.com', role: 'LANDLORD' }
      }
    })

    setAuthTokens(1, 'expired-access')

    const [first, second] = await Promise.all([http.get('/users/me'), http.get('/users/me')])

    expect(refreshCalls).toBe(1)
    expect(first.data.email).toBe('landlord@example.com')
    expect(second.data.email).toBe('landlord@example.com')
    expect(getAccessToken()).toBe('new-access')
  })

  it('clears tokens and notifies listeners when refresh fails', async () => {
    handler.mockImplementation(async (config: { url?: string }) => {
      if (config.url === '/auth/refresh') {
        return {
          status: 401,
          statusText: 'Unauthorized',
          headers: {},
          data: envelope('INVALID_REFRESH_TOKEN', 'Invalid or expired refresh token')
        }
      }
      return { status: 401, statusText: 'Unauthorized', headers: {}, data: envelope('UNAUTHORIZED', 'Unauthorized') }
    })
    const cleared = vi.fn()
    onAuthCleared(cleared)

    setAuthTokens(1, 'expired-access')

    await expect(http.get('/users/me')).rejects.toBeDefined()

    expect(cleared).toHaveBeenCalledTimes(1)
    expect(getAccessToken()).toBeNull()
  })

  it('does not attempt a refresh for auth endpoints', async () => {
    let refreshCalls = 0
    handler.mockImplementation(async (config: { url?: string }) => {
      if (config.url === '/auth/refresh') {
        refreshCalls++
      }
      return {
        status: 401,
        statusText: 'Unauthorized',
        headers: {},
        data: envelope('INVALID_CREDENTIALS', 'Invalid email or password')
      }
    })

    setAuthTokens(1, 'expired-access')

    await expect(http.post('/auth/login', { email: 'a@example.com', password: 'x' })).rejects.toBeDefined()

    expect(refreshCalls).toBe(0)
  })

  it('bootstraps and sends the double-submit CSRF token on refresh and logout', async () => {
    const csrfFetches: string[] = []
    const seenHeaders: string[] = []
    handler.mockImplementation(async (config: {
      url?: string
      method?: string
      headers?: { get: (name: string) => string | undefined }
    }) => {
      if (config.url === '/auth/csrf') {
        csrfFetches.push(config.method ?? '')
        return {
          status: 200,
          statusText: 'OK',
          headers: {},
          data: { token: 'csrf-bootstrap-token' }
        }
      }
      seenHeaders.push(config.headers?.get('X-XSRF-TOKEN') ?? '(missing)')
      if (config.url === '/auth/refresh') {
        return { status: 200, statusText: 'OK', headers: {}, data: { accessToken: 'new-access' } }
      }
      return { status: 204, statusText: 'No Content', headers: {}, data: undefined }
    })

    await http.post('/auth/refresh')
    await http.post('/auth/logout')

    expect(csrfFetches.length).toBeGreaterThan(0)
    expect(seenHeaders).toEqual(['csrf-bootstrap-token', 'csrf-bootstrap-token'])
  })
})