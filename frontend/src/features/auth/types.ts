export type Role = 'LANDLORD' | 'TENANT'

export interface AuthUser {
  id: number
  email: string
  role: Role
}

export interface AuthSession {
  accessToken: string
  refreshToken: string
  tokenType: string
  expiresInSeconds: number
  user: AuthUser
}
