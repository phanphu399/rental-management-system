import axios, { type AxiosError, type InternalAxiosRequestConfig } from 'axios'

export interface HealthResponse {
  status: string
  service: string
  time: string
}

export interface ApiErrorEnvelope {
  requestId: string
  code: string
  message: string
  errors: { field: string; message: string }[]
}

interface RefreshResponse {
  accessToken: string
}

const ACCESS_TOKEN_KEY = 'rental-management.accessToken'

const CSRF_HEADER = 'X-XSRF-TOKEN'
const CSRF_COOKIE = 'XSRF-TOKEN'
/** Endpoints protected by the backend double-submit-cookie CSRF control. */
const CSRF_PROTECTED = new Set(['/auth/refresh', '/auth/logout'])

let accessToken: string | null = readStorage(ACCESS_TOKEN_KEY)
let csrfToken: string | null = null
let csrfPromise: Promise<string | null> | null = null
let refreshPromise: Promise<string> | null = null

const authClearedListeners: (() => void)[] = []
const RETRIED = Symbol('rentalManagement.retried')

function readStorage(key: string): string | null {
  try {
    return localStorage.getItem(key)
  } catch {
    return null
  }
}

function writeStorage(key: string, value: string): void {
  try {
    localStorage.setItem(key, value)
  } catch {
    // storage unavailable (e.g. private mode); keep tokens in memory only
  }
}

function removeStorage(key: string): void {
  try {
    localStorage.removeItem(key)
  } catch {
    // ignore
  }
}

function readCookie(name: string): string | null {
  if (typeof document === 'undefined') return null
  const match = document.cookie.match(new RegExp(`(?:^|;\\s*)${name}=([^;]*)`))
  return match ? decodeURIComponent(match[1]) : null
}

export function setAuthTokens(access: string): void {
  accessToken = access
  writeStorage(ACCESS_TOKEN_KEY, access)
}

export function getAccessToken(): string | null {
  return accessToken
}

export function clearAuthTokens(): void {
  accessToken = null
  removeStorage(ACCESS_TOKEN_KEY)
}

export function onAuthCleared(listener: () => void): void {
  authClearedListeners.push(listener)
}

function notifyAuthCleared(): void {
  authClearedListeners.forEach((listener) => listener())
}

export function isUnauthorizedError(error: unknown): boolean {
  return axios.isAxiosError(error) && error.response?.status === 401
}

export function apiErrorMessage(error: unknown): string {
  if (axios.isAxiosError<ApiErrorEnvelope>(error)) {
    const envelope = error.response?.data
    if (envelope?.message) return envelope.message
  }
  if (error instanceof Error && error.message) return error.message
  return 'Unexpected error'
}

const http = axios.create({
  baseURL: '/api/v1',
  withCredentials: true
})

/**
 * Ensures the double-submit CSRF token is known. The backend bootstrap
 * endpoint (GET /auth/csrf) is public: it returns the token and sets the
 * readable XSRF-TOKEN cookie. It is resolved once and cached; the cookie is
 * the fallback so the token survives across the SPA lifecycle.
 */
async function ensureCsrfToken(): Promise<string | null> {
  if (csrfToken) return csrfToken
  if (!csrfPromise) {
    csrfPromise = http
      .get<{ token: string }>('/auth/csrf')
      .then(({ data }) => {
        csrfToken = data.token || readCookie(CSRF_COOKIE)
        return csrfToken
      })
      .catch(() => {
        csrfToken = readCookie(CSRF_COOKIE)
        return csrfToken
      })
      .finally(() => {
        csrfPromise = null
      })
  }
  return csrfPromise
}

http.interceptors.request.use(async (config) => {
  const isAuthEndpoint = config.url?.startsWith('/auth/') ?? false
  if (accessToken && !isAuthEndpoint) {
    config.headers.set('Authorization', `Bearer ${accessToken}`)
  }
  if (config.method?.toLowerCase() === 'post' && CSRF_PROTECTED.has(config.url ?? '')) {
    const token = await ensureCsrfToken()
    if (token) {
      config.headers.set(CSRF_HEADER, token)
    }
  }
  return config
})

http.interceptors.response.use(
  (response) => response,
  async (error: AxiosError) => {
    const original = error.config as
      | (InternalAxiosRequestConfig & { [RETRIED]?: boolean })
      | undefined
    const isAuthEndpoint = original?.url?.startsWith('/auth/') ?? false
    if (!original || isAuthEndpoint || error.response?.status !== 401 || original[RETRIED]) {
      return Promise.reject(error)
    }
    try {
      const freshAccess = await refreshAccessToken()
      original.headers?.set('Authorization', `Bearer ${freshAccess}`)
      original[RETRIED] = true
      return http(original)
    } catch (refreshError) {
      return Promise.reject(refreshError)
    }
  }
)

async function refreshAccessToken(): Promise<string> {
  if (!refreshPromise) {
    refreshPromise = http
      .post<RefreshResponse>('/auth/refresh')
      .then(({ data }) => {
        setAuthTokens(data.accessToken)
        return data.accessToken
      })
      .catch((refreshError) => {
        clearAuthTokens()
        notifyAuthCleared()
        throw refreshError
      })
      .finally(() => {
        refreshPromise = null
      })
  }
  return refreshPromise
}

export async function getHealth(): Promise<HealthResponse> {
  const { data } = await http.get<HealthResponse>('/health')
  return data
}

export default http
