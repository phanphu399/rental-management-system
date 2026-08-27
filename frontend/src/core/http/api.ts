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

const TOKEN_KEY_PREFIX = 'rental-management.accessToken.'
const SESSION_USER_KEY = 'rental-management.activeUserId'
const LAST_USER_KEY = 'rental-management.lastUserId'
const LEGACY_TOKEN_KEY = 'rental-management.accessToken'

const CSRF_HEADER = 'X-XSRF-TOKEN'
const CSRF_COOKIE = 'XSRF-TOKEN'
const CSRF_PROTECTED = new Set(['/auth/refresh', '/auth/logout'])

let currentUserId: number | null = null
let accessToken: string | null = null
let csrfToken: string | null = null
let csrfPromise: Promise<string | null> | null = null
let refreshPromise: Promise<string> | null = null

const authClearedListeners: (() => void)[] = []
const RETRIED = Symbol('rentalManagement.retried')

function tokenKey(userId: number): string {
  return TOKEN_KEY_PREFIX + userId
}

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

function readSession(key: string): string | null {
  try {
    return sessionStorage.getItem(key)
  } catch {
    return null
  }
}

function writeSession(key: string, value: string): void {
  try {
    sessionStorage.setItem(key, value)
  } catch {
    // ignore
  }
}

function removeSession(key: string): void {
  try {
    sessionStorage.removeItem(key)
  } catch {
    // ignore
  }
}

function readCookie(name: string): string | null {
  if (typeof document === 'undefined') return null
  const match = document.cookie.match(new RegExp(`(?:^|;\\s*)${name}=([^;]*)`))
  return match ? decodeURIComponent(match[1]) : null
}

export function setAuthTokens(userId: number, access: string): void {
  currentUserId = userId
  accessToken = access
  writeStorage(tokenKey(userId), access)
  writeStorage(LAST_USER_KEY, String(userId))
  writeSession(SESSION_USER_KEY, String(userId))
}

export function getAccessToken(): string | null {
  return accessToken
}

export function getCurrentUserId(): number | null {
  return currentUserId
}

export function clearAuthTokens(): void {
  accessToken = null
  if (currentUserId != null) {
    removeStorage(tokenKey(currentUserId))
  }
  currentUserId = null
  removeSession(SESSION_USER_KEY)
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

/**
 * Restore session on page load.
 * Uses sessionStorage to remember which userId belongs to THIS tab,
 * so reloading Tab 1 (User A) does NOT pick up Tab 2's (User B) token.
 * Falls back to the last-logged-in user (localStorage marker), then to a
 * scan of every stored token, only when sessionStorage has no record.
 */
function restoreSessionFromStorage(): void {
  // Clean up the pre-multi-account token key (unsuffixed) once and for all.
  removeStorage(LEGACY_TOKEN_KEY)

  const sessionUserId = readSession(SESSION_USER_KEY)
  if (sessionUserId) {
    const uid = Number(sessionUserId)
    if (Number.isFinite(uid)) {
      const token = readStorage(tokenKey(uid))
      if (token) {
        currentUserId = uid
        accessToken = token
        return
      }
    }
  }
  // No sessionStorage record (fresh tab or first visit). Prefer the most
  // recently logged-in user, otherwise take the first stored token.
  const lastUserId = Number(readStorage(LAST_USER_KEY))
  const userIds = storedUserIds()
  const preferred =
    userIds.find((id) => id === lastUserId) ?? (userIds[0] ?? null)
  if (preferred != null) {
    adoptUser(preferred)
  }
}

function storedUserIds(): number[] {
  const ids: number[] = []
  try {
    for (let i = 0; i < localStorage.length; i++) {
      const key = localStorage.key(i)
      if (!key || !key.startsWith(TOKEN_KEY_PREFIX)) continue
      const userId = Number(key.slice(TOKEN_KEY_PREFIX.length))
      if (Number.isFinite(userId) && localStorage.getItem(key)) {
        ids.push(userId)
      }
    }
  } catch {
    // private mode or storage error
  }
  return ids
}

function adoptUser(userId: number): void {
  const token = readStorage(tokenKey(userId))
  if (!token) return
  currentUserId = userId
  accessToken = token
  writeSession(SESSION_USER_KEY, String(userId))
}

restoreSessionFromStorage()

const http = axios.create({
  baseURL: '/api/v1',
  withCredentials: true
})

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
      .post<RefreshResponse>('/auth/refresh', null, {
        headers: currentUserId != null ? { 'X-User-Id': String(currentUserId) } : {}
      })
      .then(({ data }) => {
        if (currentUserId != null) {
          setAuthTokens(currentUserId, data.accessToken)
        } else {
          accessToken = data.accessToken
        }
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
