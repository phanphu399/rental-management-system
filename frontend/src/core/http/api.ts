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
  refreshToken: string
}

const ACCESS_TOKEN_KEY = 'rental-management.accessToken'
const REFRESH_TOKEN_KEY = 'rental-management.refreshToken'

let accessToken: string | null = readStorage(ACCESS_TOKEN_KEY)
let refreshToken: string | null = readStorage(REFRESH_TOKEN_KEY)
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

export function setAuthTokens(access: string, refresh: string): void {
  accessToken = access
  refreshToken = refresh
  writeStorage(ACCESS_TOKEN_KEY, access)
  writeStorage(REFRESH_TOKEN_KEY, refresh)
}

export function getAccessToken(): string | null {
  return accessToken
}

export function getRefreshToken(): string | null {
  return refreshToken
}

export function clearAuthTokens(): void {
  accessToken = null
  refreshToken = null
  removeStorage(ACCESS_TOKEN_KEY)
  removeStorage(REFRESH_TOKEN_KEY)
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
  baseURL: '/api/v1'
})

http.interceptors.request.use((config) => {
  const isAuthEndpoint = config.url?.startsWith('/auth/') ?? false
  if (accessToken && !isAuthEndpoint) {
    config.headers.set('Authorization', `Bearer ${accessToken}`)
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
    const token = refreshToken
    if (!token) {
      clearAuthTokens()
      notifyAuthCleared()
      return Promise.reject(new Error('No refresh token available'))
    }
    refreshPromise = http
      .post<RefreshResponse>('/auth/refresh', { refreshToken: token })
      .then(({ data }) => {
        setAuthTokens(data.accessToken, data.refreshToken)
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
