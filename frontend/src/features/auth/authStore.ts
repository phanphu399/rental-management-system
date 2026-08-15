import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import {
  apiErrorMessage,
  clearAuthTokens,
  getAccessToken,
  getRefreshToken,
  isUnauthorizedError,
  setAuthTokens
} from '@/core/http/api'
import { getMe, login, logout } from './authApi'
import type { AuthSession, AuthUser } from './types'

export type AuthStatus = 'idle' | 'loading' | 'authenticated' | 'error'

export const useAuthStore = defineStore('auth', () => {
  const user = ref<AuthUser | null>(null)
  const status = ref<AuthStatus>(getAccessToken() ? 'authenticated' : 'idle')
  const errorMessage = ref<string | null>(null)

  const isAuthenticated = computed(() => status.value === 'authenticated')
  const isLandlord = computed(() => user.value?.role === 'LANDLORD')
  const isTenant = computed(() => user.value?.role === 'TENANT')

  function applySession(session: AuthSession): void {
    setAuthTokens(session.accessToken, session.refreshToken)
    user.value = session.user
    status.value = 'authenticated'
    errorMessage.value = null
  }

  function resetSession(): void {
    clearAuthTokens()
    user.value = null
    status.value = 'idle'
    errorMessage.value = null
  }

  async function signIn(email: string, password: string): Promise<void> {
    status.value = 'loading'
    errorMessage.value = null
    try {
      applySession(await login(email, password))
    } catch (error) {
      status.value = 'error'
      errorMessage.value = apiErrorMessage(error)
      throw error
    }
  }

  async function signOut(): Promise<void> {
    const token = getRefreshToken()
    if (token) {
      try {
        await logout(token)
      } catch {
        // best-effort revocation; local state is cleared regardless
      }
    }
    resetSession()
  }

  async function fetchMe(): Promise<AuthUser> {
    try {
      const me = await getMe()
      user.value = me
      status.value = 'authenticated'
      return me
    } catch (error) {
      if (isUnauthorizedError(error)) {
        resetSession()
      }
      throw error
    }
  }

  return {
    user,
    status,
    errorMessage,
    isAuthenticated,
    isLandlord,
    isTenant,
    signIn,
    signOut,
    fetchMe,
    resetSession
  }
})
