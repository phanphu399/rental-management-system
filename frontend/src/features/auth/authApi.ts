import http from '@/core/http/api'
import type { AuthSession, AuthUser } from './types'

export async function login(email: string, password: string): Promise<AuthSession> {
  const { data } = await http.post<AuthSession>('/auth/login', { email, password })
  return data
}

export async function logout(userId: number | null): Promise<void> {
  await http.post('/auth/logout', null, {
    headers: userId != null ? { 'X-User-Id': String(userId) } : {}
  })
}

export async function getMe(): Promise<AuthUser> {
  const { data } = await http.get<AuthUser>('/users/me')
  return data
}
