import http from '@/core/http/api'
import type { AuthSession, AuthUser } from './types'

export async function login(email: string, password: string): Promise<AuthSession> {
  const { data } = await http.post<AuthSession>('/auth/login', { email, password })
  return data
}

export async function logout(refreshToken: string): Promise<void> {
  await http.post('/auth/logout', { refreshToken })
}

export async function getMe(): Promise<AuthUser> {
  const { data } = await http.get<AuthUser>('/users/me')
  return data
}
